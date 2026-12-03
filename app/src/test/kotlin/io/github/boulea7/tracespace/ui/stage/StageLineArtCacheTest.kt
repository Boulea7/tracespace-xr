package io.github.boulea7.tracespace.ui.stage

import io.github.boulea7.tracespace.core.LineArt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * [StageLineArtCache] 桶键与烘焙强度一致性测试（评审 finding #13）：
 * 缓存键只含桶号 `strength/10`，烘焙遮罩必须使用桶代表强度 `bucket*10`，
 * 使同一桶内任意滑块值（如 41 与 49）命中同一键且产出同一遮罩曲线输入。
 */
class StageLineArtCacheTest {

    @Test
    fun cacheKeyAndBakedStrengthShareTheSameBucketRepresentative() {
        // 40..49 同属桶 4：键相同，代表强度都是 40。
        assertEquals("ref#4", StageLineArtCache.cacheKey("ref", 41))
        assertEquals("ref#4", StageLineArtCache.cacheKey("ref", 45))
        assertEquals("ref#4", StageLineArtCache.cacheKey("ref", 49))
        assertEquals(40, StageLineArtCache.bucketStrength(41))
        assertEquals(40, StageLineArtCache.bucketStrength(45))
        assertEquals(40, StageLineArtCache.bucketStrength(49))

        // 桶边界与上限。
        assertEquals("ref#0", StageLineArtCache.cacheKey("ref", 0))
        assertEquals(0, StageLineArtCache.bucketStrength(0))
        assertEquals("ref#5", StageLineArtCache.cacheKey("ref", 50))
        assertEquals(50, StageLineArtCache.bucketStrength(50))
        assertEquals("ref#10", StageLineArtCache.cacheKey("ref", 100))
        assertEquals(100, StageLineArtCache.bucketStrength(100))
        // 越界滑块值被 coerceIn 到 0..100。
        assertEquals("ref#10", StageLineArtCache.cacheKey("ref", 130))
        assertEquals(100, StageLineArtCache.bucketStrength(130))

        // 像素烘焙曲线的输入对桶内任意原始强度一致（enhanceMask 内部同样归一化）。
        val darkPixel = 0xFF000000.toInt()
        assertEquals(
            LineArt.enhanceMaskArgb(darkPixel, StageLineArtCache.bucketStrength(41)),
            LineArt.enhanceMaskArgb(darkPixel, StageLineArtCache.bucketStrength(49)),
        )
        // 不同桶代表强度产出不同 alpha，确认该断言确实能区分桶。
        assertNotEquals(
            LineArt.enhanceMaskArgb(darkPixel, 40),
            LineArt.enhanceMaskArgb(darkPixel, 60),
        )
    }
}
