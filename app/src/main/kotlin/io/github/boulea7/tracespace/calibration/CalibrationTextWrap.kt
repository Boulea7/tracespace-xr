package io.github.boulea7.tracespace.calibration

/**
 * 校准页文案换行器（SPEC §5.3；onboarding 问题 15/16 的打印稿可读性修复）。
 *
 * 旧 `CalibrationSheetRenderer.wrapText` 逐字符累计宽度、超宽就把最后一个
 * 字符移到下一行，英文长句会在单词中间断行（如 `scaled.` 被拆成
 * `scale` / `d.`）。本换行器按书写系统分词：
 *
 * - Latin / 数字 / 标点的连续非空白段视为**不可拆词 token**，只在空格处
 *   断点（空格可断点，行首空格丢弃、行尾空格裁剪）；
 * - CJK 表意文字与全角标点**逐字可断**（中文按字符换行）；
 * - 单个 Latin 词本身宽于 [maxWidthPx] 时才按字符硬断（超长 URL / 型号）；
 * - [text] 为空返回空列表。
 *
 * 宽度由调用方注入 [measure]（打印渲染传 `Paint::measureText`，JVM 单测
 * 传纯计数度量），因此本对象是纯 Kotlin、可在 JVM 单测中直接验证。
 */
object CalibrationTextWrap {

    fun wrap(text: String, maxWidthPx: Int, measure: (String) -> Float): List<String> {
        if (text.isEmpty()) return emptyList()
        require(maxWidthPx > 0) { "maxWidthPx must be positive, was $maxWidthPx" }

        val lines = mutableListOf<String>()
        val current = StringBuilder()
        var currentWidth = 0f

        fun flushLine() {
            while (current.isNotEmpty() && current.last() == ' ') {
                current.deleteCharAt(current.length - 1)
            }
            if (current.isNotEmpty()) lines.add(current.toString())
            current.clear()
            currentWidth = 0f
        }

        var i = 0
        while (i < text.length) {
            val ch = text[i]
            when {
                ch == ' ' || ch == '\t' -> {
                    // 空格是可断点：先挂在当前行尾，断行时由 flushLine 裁掉。
                    if (current.isNotEmpty()) {
                        current.append(' ')
                        currentWidth += measure(ch.toString())
                    }
                    i++
                }

                isCjkBreakable(ch) -> {
                    val charWidth = measure(ch.toString())
                    if (current.isNotEmpty() && currentWidth + charWidth > maxWidthPx) {
                        flushLine()
                    }
                    current.append(ch)
                    currentWidth += charWidth
                    i++
                }

                else -> {
                    // 收集连续的非空白、非 CJK 段（Latin 字母 / 数字 / 标点），
                    // 作为不可拆词 token。
                    val start = i
                    while (i < text.length) {
                        val c = text[i]
                        if (c == ' ' || c == '\t' || isCjkBreakable(c)) break
                        i++
                    }
                    val word = text.substring(start, i)
                    val wordWidth = measure(word)

                    if (wordWidth > maxWidthPx) {
                        // 超长单词：先收尾当前行，再按字符硬断该词。
                        if (current.isNotEmpty()) flushLine()
                        val chunk = StringBuilder()
                        var chunkWidth = 0f
                        for (c in word) {
                            val cw = measure(c.toString())
                            if (chunk.isNotEmpty() && chunkWidth + cw > maxWidthPx) {
                                lines.add(chunk.toString())
                                chunk.clear()
                                chunkWidth = 0f
                            }
                            chunk.append(c)
                            chunkWidth += cw
                        }
                        if (chunk.isNotEmpty()) {
                            current.append(chunk)
                            currentWidth = chunkWidth
                        }
                    } else {
                        val separatorWidth = if (current.isNotEmpty() && current.last() != ' ') {
                            measure(" ")
                        } else {
                            0f
                        }
                        if (current.isNotEmpty() &&
                            currentWidth + separatorWidth + wordWidth > maxWidthPx
                        ) {
                            flushLine()
                            current.append(word)
                            currentWidth = wordWidth
                        } else {
                            if (separatorWidth > 0f) {
                                current.append(' ')
                                currentWidth += separatorWidth
                            }
                            current.append(word)
                            currentWidth += wordWidth
                        }
                    }
                }
            }
        }
        flushLine()
        return lines
    }

    /** CJK 表意文字、CJK 标点与全角形式：逐字可断。 */
    private fun isCjkBreakable(ch: Char): Boolean {
        val script = try {
            Character.UnicodeScript.of(ch.code)
        } catch (_: Throwable) {
            Character.UnicodeScript.UNKNOWN
        }
        if (script == Character.UnicodeScript.HAN) return true
        // CJK 符号和标点（U+3000–U+303F）、全角拉丁 / 形式（U+FF00–U+FFEF）。
        return ch in '　'..'〿' || ch in '＀'..'￯'
    }
}
