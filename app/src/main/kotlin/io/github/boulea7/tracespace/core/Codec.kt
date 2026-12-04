package io.github.boulea7.tracespace.core

import org.json.JSONArray
import org.json.JSONObject

/**
 * 持久化模型 ↔ org.json 序列化（SPEC §7.2）。
 *
 * 主源码使用 Android 内置 org.json；JVM 单测通过 `testImplementation(org.json:json)`
 * 使用真实实现。所有 `fromJson` 对缺字段 / 坏值采取「回退默认 / 跳过坏条目」
 * 策略；整文件 JSON 语法损坏由 [JsonFileStore] 的主→.bak→隔离流程处理。
 * 顶层统一 `schemaVersion = 1`，迁移链见 [SchemaMigrations]。
 */
object TraceCodec {

    // ------------------------------------------------------------------ Vec3

    fun vecToJson(v: Vec3): JSONObject = JSONObject()
        .put("x", v.x.toDouble())
        .put("y", v.y.toDouble())
        .put("z", v.z.toDouble())

    fun vecFromJson(o: JSONObject): Vec3 = Vec3(
        x = o.optDouble("x", 0.0).toFloat(),
        y = o.optDouble("y", 0.0).toFloat(),
        z = o.optDouble("z", 0.0).toFloat(),
    )

    private fun vecListToJson(vectors: List<Vec3>): JSONArray = JSONArray().apply {
        vectors.forEach { put(vecToJson(it)) }
    }

    private fun vecListFromJson(array: JSONArray): List<Vec3> =
        (0 until array.length()).mapNotNull { index ->
            runCatching { vecFromJson(array.getJSONObject(index)) }.getOrNull()
        }

    // ------------------------------------------------------------- Adjustments

    fun adjustmentsToJson(a: Adjustments): JSONObject = JSONObject()
        .put("opacity", a.opacity.toDouble())
        .put("scale", a.scale.toDouble())
        .put("rotationDeg", a.rotationDeg)
        .put("ink", a.ink.wire)
        .put("lineArtEnabled", a.lineArtEnabled)
        .put("lineArtStrength", a.lineArtStrength)
        .put("locked", a.locked)
        .put("visible", a.visible)

    fun adjustmentsFromJson(o: JSONObject): Adjustments = AdjustmentsRules.normalized(
        Adjustments(
            opacity = o.optDouble("opacity", AdjustmentLimits.OPACITY_DEFAULT.toDouble()).toFloat(),
            scale = o.optDouble("scale", AdjustmentLimits.SCALE_DEFAULT.toDouble()).toFloat(),
            rotationDeg = o.optInt("rotationDeg", AdjustmentLimits.ROTATION_DEFAULT_DEG),
            ink = InkColor.fromWire(o.optString("ink", InkColor.INK_BLACK.wire)),
            lineArtEnabled = o.optBoolean("lineArtEnabled", false),
            lineArtStrength = o.optInt("lineArtStrength", AdjustmentLimits.STRENGTH_DEFAULT),
            locked = o.optBoolean("locked", false),
            visible = o.optBoolean("visible", true),
        ),
    )

    // ---------------------------------------------------------------- Settings

    fun settingsToJson(s: TraceSettings): JSONObject = JSONObject()
        .put("schemaVersion", CalibrationConstants.SCHEMA_VERSION)
        .put("language", s.language.wire)
        .put("defaultOpacity", s.defaultOpacity.toDouble())
        .put("defaultScale", s.defaultScale.toDouble())
        .put("defaultRotationDeg", s.defaultRotationDeg)
        .put("defaultInk", s.defaultInk.wire)
        .put("defaultLineArtEnabled", s.defaultLineArtEnabled)
        .put("defaultLineArtStrength", s.defaultLineArtStrength)
        .put("reduceTransparency", s.reduceTransparency)
        .put("largeFont", s.largeFont)
        .put("reduceMotion", s.reduceMotion)
        .put("hapticsEnabled", s.hapticsEnabled)
        .put("soundEnabled", s.soundEnabled)
        .put("reticleEnabled", s.reticleEnabled)
        .put("onboardingSeen", s.onboardingSeen)

