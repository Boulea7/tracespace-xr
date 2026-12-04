package io.github.boulea7.tracespace.core

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CodecTest {

    private fun assertVec(expected: Vec3, actual: Vec3) {
        assertEquals(expected.x, actual.x, 1e-5f)
        assertEquals(expected.y, actual.y, 1e-5f)
        assertEquals(expected.z, actual.z, 1e-5f)
    }

    @Test
    fun adjustmentsRoundTripPreservesValues() {
        val original = Adjustments(
            opacity = 0.37f,
            scale = 1.45f,
            rotationDeg = -97,
            ink = InkColor.VERMILION,
            lineArtEnabled = true,
            lineArtStrength = 73,
            locked = true,
            visible = false,
        )
        val json = TraceCodec.adjustmentsToJson(original)
        val restored = TraceCodec.adjustmentsFromJson(json)
        assertEquals(original.opacity, restored.opacity, 1e-6f)
        assertEquals(original.scale, restored.scale, 1e-6f)
        assertEquals(original.rotationDeg, restored.rotationDeg)
        assertEquals(original.ink, restored.ink)
        assertEquals(original.lineArtEnabled, restored.lineArtEnabled)
        assertEquals(original.lineArtStrength, restored.lineArtStrength)
        assertEquals(original.locked, restored.locked)
        assertEquals(original.visible, restored.visible)
    }

    @Test
    fun adjustmentsFromOutOfRangeJsonAreClamped() {
        val json = JSONObject()
            .put("opacity", 5.0)
            .put("scale", 0.01)
            .put("rotationDeg", 999)
            .put("lineArtStrength", 300)
            .put("ink", "unknown")
        val a = TraceCodec.adjustmentsFromJson(json)
        assertEquals(1f, a.opacity, 1e-9f)
        assertEquals(0.25f, a.scale, 1e-9f)
        assertEquals(180, a.rotationDeg)
        assertEquals(100, a.lineArtStrength)
        assertEquals(InkColor.INK_BLACK, a.ink)
    }

    @Test
    fun settingsRoundTrip() {
        val original = TraceSettings(
            language = AppLanguage.EN_US,
            defaultOpacity = 0.8f,
            defaultInk = InkColor.JADE,
            reduceTransparency = true,
            largeFont = true,
            hapticsEnabled = false,
            onboardingSeen = true,
        )
        val restored = TraceCodec.settingsFromJson(TraceCodec.settingsToJson(original))
        assertEquals(AppLanguage.EN_US, restored.language)
        assertEquals(0.8f, restored.defaultOpacity, 1e-6f)
        assertEquals(InkColor.JADE, restored.defaultInk)
        assertTrue(restored.reduceTransparency)
        assertTrue(restored.largeFont)
        assertEquals(false, restored.hapticsEnabled)
        assertEquals(true, restored.soundEnabled) // 默认值
        assertTrue(restored.onboardingSeen)
    }

    @Test
    fun settingsFromLegacyJsonWithoutOnboardingSeenDefaultsToFalse() {
        // 旧版 settings.json 没有 onboardingSeen 键：缺键回退 false，
        // 升级后首启会展示一次三步引导（与 TraceSettings 默认一致）。
        val legacy = JSONObject()
            .put("schemaVersion", CalibrationConstants.SCHEMA_VERSION)
            .put("language", AppLanguage.ZH_CN.wire)
            .put("reticleEnabled", true)
        val restored = TraceCodec.settingsFromJson(legacy)
        assertFalse(restored.onboardingSeen)

        // 显式 false 也必须保留（用户看过但…实际 seen 只置 true；仍锁定解码口径）。
        val explicitFalse = JSONObject(
            TraceCodec.settingsToJson(TraceSettings(onboardingSeen = false)).toString(),
        )
        assertFalse(TraceCodec.settingsFromJson(explicitFalse).onboardingSeen)
    }

    @Test
    fun referenceRoundTripForBundledAndImported() {
        val bundled = BundledLineArt.items.first()
        val bundledRestored = TraceCodec.referenceFromJson(TraceCodec.referenceToJson(bundled))
        assertEquals(bundled, bundledRestored)

        val imported = ReferenceItem(
            id = "imp-1",
            displayName = "我的草图",
            sourceKind = SourceKind.GAZEDROP,
            sourceUri = "content://media/.../x.jpg",
            storedFile = "references/imp-1.jpg",
            width = 1080,
            height = 1920,
            addedAtEpochMs = 1_764_800_000_000L,
            license = null,
            nameEn = "My sketch",
            category = null,
        )
        val restored = TraceCodec.referenceFromJson(TraceCodec.referenceToJson(imported))
        assertEquals(imported, restored)
    }

    @Test
    fun libraryCodecRoundTripsAllSixteenBundled() {
        val json = TraceCodec.libraryToJson(BundledLineArt.items)
        val restored = TraceCodec.libraryFromJson(json)
        assertEquals(16, restored.size)
        assertEquals(BundledLineArt.ids, restored.map { it.id }.toSet())
    }

    @Test
    fun anchorTransformLocalWorldRoundTrip() {
        // 非单位、含平移与循环置换正交轴的 anchor 变换。
        val transform = AnchorTransform(
            origin = Vec3(0.1f, 0.2f, 0.3f),
            xAxis = Vec3(0f, 0f, 1f),
            yAxis = Vec3(1f, 0f, 0f),
            zAxis = Vec3(0f, 1f, 0f),
        )
        val local = Vec3(0.05f, -0.02f, 0.03f)
        val world = transform.toWorld(local)
        assertVec(Vec3(0.08f, 0.23f, 0.35f), world)
        assertVec(local, transform.toLocal(world))

        val basis = transform.toBasis()
        assertEquals(4, basis.size)
        val rebuilt = AnchorTransform.fromBasis(basis)!!
        assertVec(transform.origin, rebuilt.origin)
        assertVec(transform.xAxis, rebuilt.xAxis)
        assertNull(AnchorTransform.fromBasis(listOf(Vec3.ZERO, Vec3.X)))
    }

    @Test
    fun profileJsonRoundTripAndRestoreFrame() {
        val anchor = AnchorTransform.IDENTITY
        val worldMarks = listOf(
            Vec3(0f, 0.7f, -0.8f),
            Vec3(0.1f, 0.7f, -0.8f),
            Vec3(0f, 0.7f, -0.9f),
        )
        val localMarks = AnchorTransform.fromFrameAnchor(anchor, worldMarks)
        val frame = PaperFrame.fromMarks(worldMarks[0], worldMarks[1], worldMarks[2])!!
        val profile = CalibrationProfile(
            referenceId = "leaf-ginkgo",
            anchorUuid = "anchor-uuid-42",
            localMarks = localMarks,
            frameWidthM = frame.widthM,
            frameHeightM = frame.heightM,
            frame = frame,
            basisBaseline = anchor.toBasis(),
            adjustments = Adjustments(opacity = 0.62f, ink = InkColor.JADE, rotationDeg = 12),
            createdAtEpochMs = 1_764_800_000_000L,
        )

        val json = TraceCodec.profileToJson(profile)
        val restored = TraceCodec.profileFromJson(json)!!
        assertEquals(profile.referenceId, restored.referenceId)
        assertEquals(profile.anchorUuid, restored.anchorUuid)
        assertEquals(3, restored.localMarks.size)
        assertVec(localMarks[0], restored.localMarks[0])
        assertEquals(0.1f, restored.frameWidthM, 1e-6f)
        assertEquals(InkColor.JADE, restored.adjustments.ink)
        assertEquals(12, restored.adjustments.rotationDeg)
        assertEquals(null, restored.invalidatedAtEpochMs)
        assertNotNull(restored.frame)

        // 用同一当前 basis 恢复 frame，应与原 frame 等价。
        val restoredFrame = restored.restoreFrame(anchor.toBasis())!!
        assertVec(frame.center, restoredFrame.center)
        assertVec(frame.right, restoredFrame.right)
        assertVec(frame.up, restoredFrame.up)
        assertEquals(frame.widthM, restoredFrame.widthM, 1e-6f)
    }

    @Test
    fun profileListCodecSkipsMalformedEntries() {
        val root = JSONObject()
            .put("schemaVersion", 1)
            .put("profiles", org.json.JSONArray()
                .put(TraceCodec.profileToJson(validProfile()))
                .put(JSONObject().put("referenceId", "broken")) // 缺字段
                .put("not-an-object"))
        val profiles = TraceCodec.profilesFromJson(root)
        assertEquals(1, profiles.size)
        assertEquals("leaf-ginkgo", profiles.first().referenceId)
        // 顶层缺数组 → 空列表而非异常。
        assertEquals(emptyList<CalibrationProfile>(), TraceCodec.profilesFromJson(JSONObject("{}")))
        assertNull(TraceCodec.profileFromJson(JSONObject("{}")))
    }

    @Test
    fun anchorCanRestoreChecksMovementCoverageAndInvalidation() {
        val anchor = AnchorTransform.IDENTITY
        val worldMarks = listOf(Vec3.ZERO, Vec3(0.1f, 0f, 0f), Vec3(0f, -0.1f, 0f))
        val profile = CalibrationProfile(
            referenceId = "leaf-ginkgo",
            anchorUuid = "a1",
            localMarks = worldMarks, // identity anchor → local == world
            frameWidthM = 0.1f,
            frameHeightM = 0.1f,
            frame = null,
            basisBaseline = anchor.toBasis(),
            adjustments = Adjustments(),
            createdAtEpochMs = 1L,
        )
        // 真实索引网格形态：把平面展开为 6×5 个网格单元（60 个三角形），
        // 三个标记点分布在不同三角形内部（网格线刻意避开标记坐标），
        // 而不是单个大三角形把所有点包住。
        val triangles = indexedGridMesh(
            x0 = -0.25f, x1 = 0.35f, y0 = -0.35f, y1 = 0.15f, cellsX = 6, cellsY = 5, z = 0f,
        )
        assertTrue(AnchorCodec.canRestore(profile, anchor.toBasis(), triangles))

        // 纸移动 1.2 mm → 不可恢复。
        val movedBasis = anchor.toBasis().map { it + Vec3.X * 0.0012f }
        assertFalse(AnchorCodec.canRestore(profile, movedBasis, triangles))

        // 标记失效 → 不可恢复。
        assertFalse(AnchorCodec.canRestore(profile.invalidated(100L), anchor.toBasis(), triangles))

        // 三点脱离覆盖三角形 → 不可恢复。
        val farTriangles = listOf(Triangle(Vec3(5f, 5f, 0f), Vec3(6f, 5f, 0f), Vec3(5f, 6f, 0f)))
        assertFalse(AnchorCodec.canRestore(profile, anchor.toBasis(), farTriangles))
    }

    /** 生成规则索引平面网格（每单元两个一致绕序三角形，法线 +Z），模拟 PICO 平面索引网格展开。 */
    private fun indexedGridMesh(
        x0: Float, x1: Float, y0: Float, y1: Float,
        cellsX: Int, cellsY: Int, z: Float,
    ): List<Triangle> {
        val dx = (x1 - x0) / cellsX
        val dy = (y1 - y0) / cellsY
        val mesh = ArrayList<Triangle>(cellsX * cellsY * 2)
        for (iy in 0 until cellsY) {
            for (ix in 0 until cellsX) {
                val xa = x0 + ix * dx
                val xb = xa + dx
                val ya = y0 + iy * dy
                val yb = ya + dy
                val p00 = Vec3(xa, ya, z)
                val p10 = Vec3(xb, ya, z)
                val p01 = Vec3(xa, yb, z)
                val p11 = Vec3(xb, yb, z)
                mesh += Triangle(p00, p10, p01)
                mesh += Triangle(p10, p11, p01)
            }
        }
        return mesh
    }

    @Test
    fun practiceRecordsRoundTrip() {
        val records = listOf(
            PracticeRecord("p1", 1000L, 2000L, 1_000L, "leaf-ginkgo", true, 1),
            PracticeRecord("p2", 3000L, 3100L, 100L, null, false, 0),
        )
        val json = TraceCodec.practiceToJson(records)
        val restored = TraceCodec.practiceFromJson(json)
        assertEquals(records, restored)
        assertEquals(emptyList<PracticeRecord>(), TraceCodec.practiceFromJson(JSONObject("{}")))
    }

    @Test
    fun statusKeysCoverEveryErrorAndStep() {
        CalibrationError.entries.forEach { error ->
            assertTrue(error.key.isNotBlank())
            assertTrue(TraceStatusKey.ALL_ERROR_KEYS.contains(error.key))
        }
        CalibrationStep.entries.forEach { step ->
            assertTrue(step.guideKey.isNotBlank())
        }
        // 错误键唯一。
        assertEquals(CalibrationError.entries.size, CalibrationError.entries.map { it.key }.toSet().size)
    }

    private fun validProfile(): CalibrationProfile = CalibrationProfile(
        referenceId = "leaf-ginkgo",
        anchorUuid = "a1",
        localMarks = listOf(Vec3.ZERO, Vec3(0.1f, 0f, 0f), Vec3(0f, -0.1f, 0f)),
        frameWidthM = 0.1f,
        frameHeightM = 0.1f,
        frame = null,
        basisBaseline = AnchorTransform.IDENTITY.toBasis(),
        adjustments = Adjustments(),
        createdAtEpochMs = 1L,
    )
}
