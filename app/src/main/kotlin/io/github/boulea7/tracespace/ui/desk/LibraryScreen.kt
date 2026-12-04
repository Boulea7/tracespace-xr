package io.github.boulea7.tracespace.ui.desk

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.Text
import io.github.boulea7.tracespace.core.AdjustmentsRules
import io.github.boulea7.tracespace.core.ReferenceItem
import io.github.boulea7.tracespace.core.SourceKind
import io.github.boulea7.tracespace.platform.LaunchActivity
import io.github.boulea7.tracespace.platform.PickerResult
import io.github.boulea7.tracespace.state.TraceSessionController
import io.github.boulea7.tracespace.tokens.TraceTokens
import io.github.boulea7.tracespace.tokens.traceGlassSurface
import io.github.boulea7.tracespace.ui.TraceActions
import io.github.boulea7.tracespace.ui.TraceFeedback
import io.github.boulea7.tracespace.ui.art.BundledArt
import io.github.boulea7.tracespace.ui.art.ReferencePreview
import io.github.boulea7.tracespace.ui.art.ReferenceThumb
import io.github.boulea7.tracespace.ui.components.TraceBadge
import io.github.boulea7.tracespace.ui.components.TraceButton
import io.github.boulea7.tracespace.ui.components.TraceEmptyState
import io.github.boulea7.tracespace.ui.components.TraceGlassCard
import io.github.boulea7.tracespace.ui.components.TraceIconButton
import io.github.boulea7.tracespace.ui.components.TraceMeta
import io.github.boulea7.tracespace.ui.components.TraceTone
import io.github.boulea7.tracespace.ui.components.TraceIcons
import io.github.boulea7.tracespace.ui.rememberStageLaunchGate
import kotlin.math.roundToInt

private enum class LibraryFilter(val key: Int) { ALL(0), BUNDLED(1), MINE(2) }

/** 网格卡片缩略图统一高度（内置矢量为正方形母题，居中绘制）。 */
private val CardThumbHeight = 120.dp

/**
 * W1 S1 图库台（SPEC §5.2）：自适应 2–4 列线稿网格、内置 16 张 + 我的导入、
 * SAF 选图 / GazeDrop 收件箱、卡片选中（Jade 勾选描边 + 短触觉）、
 * 导入图移除、底部紧凑当前参考卡与「开始标定」主动作。
 *
 * 纵向预算按默认 W1 820 dp 重排：顶部标题/导入单行、过滤单行、网格 weight(1)
 * 吃掉剩余空间（反馈条出现时只压缩网格，Dock 与底部状态条始终在流内不重叠），
 * Dock 为单行紧凑卡（预览 96 dp + 名称/一行摘要 + 单个主 CTA；
 * 「打印校准格」由「校准页」根 Tab 承载）。
 */
