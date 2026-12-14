package com.xiaoxiong.browser.runtime

import com.xiaoxiong.browser.selector.FormControl
import com.xiaoxiong.browser.selector.FormSnapshot
import com.xiaoxiong.browser.selector.LinkRef
import com.xiaoxiong.browser.selector.ParsedPage
import org.jsoup.Jsoup
import org.jsoup.parser.Parser

object PageParser {
    fun parse(html: String, url: String, title: String? = null): ParsedPage {
        val doc = Jsoup.parse(html, url, Parser.htmlParser())
        doc.outputSettings().charset("UTF-8")
        val resolvedTitle = title ?: doc.title()
        val links = extractLinks(doc)
        val forms = extractForms(doc)
        return ParsedPage(url = doc.baseUri().ifBlank { url }, title = resolvedTitle,
            text = doc.text(), html = doc.html(), links = links, forms = forms)
    }

    private fun extractLinks(doc: org.jsoup.nodes.Document): List<LinkRef> {
        val all = doc.select("a[href]").toList()
        val rowTexts = splitByBr(doc.body() ?: doc)
        val counts = mutableMapOf<String, Int>()
        return all.mapIndexed { i, el ->
            val text = el.text().trim()
            counts[text] = (counts[text] ?: -1) + 1
            LinkRef(index = i, text = text,
                href = runCatching { el.absUrl("href") }.getOrElse { el.attr("href") },
                rowText = rowTexts.firstOrNull { it.contains(text) } ?: text,
                duplicateIndex = counts[text]!!,
                prevText = if (i == 0) null else all.getOrNull(i - 1)?.text()?.trim(),
                nextText = if (i == all.size - 1) null else all.getOrNull(i + 1)?.text()?.trim())
        }
    }

    private fun splitByBr(root: org.jsoup.nodes.Element): List<String> {
        val parts = root.wholeText().split(Regex("\\s*\\n\\s*"))
        val out = parts.map { it.trim() }.filter { it.isNotBlank() }
        return if (out.isEmpty()) listOf(root.text()) else out
    }

    private fun extractForms(doc: org.jsoup.nodes.Document): List<FormSnapshot> =
        doc.select("form").mapIndexed { idx, fe ->
            val action = fe.attr("action").ifBlank { "" }
            val resolvedAction = if (action.startsWith("http") || action.startsWith("//")) action
                else fe.baseUri().ifBlank { "" } + (if (action.startsWith("/")) action else "/$action")
            val method = fe.attr("method").ifBlank { "get" }.uppercase()
            val controls = fe.select("input, textarea, select").mapIndexed { ci, el -> buildControl(el, ci) }
            FormSnapshot(formIndex = idx, formName = fe.attr("name").ifBlank { null },
                action = resolvedAction.ifBlank { fe.baseUri().ifBlank { "" } }, method = method,
                controls = controls, submitKey = controls.firstOrNull { it.type == "submit" }?.name)
        }

    private fun buildControl(el: org.jsoup.nodes.Element, indexInForm: Int): FormControl {
        val name = el.attr("name").ifBlank { null }
        val key = name ?: "#${el.tagName()}:$indexInForm"
        val tag = el.tagName()
        return when (tag) {
            "input" -> when (val t = el.attr("type").ifBlank { "text" }) {
                "hidden" -> FormControl(key, name, listOf(el.attr("value")), false, type = "hidden")
                "submit", "button", "image" -> FormControl(key, name,
                    listOf(el.attr("value").ifBlank { el.text() }), true,
                    label = el.attr("value").ifBlank { el.text() }, type = "submit")
                "checkbox", "radio" -> FormControl(key, name,
                    if (el.hasAttr("checked")) listOf(el.attr("value").ifBlank { "on" }) else emptyList(),
                    true, type = t)
                else -> FormControl(key, name, listOf(el.attr("value")), true, type = t)
            }
            "textarea" -> FormControl(key, name, listOf(el.text()), true,
                label = el.attr("placeholder").ifBlank { null }, type = "textarea")
            "select" -> FormControl(key, name,
                el.select("option").filter { it.hasAttr("selected") }.map { o -> o.attr("value").ifBlank { o.text() } },
                true, type = "select")
            else -> FormControl(key, name, listOf(el.text()), true, type = tag)
        }
    }
}
