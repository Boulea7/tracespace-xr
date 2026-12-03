package io.github.boulea7.tracespace.core

/**
 * 内置 16 张原创线稿目录（SPEC §7.4 冻结清单）。
 *
 * 每张同时有 `artwork/lineart/<id>.svg` 母版与
 * `app/src/main/res/drawable/line_<id>.xml`（viewport 500）及
 * `assets/lineart/catalog.json` 台账；本对象是领域层的权威 id / 名称清单，
 * 默认选中 `leaf-ginkgo`（银杏·校准同款）。全部原创 Apache-2.0，
 * 禁止任何对标应用云库或第三方角色来源。
 */
object BundledLineArt {
    const val DEFAULT_ID = "leaf-ginkgo"
    const val LICENSE = "Apache-2.0"

    /** id → 中文名 / English / 分类（与 SPEC §7.4 表格一一对应）。 */
    val items: List<ReferenceItem> = listOf(
        bundled("leaf-ginkgo", "银杏叶", "Ginkgo Leaf", "植物"),
        bundled("branch-sprout", "新芽枝叶", "Sprouting Branch", "植物"),
        bundled("lotus", "莲花", "Lotus", "传统纹样"),
        bundled("koi", "锦鲤", "Koi", "动物"),
        bundled("swallow", "燕子", "Swallow", "动物"),
        bundled("cat-profile", "猫侧脸", "Cat Profile", "动物"),
        bundled("rabbit", "兔子", "Rabbit", "动物"),
        bundled("mountain-sun", "山峦日出", "Mountain Sunrise", "风景"),
        bundled("cottage", "林间小屋", "Cottage", "建筑"),
        bundled("bicycle", "自行车", "Bicycle", "器物"),
        bundled("coffee-still", "咖啡静物", "Coffee Still Life", "器物"),
        bundled("mandala", "曼陀罗", "Mandala", "纹样"),
        bundled("geometric-face", "几何人像", "Geometric Portrait", "几何"),
        bundled("robot-buddy", "小机器人", "Robot Buddy", "趣味"),
        bundled("dino", "简笔恐龙", "Little Dino", "趣味"),
        bundled("flower-bouquet", "花束", "Flower Bouquet", "植物"),
    )

    val ids: Set<String> = items.map { it.id }.toSet()

    fun byId(id: String?): ReferenceItem? = id?.let { key -> items.firstOrNull { it.id == key } }

    private fun bundled(id: String, zh: String, en: String, category: String): ReferenceItem =
        ReferenceItem(
            id = id,
            displayName = zh,
            sourceKind = SourceKind.BUNDLED,
            storedFile = null,
            addedAtEpochMs = 0L,
            license = LICENSE,
            nameEn = en,
            category = category,
        )
}

/**
 * 图库纯操作：导入条目增改、移除（内置 16 张不可删，且不删用户原文件——
 * 这里只操作索引列表；私有副本文件删除由 Android 仓库层执行）。
 */
object Library {

    /** 新增导入条目；同 id 已存在则替换（重新导入同一文件）。 */
    fun upsertImported(items: List<ReferenceItem>, item: ReferenceItem): List<ReferenceItem> {
        require(!item.isBundled) { "Bundled items are seeded, never imported" }
        val index = items.indexOfFirst { it.id == item.id }
        return if (index >= 0) {
            items.toMutableList().also { it[index] = item }
        } else {
            items + item
        }
    }

    /**
     * 移除条目。内置线稿不可删（返回原列表）；导入图从索引移除。
     * 不触碰源 URI 指向的用户原文件。
     */
    fun remove(items: List<ReferenceItem>, id: String): List<ReferenceItem> {
        val target = items.firstOrNull { it.id == id } ?: return items
        if (target.isBundled) return items
        return items.filterNot { it.id == id }
    }

    fun isRemovable(item: ReferenceItem): Boolean = !item.isBundled

    /** 移除当前参考后的回退选择：默认银杏；若默认也不在库中则 null。 */
    fun fallbackCurrentId(items: List<ReferenceItem>, removedId: String): String? {
        if (removedId != BundledLineArt.DEFAULT_ID && items.any { it.id == BundledLineArt.DEFAULT_ID }) {
            return BundledLineArt.DEFAULT_ID
        }
        return items.firstOrNull { it.sourceKind == SourceKind.BUNDLED }?.id
    }
}
