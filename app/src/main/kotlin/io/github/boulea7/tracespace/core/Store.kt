package io.github.boulea7.tracespace.core

import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** 存储写入失败（调用方捕获后内存状态继续可用，不崩溃）。 */
open class TraceStorageException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** 数据文件 schemaVersion 高于当前实现（新版本回装）：不覆盖写。 */
class UnsupportedSchemaException(val foundVersion: Int, val currentVersion: Int) :
    TraceStorageException("Unsupported schemaVersion $foundVersion (current $currentVersion)")

/** 单个 JSON 文件最近一次 [JsonFileStore.load] 的恢复状态（状态条提示据此映射文案键）。 */
enum class FileRecoveryStatus {
    /** 主文件正常加载。 */
    LOADED_MAIN,
    /** 主文件不存在，从 .bak 加载并回写主文件。 */
    LOADED_FROM_BACKUP,
    /** 主文件损坏（语法 / 结构），.bak 有效：用备份恢复主文件。 */
    RESTORED_FROM_BACKUP,
    /** 主备皆坏：损坏主文件已隔离为 *.corrupt-<ts>，以默认值启动。 */
    RESET_FROM_CORRUPT,
    /** 主文件 schemaVersion 高于当前版本（只读错误态）。 */
    UNKNOWN_VERSION,
    /** 首次安装、无任何文件：默认值。 */
    EMPTY,
}

/**
 * Schema 迁移链。当前 [CalibrationConstants.SCHEMA_VERSION]=1，无迁移步骤；
 * 未来版本在此追加 [Migration]，加载时按 fromVersion 顺序执行。
 */
interface SchemaMigration {
    val fromVersion: Int
    val toVersion: Int
    fun apply(root: JSONObject)
}

object SchemaMigrations {
    val MIGRATIONS: List<SchemaMigration> = emptyList()

    fun migrate(root: JSONObject, fromVersion: Int, currentVersion: Int = CalibrationConstants.SCHEMA_VERSION): JSONObject {
        var version = fromVersion
        for (migration in MIGRATIONS.sortedBy { it.fromVersion }) {
            if (version == migration.fromVersion) {
                migration.apply(root)
                version = migration.toVersion
                root.put("schemaVersion", version)
            }
        }
        if (version > currentVersion) throw UnsupportedSchemaException(version, currentVersion)
        return root
    }
}

/**
 * 基于 org.json + java.io 的原子 JSON 文件存储（SPEC §7.2），路径可注入，
 * 可直接在 JVM 临时目录测试。
 *
 * 写入协议：写 `*.tmp` → flush + 尽力 fsync → 上一版主文件复制为 `.bak`
 * → 原子 rename（失败退 ATOMIC_MOVE / 复制）。
 * 读取顺序：主文件 → `.bak` → 默认；主备皆坏把主文件改名
 * `*.corrupt-<epochMs>.json` 隔离并返回默认值，绝不崩溃。
 *
 * @param decode 把已迁移的 JSONObject 解码为领域值；抛异常视为结构损坏。
 */
