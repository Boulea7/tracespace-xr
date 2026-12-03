package io.github.boulea7.tracespace.core

/**
 * 标定 profile 与锚点局部坐标编解码模型（SPEC §5.6 / §7.2 / §7.3）。
 *
 * `profiles.json` 按 referenceId 保存一条最近 profile：
 * anchorUuid、三点在锚点局部坐标系的坐标、frame 宽高、anchor transform
 * 原点 + 三轴基线 `basisBaseline`、全部 adjustments、时间戳与 schemaVersion；
 * 失效后保留记录但写 [invalidatedAtEpochMs]，下次不自动恢复。
 */
data class CalibrationProfile(
    val referenceId: String,
    val anchorUuid: String,
    /** 三点（左上 / 右上 / 左下）在锚点局部坐标系中的坐标。 */
    val localMarks: List<Vec3>,
    val frameWidthM: Float,
    val frameHeightM: Float,
    /** 标定时重建的 frame（世界坐标快照，便于测试与诊断；恢复时以当前 anchor 重建）。 */
    val frame: PaperFrame?,
    /**
     * 锚点房间基线（持久化格式）：适配器变换单位 LocalBasis 产出的四个**世界点**
     * `[originPoint, originPoint+xTip, originPoint+yTip, originPoint+zTip]`
     * （与 `StageAnchorData.basis` 同形）。漂移比较逐点进行；构造轴变换用
     * [AnchorTransform.fromBasisPoints]。原点在 0 且轴与世界轴重合时，
     * 点形式与 `[origin, xAxis, yAxis, zAxis]` 轴形式重合。
     */
    val basisBaseline: List<Vec3>,
    val adjustments: Adjustments,
    val createdAtEpochMs: Long,
    val invalidatedAtEpochMs: Long? = null,
    val schemaVersion: Int = CalibrationConstants.SCHEMA_VERSION,
) {
    /** 标记失效（幂等：已有失效时间则保留首次）。 */
    fun invalidated(nowMs: Long): CalibrationProfile =
        if (invalidatedAtEpochMs != null) this else copy(invalidatedAtEpochMs = nowMs)

    val isInvalidated: Boolean get() = invalidatedAtEpochMs != null

    /**
     * 用当前房间 basis 把局部三点变回世界坐标并重建 frame（SPEC §5.6 恢复工厂）。
     *
     * 房间 basis 是适配器把单位 `LocalBasis=[O_local, X, Y, Z]` 经锚点仿射
     * （w=1，含平移列）变换后得到的**四个世界点** `[O, O+Rx, O+Ry, O+Rz]`，
     * 必须经 [AnchorTransform.fromBasisPoints] 还原轴契约；不能用
     * [AnchorTransform.fromBasis] 把 basis[1..3] 直接当单位轴。
     */
    fun restoreFrame(currentBasis: List<Vec3>): PaperFrame? {
        val transform = AnchorTransform.fromBasisPoints(currentBasis) ?: return null
        if (localMarks.size != 3) return null
        val worldMarks = localMarks.map { transform.toWorld(it) }
        return PaperFrame.fromMarks(worldMarks[0], worldMarks[1], worldMarks[2])
    }
}

/**
 * 锚点变换（原点 + 正交三轴）。局部坐标 → 世界：
 * `world = origin + xAxis·lx + yAxis·ly + zAxis·lz`。
 * 生产层由 PICO anchor pose 的 translation + rotation 基向量构造；
 * 核心只做纯数学与往返。
 */
data class AnchorTransform(
    val origin: Vec3,
    val xAxis: Vec3,
    val yAxis: Vec3,
    val zAxis: Vec3,
) {
    fun toWorld(local: Vec3): Vec3 =
        origin + xAxis * local.x + yAxis * local.y + zAxis * local.z

    fun toLocal(world: Vec3): Vec3 {
        val d = world - origin
        return Vec3(d.dot(xAxis), d.dot(yAxis), d.dot(zAxis))
    }

    /** 基线向量列表（持久化格式）：原点 + 三轴。 */
    fun toBasis(): List<Vec3> = listOf(origin, xAxis, yAxis, zAxis)

    companion object {
        /** 单位锚点变换（原点在 0，轴与世界轴重合）。 */
        val IDENTITY = AnchorTransform(Vec3.ZERO, Vec3.X, Vec3.Y, Vec3.Z)

        /**
         * 轴契约构造：`basis = [origin, xAxis, yAxis, zAxis]`，后三个向量
         * 本身就是基轴方向（测试夹具 / [toBasis] 往返用）。
         * 生产房间 basis 是四个变换后世界点，请改用 [fromBasisPoints]。
         */
        fun fromBasis(basis: List<Vec3>): AnchorTransform? {
            if (basis.size != 4) return null
            return AnchorTransform(basis[0], basis[1], basis[2], basis[3])
        }

        /**
         * 房间点 basis → 锚点轴契约（真机形状）：生产适配层
         * `PicoStageTrackingSources.toStageAnchorData` 用 `Matrix4.transformPoint`
         * 以 w=1 变换单位 `LocalBasis=[(0,0,0),(1,0,0),(0,1,0),(0,0,1)]`，
         * 产出四个世界点 `[O, O+Rx, O+Ry, O+Rz]`（标准仿射乘法含平移列）。
         * 因此 `basis[0]` 是原点，三轴为 `basis[i] - basis[0]`。
         *
         * 仅接受 size==4 且四个点全有限；否则返回 null（调用方按数据缺失 /
         * 恢复失败处理）。原点为 0 的单位 basis 下本构造与 [fromBasis] 重合。
         */
        fun fromBasisPoints(basis: List<Vec3>): AnchorTransform? {
            if (basis.size != 4) return null
            if (basis.any { !it.isFinite() }) return null
            val origin = basis[0]
            return AnchorTransform(
                origin = origin,
                xAxis = basis[1] - origin,
                yAxis = basis[2] - origin,
                zAxis = basis[3] - origin,
            )
        }

        /** 由世界三点 + 标定 frame 构造锚点局部坐标（测试 / 恢复往返用）。 */
        fun fromFrameAnchor(anchor: AnchorTransform, worldMarks: List<Vec3>): List<Vec3> =
            worldMarks.map { anchor.toLocal(it) }
    }
}

/**
 * Anchor / basis 规则门面：漂移边界与覆盖校验直接复用 [CalibrationRules]，
 * 单独命名以便 Android 跟踪层与测试按 SPEC 词汇调用。
 */
object AnchorCodec {
    /** basis 基线相对当前是否移动（1 mm 阈值；0.9 mm 不动 / 1.1 mm 动）。 */
    fun surfaceMoved(baseline: List<Vec3>, current: List<Vec3>): Boolean =
        CalibrationRules.surfaceMoved(baseline, current)

    /** 恢复三点是否被当前索引三角形覆盖。 */
    fun coversPoint(point: Vec3, triangles: List<Triangle>): Boolean =
        CalibrationRules.coversPoint(point, triangles)

    /** 完整恢复前置校验：anchor 存在、未移动、三点覆盖通过。 */
    fun canRestore(
        profile: CalibrationProfile,
        currentBasis: List<Vec3>,
        triangles: List<Triangle>,
    ): Boolean {
        if (profile.isInvalidated) return false
        val currentTransform = AnchorTransform.fromBasisPoints(currentBasis) ?: return false
        if (CalibrationRules.surfaceMoved(profile.basisBaseline, currentBasis)) return false
        val worldMarks = profile.localMarks.map { currentTransform.toWorld(it) }
        return worldMarks.size == 3 && worldMarks.all { CalibrationRules.coversPoint(it, triangles) }
    }
}
