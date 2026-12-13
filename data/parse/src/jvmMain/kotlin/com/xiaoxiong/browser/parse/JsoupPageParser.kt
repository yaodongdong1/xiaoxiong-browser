package com.xiaoxiong.browser.parse

import com.xiaoxiong.browser.model.FormControl
import com.xiaoxiong.browser.model.FormSnapshot
import com.xiaoxiong.browser.model.ParsedPage
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.parser.Parser

/**
 * Jsoup 实现。解析传统文字游戏的极简 HTML：
 * - 全部 `<a>` 视作导航链接；
 * - 所有 `<form>` 视作 POST/GET 表单；
 * - 以 `<br>` 为分界识别"行"，以便建立行级上下文。
 */
class JsoupPageParser : PageParser {
    override fun parse(html: String, url: String, title: String?): ParsedPage {
        val doc = Jsoup.parse(html, url, Parser.htmlParser())
        doc.outputSettings().charset("UTF-8")
        val resolvedTitle = title ?: doc.title()
        val visibleText = doc.text()

        val links = extractLinks(doc, url)
        val forms = extractForms(doc, url)

        return ParsedPage(
            url = doc.baseUri().ifBlank { url },
            title = resolvedTitle,
            text = visibleText,
            html = doc.html(),
            links = links,
            forms = forms,
        )
    }

    private fun extractLinks(doc: Document, baseUrl: String): List<ParsedPage.LinkRef> {
        val all = doc.select("a[href]").toList()
        val rowTexts = splitByBr(doc.body() ?: doc)
        val linkIndex = mutableMapOf<String, Int>()
        var lastRow: String? = null
        val results = mutableListOf<ParsedPage.LinkRef>()
        val siblings: List<String?> = all.mapIndexed { i, _ ->
            if (i == 0) null else all.getOrNull(i - 1)?.text()?.trim()
        }
        val siblingsNext: List<String?> = all.mapIndexed { i, _ ->
            if (i == all.size - 1) null else all.getOrNull(i + 1)?.text()?.trim()
        }
        all.forEachIndexed { i, el ->
            val text = el.text().trim()
            linkIndex[text] = (linkIndex[text] ?: -1) + 1
            val duplicateIndex = linkIndex[text]!!
            val href = try { el.absUrl("href") } catch (_: Exception) { el.attr("href") }
            val row = rowTexts.firstOrNull { it.contains(text) } ?: lastRow ?: text
            lastRow = row
            results += ParsedPage.LinkRef(
                index = i,
                text = text,
                href = href,
                rowText = row,
                duplicateIndex = duplicateIndex,
                prevText = siblings[i],
                nextText = siblingsNext[i],
            )
        }
        return results
    }

    /** 用 br 切分，每段就是一个"行"，即使页面没 table 也能给链接建立上下文。 */
    private fun splitByBr(root: Element): List<String> {
        val out = mutableListOf<String>()
        val parts = root.wholeText().split(Regex("\\s*\\n\\s*|\\s*\\r\\n\\s*"))
        parts.map { it.trim() }.filter { it.isNotBlank() }.forEach { line ->
            out += line
        }
        if (out.isEmpty()) out += root.text()
        return out
    }

    private fun extractForms(doc: Document, baseUrl: String): List<FormSnapshot> {
        val results = mutableListOf<FormSnapshot>()
        doc.select("form").forEachIndexed { idx, formEl ->
            val action = formEl.attr("action").ifBlank { baseUrl }
            val resolvedAction = formEl.baseUri().ifBlank { "" } + action
            val method = formEl.attr("method").ifBlank { "get" }.uppercase()
            val controls = mutableListOf<FormControl>()
            formEl.select("input, textarea, select").forEach { el ->
                controls += buildControl(el)
            }
            val submitKey = controls.firstOrNull {
                (it as? FormControl.SubmitButton) != null
            }?.name
            results += FormSnapshot(
                formIndex = idx,
                formName = formEl.attr("name").ifBlank { null },
                action = resolvedAction,
                method = method,
                controls = controls,
                submitKey = submitKey,
            )
        }
        return results
    }

    private fun buildControl(el: Element): FormControl {
        val name = el.attr("name").ifBlank { null }
        val key = name ?: "#${el.tagName()}:${el.elementIndex()}"
        return when (el.tagName()) {
            "input" -> {
                val type = el.attr("type").ifBlank { "text" }
                when (type) {
                    "hidden" -> FormControl.Hidden(key, name, listOf(el.attr("value")), isEnabled = false)
                    "submit", "button", "image" -> FormControl.SubmitButton(
                        key = key,
                        name = name,
                        values = listOf(el.attr("value").ifBlank { el.text() }),
                        label = el.attr("value").ifBlank { el.text() },
                    )
                    "checkbox" -> FormControl.CheckGroup(
                        key = key,
                        name = name,
                        values = if (el.hasAttr("checked")) listOf(el.attr("value").ifBlank { "on" }) else emptyList(),
                        options = listOf(FormControl.Option(el.attr("value").ifBlank { "on" }, el.text(), el.hasAttr("checked"))),
                        multi = true,
                    )
                    "radio" -> FormControl.CheckGroup(
                        key = key,
                        name = name,
                        values = if (el.hasAttr("checked")) listOf(el.attr("value").ifBlank { "on" }) else emptyList(),
                        options = listOf(FormControl.Option(el.attr("value").ifBlank { "on" }, el.text(), el.hasAttr("checked"))),
                        multi = false,
                    )
                    else -> FormControl.Text(
                        key = key,
                        name = name,
                        values = listOf(el.attr("value")),
                        placeholder = el.attr("placeholder").ifBlank { null },
                    )
                }
            }
            "textarea" -> FormControl.Text(
                key = key,
                name = name,
                values = listOf(el.text()),
                placeholder = el.attr("placeholder").ifBlank { null },
            )
            "select" -> {
                val opts = el.select("option").map { o ->
                    FormControl.Option(o.attr("value").ifBlank { o.text() }, o.text(), o.hasAttr("selected"))
                }
                val selected = opts.filter { it.selected }.map { it.value }
                FormControl.Select(
                    key = key,
                    name = name,
                    values = selected,
                    options = opts,
                    multi = el.hasAttr("multiple"),
                )
            }
            else -> FormControl.Text(key, name, listOf(el.text()))
        }
    }
}
