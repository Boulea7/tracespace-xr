package io.github.boulea7.tracespace.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import io.github.boulea7.tracespace.core.TraceSettings
import io.github.boulea7.tracespace.spatial.SpatialAudioCuePlayer
import io.github.boulea7.tracespace.spatial.SpatialHapticFeedback
import io.github.boulea7.tracespace.spatial.rememberSpatialAudioCuePlayer
import io.github.boulea7.tracespace.spatial.rememberSpatialHapticFeedback
import io.github.boulea7.tracespace.state.TraceSessionController

/**
 * 跨屏幕统一的刻意提交反馈（SPEC §4 / §8）。
 *
 * 铁律：只在捏合 / 按钮提交、卡片选中、取点成功、标定完成、锁定切换时触发
 * 一次 ≤20 ms 短触觉 + 轻音效；hover、滑块拖动、聚焦零反馈。
 * 触觉 / 音效分别受设置开关控制；平台 API 不可用时底层已 try/catch 静默。
 */
class TraceFeedback(
    private val haptic: SpatialHapticFeedback?,
    private val cue: SpatialAudioCuePlayer?,
    private val settingsProvider: () -> TraceSettings,
) {
    private fun hapticEnabled(): Boolean = settingsProvider().hapticsEnabled
    private fun soundEnabled(): Boolean = settingsProvider().soundEnabled

    /** 通用捏合提交（主按钮 / 确认 / 取点成功 / 标定完成）。 */
    fun commit() {
        if (hapticEnabled()) runCatching { haptic?.commitPinch() }
        if (soundEnabled()) runCatching { cue?.playCommitCue() }
    }

    /** 卡片 / 选项选中（一次更轻的触觉 + 选择音）。 */
    fun select() {
        if (hapticEnabled()) runCatching { haptic?.confirmSelection() }
        if (soundEnabled()) runCatching { cue?.playSelectionCue() }
    }

    /** 锁定 / 解锁切换：SPEC 指定的三类反馈时刻之一。 */
    fun lockToggle() {
        if (hapticEnabled()) runCatching { haptic?.commitPinch() }
        if (soundEnabled()) runCatching { cue?.playCommitCue() }
    }

    /** 关闭窗口 / 面板（仅轻音，无触觉）。 */
    fun close() {
        if (soundEnabled()) runCatching { cue?.playCloseCue() }
    }
}

@Composable
fun rememberTraceFeedback(controller: TraceSessionController): TraceFeedback {
    val haptic = rememberSpatialHapticFeedback()
    val cue = rememberSpatialAudioCuePlayer()
    return remember(controller, haptic, cue) {
        TraceFeedback(haptic, cue) { controller.value.settings }
    }
}