class JsonFileStore<T>(
    val file: File,
    private val clock: Clock = SystemClock,
) {
    val backupFile: File get() = File(file.parentFile, file.name + ".bak")
    private val tmpFile: File get() = File(file.parentFile, file.name + ".tmp")

    var recoveryStatus: FileRecoveryStatus = FileRecoveryStatus.EMPTY
        private set

    /** 恢复提示键（[TraceStatusKey.DATA_RESTORED] / [TraceStatusKey.DATA_RESET]），无则 null。 */
    var recoveryMessageKey: String? = null
        private set

    fun load(decode: (JSONObject) -> T, default: () -> T): T {
        if (!file.exists()) {
            val backupJson = readJsonObject(backupFile)
            if (backupJson != null) {
                val restored = tryDecode(backupJson, decode)
                if (restored != null) {
                    copyBackupToMain()
                    recoveryStatus = FileRecoveryStatus.LOADED_FROM_BACKUP
                    recoveryMessageKey = TraceStatusKey.DATA_RESTORED
                    return restored
                }
            }
            recoveryStatus = FileRecoveryStatus.EMPTY
            recoveryMessageKey = null
            return default()
        }

        val mainJson = readJsonObject(file)
        if (mainJson != null) {
            val version = mainJson.optInt("schemaVersion", CalibrationConstants.SCHEMA_VERSION)
            if (version > CalibrationConstants.SCHEMA_VERSION) {
                recoveryStatus = FileRecoveryStatus.UNKNOWN_VERSION
                throw UnsupportedSchemaException(version, CalibrationConstants.SCHEMA_VERSION)
            }
            val migrated = try {
                SchemaMigrations.migrate(mainJson, version)
            } catch (e: UnsupportedSchemaException) {
                recoveryStatus = FileRecoveryStatus.UNKNOWN_VERSION
                throw e
            }
            val decoded = tryDecode(migrated, decode)
            if (decoded != null) {
                recoveryStatus = FileRecoveryStatus.LOADED_MAIN
                recoveryMessageKey = null
                return decoded
            }
            // 主文件结构损坏：落到备份恢复流程。
        }

        val backupJson = readJsonObject(backupFile)
        if (backupJson != null) {
            val version = backupJson.optInt("schemaVersion", CalibrationConstants.SCHEMA_VERSION)
            if (version <= CalibrationConstants.SCHEMA_VERSION) {
                val migrated = try {
                    SchemaMigrations.migrate(backupJson, version)
                } catch (_: Exception) {
                    null
                }
                if (migrated != null) {
                    val restored = tryDecode(migrated, decode)
                    if (restored != null) {
                        copyBackupToMain()
                        recoveryStatus = FileRecoveryStatus.RESTORED_FROM_BACKUP
                        recoveryMessageKey = TraceStatusKey.DATA_RESTORED
                        return restored
                    }
                }
            }
        }

        quarantineCorruptMain()
        recoveryStatus = FileRecoveryStatus.RESET_FROM_CORRUPT
        recoveryMessageKey = TraceStatusKey.DATA_RESET
        return default()
    }

    @Synchronized
    fun save(root: JSONObject) {
        val parent = file.parentFile
        if (parent != null && !parent.exists()) parent.mkdirs()

        FileOutputStream(tmpFile).use { fos ->
            OutputStreamWriter(fos, StandardCharsets.UTF_8).use { writer ->
                writer.write(root.toString(2))
                writer.flush()
            }
            try {
                fos.fd.sync()
            } catch (_: java.io.IOException) {
                // fsync 在个别沙箱/文件系统可能被拒；字节已 flush，原子 rename 仍是提交点。
            }
        }

        // 每次成功写保留上一版主文件为 .bak。
        if (file.exists()) {
            try {
                file.copyTo(backupFile, overwrite = true)
            } catch (_: Exception) {
                // 备份失败不阻断本次落盘。
            }
        }

        if (!tmpFile.renameTo(file)) {
            try {
                Files.move(
                    tmpFile.toPath(),
                    file.toPath(),
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING,
                )
            } catch (_: Exception) {
                try {
                    Files.copy(tmpFile.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
                    tmpFile.delete()
                } catch (e: Exception) {
                    throw TraceStorageException("Failed to persist ${file.absolutePath}", e)
                }
            }
        }
    }

    private fun tryDecode(json: JSONObject, decode: (JSONObject) -> T): T? =
        try {
            decode(json)
        } catch (_: Exception) {
            null
        }

    private fun readJsonObject(f: File): JSONObject? = try {
        if (!f.exists()) null else JSONObject(f.readText(StandardCharsets.UTF_8))
    } catch (_: Exception) {
        null
    }

    private fun copyBackupToMain() {
        try {
            backupFile.copyTo(file, overwrite = true)
        } catch (_: Exception) {
            // 回写失败不影响本次使用备份数据。
        }
    }

    private fun quarantineCorruptMain() {
        if (!file.exists()) return
        val quarantine = File(
            file.parentFile,
            "${file.nameWithoutExtension}.corrupt-${clock.nowMillis()}.json",
        )
        try {
            if (!file.renameTo(quarantine)) {
                Files.copy(file.toPath(), quarantine.toPath(), StandardCopyOption.REPLACE_EXISTING)
                file.delete()
            }
        } catch (_: Exception) {
            // 隔离失败也以默认值启动，不崩溃。
        }
    }
}

/** 启动时一次性加载的全部本地数据。 */
data class TraceBundle(
    val settings: TraceSettings,
    val references: List<ReferenceItem>,
    val profiles: List<CalibrationProfile>,
    val practiceRecords: List<PracticeRecord>,
    /** 各文件恢复状态（文件名 → 状态），供状态条 / 测试核对。 */
    val recovery: Map<String, FileRecoveryStatus>,
)

/**
 * TraceSpace 存储门面：根目录由 Android 层注入 `context.filesDir/tracespace/`
 * （JVM 测试传临时目录）。管理 SPEC §7.2 的 `settings.json` / `library.json`
 * / `profiles.json` 与练习计时台账 `practice.json`。
 */
class TraceStore(
    val rootDir: File,
    private val clock: Clock = SystemClock,
) {
    init {
        if (!rootDir.exists()) rootDir.mkdirs()
    }

    val settingsFile: File = File(rootDir, "settings.json")
    val libraryFile: File = File(rootDir, "library.json")
    val profilesFile: File = File(rootDir, "profiles.json")
    val practiceFile: File = File(rootDir, "practice.json")

    val settingsStore = JsonFileStore<TraceSettings>(settingsFile, clock)
    val libraryStore = JsonFileStore<List<ReferenceItem>>(libraryFile, clock)
    val profilesStore = JsonFileStore<List<CalibrationProfile>>(profilesFile, clock)
    val practiceStore = JsonFileStore<List<PracticeRecord>>(practiceFile, clock)

    fun loadSettings(): TraceSettings =
        settingsStore.load(TraceCodec::settingsFromJson) { TraceSettings() }

    fun saveSettings(settings: TraceSettings) =
        settingsStore.save(TraceCodec.settingsToJson(settings.normalized()))

    /** 首次无 library.json 时以 16 张内置线稿为默认库（SPEC §7.4）。 */
    fun loadLibrary(): List<ReferenceItem> =
        libraryStore.load(TraceCodec::libraryFromJson) { BundledLineArt.items }

    fun saveLibrary(items: List<ReferenceItem>) =
        libraryStore.save(TraceCodec.libraryToJson(items))

    fun loadProfiles(): List<CalibrationProfile> =
        profilesStore.load(TraceCodec::profilesFromJson) { emptyList() }

    fun saveProfiles(profiles: List<CalibrationProfile>) =
        profilesStore.save(TraceCodec.profilesToJson(profiles))

    fun loadPractice(): List<PracticeRecord> =
        practiceStore.load(TraceCodec::practiceFromJson) { emptyList() }

    fun savePractice(records: List<PracticeRecord>) =
        practiceStore.save(TraceCodec.practiceToJson(records))

    /** 一次性加载四个文件并汇总恢复状态。 */
    fun loadAll(): TraceBundle {
        val settings = loadSettings()
        val references = loadLibrary()
        val profiles = loadProfiles()
        val practice = loadPractice()
        return TraceBundle(
            settings = settings,
            references = references,
            profiles = profiles,
            practiceRecords = practice,
            recovery = mapOf(
                settingsFile.name to settingsStore.recoveryStatus,
                libraryFile.name to libraryStore.recoveryStatus,
                profilesFile.name to profilesStore.recoveryStatus,
                practiceFile.name to practiceStore.recoveryStatus,
            ),
        )
    }
}
