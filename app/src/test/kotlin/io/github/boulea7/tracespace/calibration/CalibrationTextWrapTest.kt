package io.github.boulea7.tracespace.calibration

import io.github.boulea7.tracespace.i18n.TraceI18n
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [CalibrationTextWrap] 纯 JVM 测试：用计数度量（ASCII 字符 6 px、
 * CJK 字符 10 px、空格 4 px）代替 Android Paint，锁定
 * 「Latin 按词不断、CJK 逐字断、超长词硬断、空串空列表」四条规则，
 * 并用定稿英文 CAL_STEP1_BODY 断言不会在单词中间换行。
 */
class CalibrationTextWrapTest {

    /** 计数度量：与任务约定一致的纯函数宽度。 */
    private val countingMeasure: (String) -> Float = { s ->
        var width = 0
        for (ch in s) {
            width += when {
                ch == ' ' -> 4
                isCjk(ch) -> 10
                else -> 6
            }
        }
        width.toFloat()
    }

    private fun isCjk(ch: Char): Boolean =
        Character.UnicodeScript.of(ch.code) == Character.UnicodeScript.HAN ||
            ch in '　'..'〿' || ch in '＀'..'￯'

    @Test
    fun emptyTextReturnsEmptyList() {
        assertEquals(emptyList<String>(), CalibrationTextWrap.wrap("", 100, countingMeasure))
    }

    @Test
    fun cjkBreaksPerCharacter() {
        // 每行最多 3 个 CJK 字（3 × 10 = 30 ≤ maxWidth 30）。
        val lines = CalibrationTextWrap.wrap("一二三四五六七八九十", 30, countingMeasure)
        assertEquals(listOf("一二三", "四五六", "七八九", "十"), lines)
    }

    @Test
    fun latinBreaksAtSpacesAndNeverSplitsWords() {
        val text = "Choose Actual size / 100% and turn off Fit to page, or the 100 mm box will be scaled."
        // 用定稿英文 CAL_STEP1_BODY 同句（直接取双语表，锁定真实文案）。
        val finalized = TraceI18n.EN_US.calStep1Body
        assertEquals(text, finalized)

        val maxWidth = 110
        val lines = CalibrationTextWrap.wrap(finalized, maxWidth, countingMeasure)

        // 所有行宽不超过上限。
        lines.forEach { line ->
            assertTrue("line too wide: '$line' (${countingMeasure(line)} > $maxWidth)",
                countingMeasure(line) <= maxWidth.toFloat())
        }
        // 断点都在空格处：用单空格把行拼回必须与原文逐字一致
        // （算法在断行处裁掉行尾空格，拼接空格即还原断点空格）。
        assertEquals(finalized, lines.joinToString(" "))
        // 显式断言没有任何单词被拆到两行：每行的每个空白分词都必须是
        // 原文词序列中的完整 token（含标点附着）。
        val originalTokens = finalized.split(' ').filter { it.isNotEmpty() }
        lines.forEach { line ->
            line.split(' ').filter { it.isNotEmpty() }.forEach { token ->
                assertTrue("word split mid-line: '$token' not in original tokens",
                    token in originalTokens)
            }
        }
    }

    @Test
    fun cjkFinalizedSentenceWrapsByCharacterWithoutOverflow() {
        val zh = TraceI18n.ZH_CN.calStep1Body
        val maxWidth = 120
        val lines = CalibrationTextWrap.wrap(zh, maxWidth, countingMeasure)
        assertTrue(lines.size > 1)
        lines.forEach { line ->
            assertTrue("line overflow: '$line'", countingMeasure(line) <= maxWidth.toFloat())
        }
        // 中文逐字断：所有非空白字符按序保留（断行处的空格作为断点被裁掉，
        // 行尾空格在绘制时本就不可见）；纯中文逐字切分由 cjkBreaksPerCharacter 锁定。
        assertEquals(
            zh.filterNot { it.isWhitespace() },
            lines.joinToString("").filterNot { it.isWhitespace() },
        )
    }

    @Test
    fun overlongSingleLatinWordIsHardBroken() {
        val word = "abcdefghijklmnopqrstuvwxyz" // 26 × 6 = 156 px
        val lines = CalibrationTextWrap.wrap(word, 40, countingMeasure)
        // 每块最多 6 个 ASCII 字符（6 × 6 = 36 ≤ 40；7 × 6 = 42 > 40）。
        assertEquals(listOf("abcdef", "ghijkl", "mnopqr", "stuvwx", "yz"), lines)
    }

    @Test
    fun longWordAfterShortTextFlushesCurrentLineFirst() {
        val lines = CalibrationTextWrap.wrap("ab abcdefghijklmnopqrstuvwxyz", 40, countingMeasure)
        // 第一行是已有的短词 "ab"（带空格的词放不下时先收尾），
        // 随后超长词按 6 字符硬断。
        assertEquals(
            listOf("ab", "abcdef", "ghijkl", "mnopqr", "stuvwx", "yz"),
            lines,
        )
    }

    @Test
    fun singleShortLineIsReturnedAsIs() {
        val lines = CalibrationTextWrap.wrap("A4 100mm", 500, countingMeasure)
        assertEquals(listOf("A4 100mm"), lines)
    }
}