@Composable
fun LibraryScreen(
    controller: TraceSessionController,
    actions: TraceActions,
    feedback: TraceFeedback,
    activity: LaunchActivity?,
) {
    val state by controller.state.collectAsState()
    val copy = controller.copy
    val opaque = state.settings.reduceTransparency
    var filter by remember { mutableIntStateOf(LibraryFilter.ALL.key) }
    // 首次标定前的权限说明门：已授权直接进 Stage，否则先展示应用内说明卡。
    val launchGate = rememberStageLaunchGate(controller, feedback, actions)

    val items = when (LibraryFilter.entries.first { it.key == filter }) {
        LibraryFilter.ALL -> state.references
        LibraryFilter.BUNDLED -> state.references.filter { it.isBundled }
        LibraryFilter.MINE -> state.references.filterNot { it.isBundled }
    }

    // 根 Box 承载权限说明 overlay（全屏遮罩，覆盖图库内容区）；原 Column
    // 仍是唯一内容流，gate.Host 作为末尾兄弟节点，不进入任何滚动容器。
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(TraceTokens.Space12),
        ) {
            // ---- 标题 + 导入通道（单行；相邻可点控件间距 GapMin=16）----
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(TraceTokens.GapMin),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = copy.libraryTitle,
                        fontSize = TraceTokens.TitleSize,
                        fontWeight = TraceTokens.StrongWeight,
                        color = TraceTokens.TextPrimary,
                    )
                    TraceMeta(text = copy.librarySubtitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                TraceButton(
                    text = copy.pickGazeDrop,
                    onClick = {
                        feedback.select()
                        activity?.pickGazeDrop { result -> handlePickerResult(result, controller, SourceKind.GAZEDROP) }
                    },
                    tone = TraceTone.FROST,
                    leadingIcon = TraceIcons.Inbox,
                    enabled = !controller.importBusy,
                    contentDescription = copy.pickGazeDropDesc,
                )
                TraceButton(
                    text = copy.pickImage,
                    onClick = {
                        feedback.select()
                        activity?.pickImage { result -> handlePickerResult(result, controller, SourceKind.SAF) }
                    },
                    tone = TraceTone.PRIMARY,
                    leadingIcon = TraceIcons.Image,
                    enabled = !controller.importBusy,
                    contentDescription = copy.pickImageDesc,
                )
            }

            // ---- 过滤分段（三个 60 dp 高按钮，间距 GapMin=16）----
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(TraceTokens.GapMin),
            ) {
                FilterChip(copy.filterAll, filter == LibraryFilter.ALL.key, Modifier.weight(1f)) {
                    feedback.select(); filter = LibraryFilter.ALL.key
                }
                FilterChip(copy.filterBundled, filter == LibraryFilter.BUNDLED.key, Modifier.weight(1f)) {
                    feedback.select(); filter = LibraryFilter.BUNDLED.key
                }
                FilterChip(copy.filterMine, filter == LibraryFilter.MINE.key, Modifier.weight(1f)) {
                    feedback.select(); filter = LibraryFilter.MINE.key
                }
            }

            if (controller.importBusy) {
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(TraceTokens.RadiusPill))
                        .traceGlassSurface(
                            shape = RoundedCornerShape(TraceTokens.RadiusPill),
                            fill = TraceTokens.GlassPill,
                            opaque = opaque,
                            elevation = 2.dp,
                        )
                        .padding(horizontal = TraceTokens.CardPadding, vertical = TraceTokens.Space12),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(TraceTokens.Space12),
                ) {
                    Icon(
                        imageVector = TraceIcons.Refresh,
                        contentDescription = null,
                        tint = TraceTokens.Jade,
                        modifier = Modifier.size(22.dp),
                    )
                    TraceMeta(text = copy.importing, color = TraceTokens.TextPrimary, fontWeight = FontWeight.SemiBold)
                }
            }

            // ---- 网格 / 空态 ----
            if (filter == LibraryFilter.MINE.key && items.isEmpty()) {
                TraceEmptyState(
                    title = copy.emptyMineTitle,
                    body = copy.emptyMineBody,
                    actionText = copy.emptyMineAction,
                    onAction = {
                        activity?.pickImage { result -> handlePickerResult(result, controller, SourceKind.SAF) }
                    },
                    icon = TraceIcons.Image,
                    modifier = Modifier.weight(1f),
                )
            } else {
                LazyVerticalGrid(
                    // 自适应 220 dp：默认内容宽下恰好 4 列（卡宽约 247–259 dp），
                    // 窄窗自动降为 3/2 列，落在 SPEC §5.2 的 2–4 列密度区间。
                    columns = GridCells.Adaptive(minSize = 220.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = TraceTokens.Space4),
                    horizontalArrangement = Arrangement.spacedBy(TraceTokens.Space12),
                    verticalArrangement = Arrangement.spacedBy(TraceTokens.Space12),
                ) {
                    items(items, key = { it.id }) { item ->
                        ReferenceCard(
                            item = item,
                            selected = item.id == state.currentId,
                            language = state.language,
                            copy = copy,
                            opaque = opaque,
                            onSelect = {
                                feedback.select()
                                controller.selectReference(item.id)
                            },
                            onRemove = { controller.requestRemoveReference(item.id) },
                        )
                    }
                }
            }

            // ---- 当前参考停靠卡 + 主流程动作（单行紧凑卡）----
            val current = state.current
            if (current != null) {
                SelectedReferenceDock(
                    item = current,
                    controller = controller,
                    opaque = opaque,
                    onStart = launchGate::launch,
                )
            }
        }

        launchGate.Host(opaque = opaque)
    }
}