    fun settingsFromJson(o: JSONObject): TraceSettings = TraceSettings().normalized().copy(
        language = AppLanguage.fromWire(o.optString("language", AppLanguage.ZH_CN.wire)),
        defaultOpacity = o.optDouble("defaultOpacity", AdjustmentLimits.OPACITY_DEFAULT.toDouble()).toFloat(),
        defaultScale = o.optDouble("defaultScale", AdjustmentLimits.SCALE_DEFAULT.toDouble()).toFloat(),
        defaultRotationDeg = o.optInt("defaultRotationDeg", AdjustmentLimits.ROTATION_DEFAULT_DEG),
        defaultInk = InkColor.fromWire(o.optString("defaultInk", InkColor.INK_BLACK.wire)),
        defaultLineArtEnabled = o.optBoolean("defaultLineArtEnabled", false),
        defaultLineArtStrength = o.optInt("defaultLineArtStrength", AdjustmentLimits.STRENGTH_DEFAULT),
        reduceTransparency = o.optBoolean("reduceTransparency", false),
        largeFont = o.optBoolean("largeFont", false),
        reduceMotion = o.optBoolean("reduceMotion", false),
        hapticsEnabled = o.optBoolean("hapticsEnabled", true),
        soundEnabled = o.optBoolean("soundEnabled", true),
        reticleEnabled = o.optBoolean("reticleEnabled", true),
        // 旧档缺键默认 false：老用户升级后也会看到一次三步引导（可在设置重看）。
        onboardingSeen = o.optBoolean("onboardingSeen", false),
    ).normalized()

    // ----------------------------------------------------------------- Library

    fun referenceToJson(item: ReferenceItem): JSONObject = JSONObject()
        .put("id", item.id)
        .put("displayName", item.displayName)
        .put("sourceKind", item.sourceKind.wire)
        .put("sourceUri", item.sourceUri)
        .put("storedFile", item.storedFile)
        .put("width", item.width)
        .put("height", item.height)
        .put("addedAtEpochMs", item.addedAtEpochMs)
        .put("license", item.license)
        .put("nameEn", item.nameEn)
        .put("category", item.category)

    fun referenceFromJson(o: JSONObject): ReferenceItem = ReferenceItem(
        id = o.getString("id"),
        displayName = o.optString("displayName", o.getString("id")),
        sourceKind = SourceKind.fromWire(o.optString("sourceKind", SourceKind.SAF.wire)),
        sourceUri = o.optionalString("sourceUri"),
        storedFile = o.optionalString("storedFile"),
        width = o.optInt("width", 0),
        height = o.optInt("height", 0),
        addedAtEpochMs = o.optLong("addedAtEpochMs", 0L),
        license = o.optionalString("license"),
        nameEn = o.optionalString("nameEn"),
        category = o.optionalString("category"),
    )

    fun libraryToJson(items: List<ReferenceItem>): JSONObject = JSONObject()
        .put("schemaVersion", CalibrationConstants.SCHEMA_VERSION)
        .put("items", JSONArray().apply { items.forEach { put(referenceToJson(it)) } })

