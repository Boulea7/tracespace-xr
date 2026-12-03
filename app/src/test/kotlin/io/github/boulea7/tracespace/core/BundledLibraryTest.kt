package io.github.boulea7.tracespace.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BundledLibraryTest {

    private val expectedIds = listOf(
        "leaf-ginkgo", "branch-sprout", "lotus", "koi", "swallow", "cat-profile",
        "rabbit", "mountain-sun", "cottage", "bicycle", "coffee-still", "mandala",
        "geometric-face", "robot-buddy", "dino", "flower-bouquet",
    )

    @Test
    fun catalogHasExactlySixteenUniqueSpecIds() {
        assertEquals(16, BundledLineArt.items.size)
        assertEquals(expectedIds, BundledLineArt.items.map { it.id })
        assertEquals(expectedIds.size, BundledLineArt.ids.size)
        assertEquals(16, BundledLineArt.items.map { it.id }.toSet().size)
    }

    @Test
    fun everyBundledItemIsOriginalApacheLicensedWithBilingualNames() {
        BundledLineArt.items.forEach { item ->
            assertEquals(SourceKind.BUNDLED, item.sourceKind)
            assertTrue(item.isBundled)
            assertEquals(BundledLineArt.LICENSE, item.license)
            assertTrue(item.displayName.isNotBlank())
            assertTrue(item.nameEn?.isNotBlank() == true)
            assertTrue(item.category?.isNotBlank() == true)
            // 内置条目没有私有副本路径（从矢量资源 / assets 渲染）。
            assertEquals(null, item.storedFile)
            assertEquals(item.displayName, item.displayNameFor(AppLanguage.ZH_CN))
            assertEquals(item.nameEn, item.displayNameFor(AppLanguage.EN_US))
        }
    }

    @Test
    fun defaultReferenceIsGinkgoAndLookupWorks() {
        assertEquals("leaf-ginkgo", BundledLineArt.DEFAULT_ID)
        val ginkgo = BundledLineArt.byId("leaf-ginkgo")!!
        assertEquals("银杏叶", ginkgo.displayName)
        assertEquals("Ginkgo Leaf", ginkgo.nameEn)
        assertEquals(null, BundledLineArt.byId("nope"))
    }

    @Test
    fun libraryUpsertAndRemoveRules() {
        val imported = ReferenceItem(
            id = "imp-x", displayName = "X", sourceKind = SourceKind.SHARE,
            storedFile = "references/imp-x.jpg",
        )
        val withImport = Library.upsertImported(BundledLineArt.items, imported)
        assertEquals(17, withImport.size)

        // 同 id 替换而非重复。
        val updated = imported.copy(displayName = "X2")
        val replaced = Library.upsertImported(withImport, updated)
        assertEquals(17, replaced.size)
        assertEquals("X2", replaced.first { it.id == "imp-x" }.displayName)

        // 内置条目不能作为导入 upsert。
        assertThrows(IllegalArgumentException::class.java) {
            Library.upsertImported(BundledLineArt.items, BundledLineArt.items.first())
        }

        // 内置不可删；导入可删。
        assertEquals(BundledLineArt.items, Library.remove(BundledLineArt.items, "leaf-ginkgo"))
        val afterRemove = Library.remove(replaced, "imp-x")
        assertEquals(16, afterRemove.size)
        assertFalse(afterRemove.any { it.id == "imp-x" })
        // 删除不存在的 id 原样返回。
        assertEquals(afterRemove, Library.remove(afterRemove, "imp-x"))
    }

    @Test
    fun fallbackCurrentIdPrefersGinkgo() {
        val items = Library.upsertImported(BundledLineArt.items, ReferenceItem(
            id = "imp-1", displayName = "I", sourceKind = SourceKind.SAF,
        ))
        assertEquals(BundledLineArt.DEFAULT_ID, Library.fallbackCurrentId(items, "imp-1"))
        // 若删除的正是银杏（实际被禁止），回退到第一个内置。
        val fallback = Library.fallbackCurrentId(BundledLineArt.items, BundledLineArt.DEFAULT_ID)
        assertNotNull(fallback)
        assertTrue(BundledLineArt.ids.contains(fallback))
    }
}
