package io.github.boulea7.tracespace.core

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * TraceStore / JsonFileStore 持久化与损坏恢复（SPEC §7.2）：
 * 原子写、.bak 轮转、主坏从 bak 恢复、主备皆坏隔离 *.corrupt-* 并默认启动、
 * 高 schemaVersion 拒绝覆盖、四文件 loadAll 汇总。
 */
class TraceStoreTest {

    private val roots = mutableListOf<File>()

    private fun newRoot(): File {
        val dir = Files.createTempDirectory("tracespace-core-test").toFile()
        roots.add(dir)
        return dir
    }

    private fun newStore(): TraceStore = TraceStore(File(newRoot(), "tracespace"))

    @After
    fun cleanup() {
        roots.forEach { it.deleteRecursively() }
    }

    @Test
    fun saveAndLoadSettingsRoundTrip() {
        val store = newStore()
        val settings = TraceSettings(language = AppLanguage.EN_US, largeFont = true, hapticsEnabled = false)
        store.saveSettings(settings)

        assertTrue(store.settingsFile.exists())
        assertFalse(File(store.rootDir, "settings.json.tmp").exists())
        val loaded = store.loadSettings()
        assertEquals(AppLanguage.EN_US, loaded.language)
        assertTrue(loaded.largeFont)
        assertFalse(loaded.hapticsEnabled)
        assertEquals(FileRecoveryStatus.LOADED_MAIN, store.settingsStore.recoveryStatus)
    }

    @Test
    fun secondSaveKeepsPreviousMainAsBackup() {
        val store = newStore()
        store.saveSettings(TraceSettings(language = AppLanguage.ZH_CN))
        assertFalse(store.settingsStore.backupFile.exists()) // 首次写无 .bak
        store.saveSettings(TraceSettings(language = AppLanguage.EN_US))
        assertTrue(store.settingsStore.backupFile.exists())

        // 主文件是 EN 版本。
        assertEquals(AppLanguage.EN_US, store.loadSettings().language)
    }

    @Test
    fun corruptMainIsRestoredFromBackup() {
        val store = newStore()
        store.saveSettings(TraceSettings(language = AppLanguage.ZH_CN))
        store.saveSettings(TraceSettings(language = AppLanguage.EN_US))
        // 主文件损坏。
        store.settingsFile.writeText("{ this is not json !!!")

        val loaded = store.loadSettings()
        assertEquals(AppLanguage.ZH_CN, loaded.language) // .bak 是上一版 ZH
        assertEquals(FileRecoveryStatus.RESTORED_FROM_BACKUP, store.settingsStore.recoveryStatus)
        // 备份已回写主文件，主文件重新可解析。
        assertEquals(AppLanguage.ZH_CN, TraceCodec.settingsFromJson(
            org.json.JSONObject(store.settingsFile.readText()),
        ).language)
    }

    @Test
    fun mainAndBackupBothCorruptQuarantinesAndStartsDefault() {
        val store = newStore()
        store.saveSettings(TraceSettings(language = AppLanguage.EN_US))
        store.saveSettings(TraceSettings(language = AppLanguage.ZH_CN))
        store.settingsFile.writeText("<<<corrupt main>>>")
        store.settingsStore.backupFile.writeText("<<<corrupt backup>>>")

        val loaded = store.loadSettings()
        assertEquals(AppLanguage.ZH_CN, loaded.language) // 默认
        assertEquals(FileRecoveryStatus.RESET_FROM_CORRUPT, store.settingsStore.recoveryStatus)
        assertEquals(TraceStatusKey.DATA_RESET, store.settingsStore.recoveryMessageKey)

        val quarantined = store.rootDir.listFiles { f -> f.name.startsWith("settings.corrupt-") }
        assertTrue("expected quarantine file, got ${store.rootDir.listFiles()?.joinToString { it.name }}",
            quarantined != null && quarantined.size == 1)
    }

    @Test
    fun missingMainButValidBackupLoadsFromBackup() {
        val store = newStore()
        // 两次成功写：主文件为第二版 EN，.bak 保存上一版 ZH；再删掉主文件。
        store.saveSettings(TraceSettings(language = AppLanguage.ZH_CN))
        store.saveSettings(TraceSettings(language = AppLanguage.EN_US))
        assertTrue(store.settingsStore.backupFile.exists())
        store.settingsFile.delete()

        val loaded = store.loadSettings()
        assertEquals(AppLanguage.ZH_CN, loaded.language) // .bak = 上一版 ZH
        assertEquals(FileRecoveryStatus.LOADED_FROM_BACKUP, store.settingsStore.recoveryStatus)
        assertTrue(store.settingsFile.exists()) // 备份回写主文件
    }