    fun libraryFromJson(root: JSONObject): List<ReferenceItem> {
        val array = root.optJSONArray("items") ?: return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            runCatching { referenceFromJson(array.getJSONObject(index)) }.getOrNull()
        }
    }

    // ----------------------------------------------------------------- Profile

    fun frameToJson(frame: PaperFrame): JSONObject = JSONObject()
        .put("center", vecToJson(frame.center))
        .put("right", vecToJson(frame.right))
        .put("up", vecToJson(frame.up))
        .put("normal", vecToJson(frame.normal))
        .put("widthM", frame.widthM.toDouble())
        .put("heightM", frame.heightM.toDouble())

    fun frameFromJson(o: JSONObject): PaperFrame? = runCatching {
        PaperFrame(
            center = vecFromJson(o.getJSONObject("center")),
            right = vecFromJson(o.getJSONObject("right")),
            up = vecFromJson(o.getJSONObject("up")),
            normal = vecFromJson(o.getJSONObject("normal")),
            widthM = o.optDouble("widthM", 0.0).toFloat(),
            heightM = o.optDouble("heightM", 0.0).toFloat(),
        )
    }.getOrNull()

    fun profileToJson(p: CalibrationProfile): JSONObject = JSONObject()
        .put("schemaVersion", p.schemaVersion)
        .put("referenceId", p.referenceId)
        .put("anchorUuid", p.anchorUuid)
        .put("localMarks", vecListToJson(p.localMarks))
        .put("frameWidthM", p.frameWidthM.toDouble())
        .put("frameHeightM", p.frameHeightM.toDouble())
        .put("frame", p.frame?.let { frameToJson(it) })
        .put("basisBaseline", vecListToJson(p.basisBaseline))
        .put("adjustments", adjustmentsToJson(p.adjustments))
        .put("createdAtEpochMs", p.createdAtEpochMs)
        .put("invalidatedAtEpochMs", p.invalidatedAtEpochMs)

    /** 坏 / 缺字段的 profile 返回 null（列表解码跳过该条，不拖垮整文件）。 */
    fun profileFromJson(o: JSONObject): CalibrationProfile? = runCatching {
        val localMarks = vecListFromJson(o.getJSONArray("localMarks"))
        val basis = vecListFromJson(o.getJSONArray("basisBaseline"))
        if (localMarks.size != 3 || basis.size != 4) return@runCatching null
        CalibrationProfile(
            referenceId = o.getString("referenceId"),
            anchorUuid = o.getString("anchorUuid"),
            localMarks = localMarks,
            frameWidthM = o.optDouble("frameWidthM", 0.0).toFloat(),
            frameHeightM = o.optDouble("frameHeightM", 0.0).toFloat(),
            frame = o.optJSONObject("frame")?.let { frameFromJson(it) },
            basisBaseline = basis,
            adjustments = o.optJSONObject("adjustments")?.let { adjustmentsFromJson(it) } ?: Adjustments(),
            createdAtEpochMs = o.optLong("createdAtEpochMs", 0L),
            invalidatedAtEpochMs = if (o.isNull("invalidatedAtEpochMs") || !o.has("invalidatedAtEpochMs")) {
                null
            } else {
                o.optLong("invalidatedAtEpochMs", 0L).takeIf { it > 0L }
            },
            schemaVersion = o.optInt("schemaVersion", CalibrationConstants.SCHEMA_VERSION),
        )
    }.getOrNull()

    fun profilesToJson(profiles: List<CalibrationProfile>): JSONObject = JSONObject()
        .put("schemaVersion", CalibrationConstants.SCHEMA_VERSION)
        .put("profiles", JSONArray().apply { profiles.forEach { put(profileToJson(it)) } })

    fun profilesFromJson(root: JSONObject): List<CalibrationProfile> {
        val array = root.optJSONArray("profiles") ?: return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            runCatching { profileFromJson(array.getJSONObject(index)) }.getOrNull()
        }
    }

    // ---------------------------------------------------------------- Practice

    fun recordToJson(r: PracticeRecord): JSONObject = JSONObject()
        .put("schemaVersion", r.schemaVersion)
        .put("id", r.id)
        .put("startedAtEpochMs", r.startedAtEpochMs)
        .put("endedAtEpochMs", r.endedAtEpochMs)
        .put("activeMs", r.activeMs)
        .put("referenceId", r.referenceId)
        .put("calibrationCompleted", r.calibrationCompleted)
        .put("pausedSegments", r.pausedSegments)

    fun recordFromJson(o: JSONObject): PracticeRecord? = runCatching {
        PracticeRecord(
            id = o.getString("id"),
            startedAtEpochMs = o.getLong("startedAtEpochMs"),
            endedAtEpochMs = o.getLong("endedAtEpochMs"),
            activeMs = o.getLong("activeMs"),
            referenceId = o.optionalString("referenceId"),
            calibrationCompleted = o.optBoolean("calibrationCompleted", false),
            pausedSegments = o.optInt("pausedSegments", 0),
            schemaVersion = o.optInt("schemaVersion", CalibrationConstants.SCHEMA_VERSION),
        )
    }.getOrNull()

    fun practiceToJson(records: List<PracticeRecord>): JSONObject = JSONObject()
        .put("schemaVersion", CalibrationConstants.SCHEMA_VERSION)
        .put("records", JSONArray().apply { records.forEach { put(recordToJson(it)) } })

    fun practiceFromJson(root: JSONObject): List<PracticeRecord> {
        val array = root.optJSONArray("records") ?: return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            runCatching { recordFromJson(array.getJSONObject(index)) }.getOrNull()
        }
    }
}

/** 读取可空字符串字段：键缺失或 JSON null → null；空串保留为空串语义由调用方处理。 */
internal fun JSONObject.optionalString(key: String): String? =
    if (has(key) && !isNull(key)) optString(key) else null
