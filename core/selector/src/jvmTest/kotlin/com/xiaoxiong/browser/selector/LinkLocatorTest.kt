package com.xiaoxiong.browser.selector

import com.xiaoxiong.browser.model.ParsedPage
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LinkLocatorTest {

    private fun fakePage(vararg links: Triple<String, String, String>): ParsedPage {
        return ParsedPage(
            url = "http://game/",
            title = "t",
            text = links.joinToString("\n") { it.second },
            html = "",
            links = links.mapIndexed { i, t ->
                val (text, href, row) = t
                ParsedPage.LinkRef(
                    index = i,
                    text = text,
                    href = href,
                    rowText = row,
                    duplicateIndex = 0,
                    prevText = if (i == 0) null else links[i - 1].first,
                    nextText = if (i == links.size - 1) null else links[i + 1].first,
                )
            }.also { list ->
                // 重算 duplicateIndex
                val counts = mutableMapOf<String, Int>()
                list.forEachIndexed { i, _ ->
                    val key = list[i].text
                    counts[key] = (counts[key] ?: -1) + 1
                    list[i] = list[i].copy(duplicateIndex = counts[key]!!)
                }
            },
            forms = emptyList(),
        )
    }

    @Test
    fun `unique anchor matches with duplicateIndex omitted`() {
        val page = fakePage(
            Triple("刷新", "u4e", "刷新 商城"),
            Triple("商城", "u4f", "刷新 商城"),
        )
        val locator = LinkLocator(text = "刷新")
        val cands = locator.matchCandidates(page)
        assertEquals(1, cands.size)
        assertEquals("刷新", cands.first().link.text)
    }

    @Test
    fun `duplicate anchors require row context or duplicateIndex to resolve uniquely`() {
        val page = fakePage(
            Triple("珍惜当下", "u55", "玩家A: 珍惜当下"),
            Triple("珍惜当下", "u56", "玩家B: 珍惜当下"),
        )
        // 没 rowContains / duplicateIndex 会匹配到两个
        val wide = LinkLocator(text = "珍惜当下").matchCandidates(page)
        assertEquals(2, wide.size)

        // 行上下文消歧
        val narrow = LinkLocator(
            text = "珍惜当下",
            rowContains = listOf("玩家B"),
        ).matchCandidates(page)
        assertEquals(1, narrow.size)
        assertTrue(narrow.first().unique)

        // duplicateIndex 也能消歧
        val byIndex = LinkLocator(text = "珍惜当下", duplicateIndex = 1).matchCandidates(page)
        assertEquals(1, byIndex.size)
        assertTrue(byIndex.unique)
    }

    @Test
    fun `prevText nextText help distinguish same-text anchors on adjacent rows`() {
        val page = fakePage(
            Triple("方向", "a", "方向 攻击"),
            Triple("攻击", "b", "方向 攻击"),
            Triple("攻击", "c", "攻击 逃跑"),
        )
        val locator = LinkLocator(text = "攻击", prevText = "方向")
        val cands = locator.matchCandidates(page)
        assertEquals(1, cands.size)
        assertEquals("方向 攻击", cands.first().link.rowText)
    }

    @Test
    fun `pageIndex works as final fallback`() {
        val page = fakePage(
            Triple("攻击", "b", "方向 攻击"),
            Triple("攻击", "c", "攻击 逃跑"),
        )
        val locator = LinkLocator(text = "攻击", pageIndex = 1)
        val cands = locator.matchCandidates(page)
        assertEquals(1, cands.size)
    }

    @Test
    fun `no match when constraint contradicts`() {
        val page = fakePage(
            Triple("攻击", "b", "方向 攻击"),
        )
        val locator = LinkLocator(text = "攻击", rowContains = listOf("不存在的玩家"))
        val cands = locator.matchCandidates(page)
        assertTrue(cands.isEmpty())
        assertFalse(cands.any { it.unique })
    }
}