    @Test
    fun higherSchemaVersionThrowsAndDoesNotOverwrite() {
        val store = newStore()
        store.settingsFile.writeText("""{"schemaVersion":99,"language":"zh"}""")
        assertThrows(UnsupportedSchemaException::class.java) { store.loadSettings() }
        assertEquals(FileRecoveryStatus.UNKNOWN_VERSION, store.settingsStore.recoveryStatus)
        // 文件未被改写。
        assertTrue(store.settingsFile.readText().contains("99"))
    }

    @Test
    fun loadAllOnFreshRootReturnsBundledLibraryAndEmptyCollections() {
        val store = newStore()
        val bundle = store.loadAll()
        assertEquals(16, bundle.references.size)
        assertEquals(BundledLineArt.DEFAULT_ID, bundle.references.first { it.isBundled }.id)
        assertEquals(emptyList<CalibrationProfile>(), bundle.profiles)
        assertEquals(emptyList<PracticeRecord>(), bundle.practiceRecords)
        assertEquals(AppLanguage.ZH_CN, bundle.settings.language)
        assertEquals(
            FileRecoveryStatus.EMPTY,
            bundle.recovery["settings.json"],
        )
        assertEquals(
            FileRecoveryStatus.EMPTY,
            bundle.recovery["library.json"],
        )
    }

    @Test
    fun profilesAndPracticePersistAndRecover() {
        val store = newStore()
        val profile = CalibrationProfile(
            referenceId = "koi",
            anchorUuid = "anchor-9",
            localMarks = listOf(Vec3.ZERO, Vec3(0.2f, 0f, 0f), Vec3(0f, -0.15f, 0f)),
            frameWidthM = 0.2f,
            frameHeightM = 0.15f,
            frame = null,
            basisBaseline = AnchorTransform.IDENTITY.toBasis(),
            adjustments = Adjustments(opacity = 0.55f),
            createdAtEpochMs = 123L,
        )
        val record = PracticeRecord("p1", 1L, 2L, 1_000L, "koi", true, 0)
        store.saveProfiles(listOf(profile))
        store.savePractice(listOf(record))

        val bundle = store.loadAll()
        assertEquals(1, bundle.profiles.size)
        assertEquals("anchor-9", bundle.profiles.first().anchorUuid)
        assertEquals(0.55f, bundle.profiles.first().adjustments.opacity, 1e-6f)
        assertEquals(1, bundle.practiceRecords.size)
        assertEquals("p1", bundle.practiceRecords.first().id)
        assertEquals(FileRecoveryStatus.LOADED_MAIN, store.profilesStore.recoveryStatus)
    }

    @Test
    fun corruptProfilesFallBackToBackupThenEmpty() {
        val store = newStore()
        val profile = CalibrationProfile(
            referenceId = "lotus", anchorUuid = "a",
            localMarks = listOf(Vec3.ZERO, Vec3(0.1f, 0f, 0f), Vec3(0f, -0.1f, 0f)),
            frameWidthM = 0.1f, frameHeightM = 0.1f, frame = null,
            basisBaseline = AnchorTransform.IDENTITY.toBasis(),
            adjustments = Adjustments(), createdAtEpochMs = 1L,
        )
        store.saveProfiles(listOf(profile))
        store.saveProfiles(listOf(profile.copy(referenceId = "lotus-2")))
        // 主 profiles 损坏，bak 是第一条 lotus。
        store.profilesFile.writeText("not json at all")
        val profiles = store.loadProfiles()
        assertEquals(1, profiles.size)
        assertEquals("lotus", profiles.first().referenceId)
        assertEquals(FileRecoveryStatus.RESTORED_FROM_BACKUP, store.profilesStore.recoveryStatus)
    }

    @Test
    fun nestedRootIsCreated() {
        val nested = File(newRoot(), "a/b/tracespace")
        val store = TraceStore(nested)
        assertTrue(nested.exists())
        store.saveSettings(TraceSettings())
        assertTrue(store.settingsFile.exists())
    }
}
