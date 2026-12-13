package com.xiaoxiong.browser.selector

import com.xiaoxiong.browser.dsl.ActionKind
import com.xiaoxiong.browser.dsl.ClickIntent
import com.xiaoxiong.browser.dsl.ReplayMode
import com.xiaoxiong.browser.dsl.ScriptAst
import com.xiaoxiong.browser.model.ParsedPage
import kotlinx.serialization.Serializable

/**
 * 链接定位器：按"语义优先"原则设计。
 * - 文本、行上下文、前后兄弟、同文本序号、页面内全局序号共同决定评分。
 * - href 里的 cmd 不能作为稳定依据，只用于辅助提示。
 */
@Serializable
data class LinkLocator(
    /** 精确文本（去空白）。 */
    val text: String,
    /** 文本中的序号（从 0 开始）。null 表示不限制。 */
    val duplicateIndex: Int? = null,
    /** 所在行包含的子串（可多个 AND）。 */
    val rowContains: List<String> = emptyList(),
    /** 前一链接文本（可选）。 */
    val prevText: String? = null,
    /** 后一链接文本（可选）。 */
    val nextText: String? = null,
    /** 页面内所有链接的全局序号，兜底。 */
    val pageIndex: Int? = null,
) {
    /** 候选评分：越低越靠前；0 表示"完美匹配且唯一"。 */
    fun matchCandidates(page: ParsedPage): List<Candidate> {
        val normText = text.trim()
        val rowWant = rowContains.map { it.trim() }
        return page.links
            .filter { it.text.trim() == normText }
            .mapNotNull { link ->
                val dupeIndexOk = duplicateIndex == null || link.duplicateIndex == duplicateIndex
                val rowOk = rowWant.all { link.rowText.contains(it) }
                val prevOk = prevText == null || link.prevText?.trim() == prevText.trim()
                val nextOk = nextText == null || link.nextText?.trim() == nextText.trim()
                val pageIndexOk = pageIndex == null || link.index == pageIndex
                if (!(dupeIndexOk && rowOk && prevOk && nextOk && pageIndexOk)) return@mapNotNull null
                val score = score(link, rowWant, prevText, nextText)
                Candidate(link, score)
            }
            .sortedBy { it.score }
    }

    private fun score(
        link: ParsedPage.LinkRef,
        rowWant: List<String>,
        prevText: String?,
        nextText: String?,
    ): Int {
        var s = 0
        s += rowWant.size - link.rowText.countSubstrings(rowWant)
        if (prevText != null && link.prevText != prevText) s += 3
        if (nextText != null && link.nextText != nextText) s += 3
        if (duplicateIndex != null) s -= 1
        if (pageIndex != null) s -= 2
        return s
    }

    private fun String.countSubstrings(list: List<String>): Int =
        list.count { contains(it) }
}

data class Candidate(val link: ParsedPage.LinkRef, val score: Int) {
    val unique: Boolean get() = score <= 1
}

/**
 * 表单定位器：按 name / formIndex 定位，对没有 id/name 的老页面兜底。
 */
@Serializable
data class FormLocator(
    /** form name；没有时用 null。 */
    val formName: String? = null,
    /** action 的归一化子串匹配（不依赖动态 cmd）。 */
    val actionContains: String? = null,
    /** method：null 表示不限。 */
    val method: String? = null,
    /** 字段名/字段 key；null 表示不限。 */
    val fieldName: String? = null,
    /** 字段所在控件的 label 或 placeholder，兜底提示。 */
    val fieldLabel: String? = null,
    /** 页面内表单索引，最终兜底。 */
    val formIndex: Int? = null,
) {
    fun findForm(page: ParsedPage): com.xiaoxiong.browser.model.FormSnapshot? {
        val methodU = method?.uppercase()
        val ranked = page.forms
            .map { it to score(it) }
            .sortedBy { it.second }
        return ranked.firstOrNull { it.second < 10 }?.first
    }

    private fun score(form: com.xiaoxiong.browser.model.FormSnapshot): Int {
        var s = 0
        if (formName != null && form.formName != formName) s += 5
        if (actionContains != null && !form.action.contains(actionContains)) s += 4
        if (method != null && form.method.uppercase() != methodU) s += 3
        if (formIndex != null && form.formIndex != formIndex) s += 6
        if (fieldName != null && form.controls.none { it.name == fieldName }) s += 8
        return s
    }
}

/** 非链接/表单元素定位器，用于 extract、condition。 */
@Serializable
data class ElementLocator(
    /** 标签名，可选。 */
    val tag: String? = null,
    val cssSelector: String? = null,
    val xpath: String? = null,
    /** 文本包含（可多个）。 */
    val textContains: List<String> = emptyList(),
    /** 属性匹配。 */
    val attr: Map<String, String> = emptyMap(),
)

/**
 * 给定录制时的原始 LinkRef，反向生成定位器候选并为每个候选打分。
 * 录制完成时用这个函数把 DOM 元素"压缩"成可保存的 DSL。
 */
object LocatorBuilder {

    /** 从一个已匹配的 LinkRef 生成多种定位器候选，按"最稳定"排序。 */
    fun buildLinkCandidates(
        snapshot: ParsedPage,
        target: ParsedPage.LinkRef,
    ): List<Pair<LinkLocator, String>> {
        val out = mutableListOf<Pair<LinkLocator, String>>()
        val prevLinks = snapshot.links.filter { it.text.trim() == target.text.trim() && it.text.trim() == target.text.trim() }

        // 候选 1：精确文本 + 同文本序号
        if (prevLinks.size > 1) {
            out += LinkLocator(
                text = target.text.trim(),
                duplicateIndex = target.duplicateIndex,
            ) to "精确文本 + 同文本序号"
        } else {
            out += LinkLocator(
                text = target.text.trim(),
                duplicateIndex = target.duplicateIndex,
            ) to "精确文本（唯一）"
        }

        // 候选 2：行上下文 + 前后兄弟
        out += LinkLocator(
            text = target.text.trim(),
            rowContains = listOfNotNull(target.rowText),
            prevText = target.prevText?.trim(),
            nextText = target.nextText?.trim(),
            duplicateIndex = target.duplicateIndex,
        ) to "行上下文 + 前后兄弟"

        // 候选 3：页面内全局序号，最后兜底
        out += LinkLocator(
            text = target.text.trim(),
            pageIndex = target.index,
        ) to "页面内全局序号（兜底）"

        return out
    }
}

/** 动作意图自动标注：从 href / form 推断 ClickIntent。 */
object IntentAnnotator {
    fun annotate(locator: LinkLocator, href: String, snapshot: ParsedPage): ClickIntent {
        val hasForm = snapshot.forms.any { it.action.contains(href.substringBefore('?')) }
        return when {
            href.startsWith("javascript:") -> ClickIntent.Javascript
            href.isBlank() -> ClickIntent.Javascript
            hasForm -> ClickIntent.Submit
            else -> ClickIntent.Navigate
        }
    }

    fun suggestReplayMode(intent: ClickIntent): ReplayMode = when (intent) {
        ClickIntent.Javascript -> ReplayMode.FrontendOnly
        ClickIntent.CustomHttp -> ReplayMode.BackendOnly
        else -> ReplayMode.Automatic
    }
}

// 占位，避免编译警告。脚本模型里没用到的字段也要先占位。
private val ScriptAst.usedInSelector: String
    get() = id