/**
 * 选择器结果路由：只有真正选定 URI 才导入；用户取消（[PickerResult.cancelled]）
 * 一律 no-op，不置 pickerFailed。启动失败已由 LaunchActivity 的 catch 分支
 * 直接调用 [TraceSessionController.onPickerLaunchFailed]。
 */
private fun handlePickerResult(
    result: PickerResult,
    controller: TraceSessionController,
    channel: SourceKind,
) {
    val uri = result.uri ?: return
    controller.importPicked(uri, channel)
}

@Composable
private fun FilterChip(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    TraceButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        tone = if (selected) TraceTone.PRIMARY else TraceTone.SECONDARY,
    )
}

@Composable
private fun ReferenceCard(
    item: ReferenceItem,
    selected: Boolean,
    language: io.github.boulea7.tracespace.core.AppLanguage,
    copy: io.github.boulea7.tracespace.i18n.TraceCopy,
    opaque: Boolean,
    onSelect: () -> Unit,
    onRemove: () -> Unit,
) {
    val shape = RoundedCornerShape(TraceTokens.RadiusPanel)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .traceGlassSurface(shape = shape, fill = TraceTokens.GlassCard, opaque = opaque)
            .then(
                if (selected) Modifier.border(width = 2.dp, color = TraceTokens.Jade, shape = shape)
                else Modifier,
            )
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
            ) { onSelect() }
            .semantics {
                role = Role.Button
                contentDescription = copy.artThumbDescPrefix + item.displayNameFor(language)
                if (selected) this.selected = true
            }
            .padding(TraceTokens.Space12),
        verticalArrangement = Arrangement.spacedBy(TraceTokens.Space8),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(CardThumbHeight)
                .clip(RoundedCornerShape(TraceTokens.RadiusRow))
                .background(TraceTokens.JadeMist),
            contentAlignment = Alignment.Center,
        ) {
            if (item.isBundled) {
                BundledArt(
                    id = item.id,
                    tint = if (selected) TraceTokens.Jade else TraceTokens.Ink1,
                    modifier = Modifier.size(96.dp),
                    contentDescription = null,
                )
            } else {
                ReferenceThumb(
                    item = item,
                    modifier = Modifier.fillMaxSize(),
                    contentDescription = null,
                )
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(36.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(TraceTokens.Jade),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = TraceIcons.Check,
                        contentDescription = copy.selectedBadge,
                        tint = TraceTokens.AccentInk,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            if (!item.isBundled) {
                TraceIconButton(
                    icon = TraceIcons.Trash,
                    contentDescription = copy.removeReferenceDesc,
                    onClick = onRemove,
                    tone = TraceTone.SECONDARY,
                    iconSize = 20,
                    // 不再用固定 size(48) 锁死约束：定位只保留 align + 4dp 边距，
                    // TraceIconButton 内部 traceHitTarget 的 60dp 最小热区生效。
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp),
                )
            }
        }
        Text(
            text = item.displayNameFor(language),
            fontSize = TraceTokens.BodySize,
            fontWeight = TraceTokens.StrongWeight,
            color = TraceTokens.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(TraceTokens.Space8),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TraceBadge(
                text = sourceLabel(item.sourceKind, copy),
                tone = if (item.isBundled) TraceTone.OK else TraceTone.FROST,
            )
            val category = copy.categoryName(item.category)
            if (category.isNotBlank()) {
                // 分类文本占满剩余宽度并省略，中英长分类不再被卡片圆角裁切。
                TraceMeta(
                    text = category,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun sourceLabel(kind: SourceKind, copy: io.github.boulea7.tracespace.i18n.TraceCopy): String = when (kind) {
    SourceKind.BUNDLED -> copy.sourceBundled
    SourceKind.SAF -> copy.sourceSaf
    SourceKind.GAZEDROP -> copy.sourceGazeDrop
    SourceKind.SHARE -> copy.sourceShare
    SourceKind.USB -> copy.sourceUsb
}

@Composable
private fun SelectedReferenceDock(
    item: ReferenceItem,
    controller: TraceSessionController,
    opaque: Boolean,
    onStart: () -> Unit,
) {
    val state by controller.state.collectAsState()
    val copy = controller.copy
    val adjustments = state.adjustments
    TraceGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(TraceTokens.RadiusWindow),
        fill = TraceTokens.GlassWindowStrong,
        opaque = opaque,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(TraceTokens.CardPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TraceTokens.GapMin),
        ) {
            // 参考预览（内置矢量 / 导入位图），96 dp 落在 88–104 紧凑区间。
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(RoundedCornerShape(TraceTokens.RadiusPanel))
                    .traceGlassSurface(
                        shape = RoundedCornerShape(TraceTokens.RadiusPanel),
                        fill = TraceTokens.GlassCard,
                        opaque = opaque,
                        elevation = 2.dp,
                    ),
            ) {
                if (item.isBundled) {
                    BundledArt(
                        id = item.id,
                        tint = TraceTokens.Ink1,
                        modifier = Modifier.fillMaxSize().padding(8.dp),
                        contentDescription = copy.artThumbDescPrefix + item.displayNameFor(state.language),
                    )
                } else {
                    ReferencePreview(
                        item = item,
                        modifier = Modifier.fillMaxSize(),
                        contentDescription = copy.artThumbDescPrefix + item.displayNameFor(state.language),
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TraceMeta(text = copy.selectedLabel, color = TraceTokens.TextMuted, fontWeight = FontWeight.SemiBold)
                Text(
                    text = item.displayNameFor(state.language),
                    fontSize = TraceTokens.TitleSize,
                    fontWeight = TraceTokens.StrongWeight,
                    color = TraceTokens.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                // 与 W2 同源的实时调整摘要（单行省略；多窗口同步可验证）。
                TraceMeta(
                    text = adjustmentSummary(copy, adjustments, state.language),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = TraceTokens.TextSecondary,
                )
            }

            // 唯一主动作：开始标定。「打印校准格」由「校准页」根 Tab 承载，
            // 不再在停靠卡堆叠第二个 64 dp 按钮。
            TraceButton(
                text = copy.startCalibration,
                onClick = onStart,
                tone = TraceTone.PRIMARY,
                leadingIcon = TraceIcons.FrameCorners,
                contentDescription = copy.startCalibrationDesc,
                modifier = Modifier.height(TraceTokens.ButtonMinHeight),
            )
        }
    }
}

private fun adjustmentSummary(
    copy: io.github.boulea7.tracespace.i18n.TraceCopy,
    adjustments: io.github.boulea7.tracespace.core.Adjustments,
    language: io.github.boulea7.tracespace.core.AppLanguage,
): String = buildString {
    append("${copy.adjOpacity} ${AdjustmentsRules.opacityPercent(adjustments.opacity)}%")
    append(" · ${copy.adjScale} ${(adjustments.scale * 100).roundToInt()}%")
    append(" · ${copy.adjRotation} ${adjustments.rotationDeg}°")
    append(" · ${copy.adjInk} ${inkName(adjustments.ink, language)}")
    if (adjustments.locked) append(" · ${copy.adjLocked}")
    if (!adjustments.visible) append(" · ${copy.adjHidden}")
}

private fun inkName(ink: io.github.boulea7.tracespace.core.InkColor, language: io.github.boulea7.tracespace.core.AppLanguage): String =
    if (language == io.github.boulea7.tracespace.core.AppLanguage.EN_US) ink.displayNameEn else ink.displayNameZh
