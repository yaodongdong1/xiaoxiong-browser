package com.xiaoxiong.browser.selector

import com.xiaoxiong.browser.dsl.FormLocator
import com.xiaoxiong.browser.dsl.LinkLocator

data class Candidate(val link: LinkRef, val score: Int) { val unique: Boolean get() = score <= 1 }

fun LinkLocator.matchCandidates(page: ParsedPage): List<Candidate> {
    val normText = text.trim()
    val rowWant = rowContains.map { it.trim() }
    val prevTxt = prevText
    val nextTxt = nextText
    return page.links
        .filter { it.text.trim() == normText }
        .mapNotNull { link ->
            val dupeOk = duplicateIndex == null || link.duplicateIndex == duplicateIndex
            val rowOk = rowWant.all { link.rowText.contains(it) }
            val prevOk = prevTxt == null || link.prevText?.trim() == prevTxt.trim()
            val nextOk = nextTxt == null || link.nextText?.trim() == nextTxt.trim()
            val pageIndexOk = pageIndex == null || link.index == pageIndex
            if (!(dupeOk && rowOk && prevOk && nextOk && pageIndexOk)) return@mapNotNull null
            val score = (rowWant.size - rowWant.count { link.rowText.contains(it) }) +
                    (if (prevTxt != null && link.prevText != prevTxt) 3 else 0) +
                    (if (nextTxt != null && link.nextText != nextTxt) 3 else 0) -
                    (if (duplicateIndex != null) 1 else 0) -
                    (if (pageIndex != null) 2 else 0)
            Candidate(link, score)
        }
        .sortedBy { it.score }
}

fun FormLocator.findForm(page: ParsedPage): FormSnapshot? {
    val methodU = method?.uppercase()
    val actC = actionContains
    val fName = formName
    val fIdx = formIndex
    val fName2 = fieldName
    val md = method
    val ranked = page.forms.map { f ->
        var s = 0
        if (fName != null && f.formName != fName) s += 5
        if (actC != null && !f.action.contains(actC)) s += 4
        if (md != null && f.method.uppercase() != methodU) s += 3
        if (fIdx != null && f.formIndex != fIdx) s += 6
        if (fName2 != null && f.controls.none { it.name == fName2 }) s += 8
        f to s
    }.sortedBy { it.second }
    return ranked.firstOrNull { it.second < 10 }?.first
}

object LocatorBuilder {
    fun build(page: ParsedPage, target: LinkRef): List<Pair<LinkLocator, String>> {
        val out = mutableListOf<Pair<LinkLocator, String>>()
        if (page.links.count { it.text.trim() == target.text.trim() } > 1) {
            out += LinkLocator(text = target.text.trim(), duplicateIndex = target.duplicateIndex) to "精确文本+序号"
        } else {
            out += LinkLocator(text = target.text.trim()) to "精确文本"
        }
        out += LinkLocator(
            text = target.text.trim(),
            rowContains = listOf(target.rowText.trim()),
            prevText = target.prevText?.trim(), nextText = target.nextText?.trim(),
            duplicateIndex = target.duplicateIndex,
        ) to "行上下文+兄弟"
        out += LinkLocator(text = target.text.trim(), pageIndex = target.index) to "全局序号(兜底)"
        return out
    }
}
