package com.xiaoxiong.browser.recording

import com.xiaoxiong.browser.dsl.*
import com.xiaoxiong.browser.dsl.LoopKind as LoopK
import com.xiaoxiong.browser.selector.LocatorBuilder
import com.xiaoxiong.browser.selector.ParsedPage
import java.util.UUID

/** 从 WebView 采集到的原始事件。与 DOM 强绑定，需要归一化为 Step。 */
sealed class RawEvent {
    data class Click(val snapshot: ClickSnapshot, val pageBefore: ParsedPage) : RawEvent()
    data class Input(val snapshot: InputSnapshot, val pageBefore: ParsedPage) : RawEvent()
    data class Submit(val snapshot: FormSubmitSnapshot, val pageBefore: ParsedPage) : RawEvent()
    data class Navigate(val pageAfter: ParsedPage) : RawEvent()
    data class Fetch(val method: String, val url: String) : RawEvent()
    data class Xhr(val method: String, val url: String) : RawEvent()
}

data class ClickSnapshot(val text: String, val href: String?, val rowText: String,
                         val duplicateIndex: Int, val prevText: String?, val nextText: String?, val pageAnchorIndex: Int)
data class InputSnapshot(val fieldName: String?, val fieldKey: String, val fieldType: String,
                         val placeholder: String, val formAction: String, val formMethod: String,
                         val formIndex: Int, val label: String)
data class FormSubmitSnapshot(val formName: String?, val formAction: String, val formMethod: String,
                              val formIndex: Int, val submitKey: String?, val submitLabel: String,
                              val fields: Map<String, List<String>>)

object EventNormalizer {
    fun buildScript(events: List<RawEvent>, initial: ParsedPage, name: String = "录制脚本"): ScriptAst {
        val steps = mutableListOf<Step>()
        var lastPage = initial
        for (event in events) when (event) {
            is RawEvent.Click -> {
                val target = event.pageBefore.links.firstOrNull {
                    it.text.trim() == event.snapshot.text.trim() && it.duplicateIndex == event.snapshot.duplicateIndex && it.index == event.snapshot.pageAnchorIndex
                } ?: event.pageBefore.links.firstOrNull { it.text.trim() == event.snapshot.text.trim() }
                val locator = target?.let { LocatorBuilder.build(event.pageBefore, it).first().first }
                    ?: com.xiaoxiong.browser.dsl.LinkLocator(
                        text = event.snapshot.text.trim(),
                        duplicateIndex = event.snapshot.duplicateIndex,
                        rowContains = listOf(event.snapshot.rowText.trim()).filter { it.isNotBlank() },
                        prevText = event.snapshot.prevText?.trim(),
                        nextText = event.snapshot.nextText?.trim(),
                        pageIndex = event.snapshot.pageAnchorIndex.takeIf { it >= 0 })
                val intent = when {
                    event.snapshot.href?.startsWith("javascript:") == true -> ClickIntent.Javascript
                    event.snapshot.href.isNullOrBlank() -> ClickIntent.Javascript
                    else -> ClickIntent.Navigate
                }
                steps += Step.Action(uuid(), "点击「${event.snapshot.text.trim()}」",
                    ActionKind.Click(locator, intent), WaitConfig.None)
            }
            is RawEvent.Input -> {
                val loc = com.xiaoxiong.browser.dsl.FormLocator(
                    formIndex = event.snapshot.formIndex.takeIf { it >= 0 },
                    method = event.snapshot.formMethod.uppercase(),
                    fieldName = event.snapshot.fieldName)
                steps += Step.Action(uuid(), "填写 ${event.snapshot.fieldName ?: event.snapshot.fieldKey}",
                    ActionKind.Input(loc, ValueSource.Constant("__TO_FILL__")))
            }
            is RawEvent.Submit -> {
                val loc = com.xiaoxiong.browser.dsl.FormLocator(
                    formIndex = event.snapshot.formIndex.takeIf { it >= 0 },
                    method = event.snapshot.formMethod.uppercase(),
                    formName = event.snapshot.formName)
                val ovr = event.snapshot.fields.mapValues { (_, vs) -> vs.map { ValueSource.Constant(it) } }
                steps += Step.Action(uuid(), "提交表单", ActionKind.Submit(loc, ovr))
            }
            is RawEvent.Navigate -> lastPage = event.pageAfter
            is RawEvent.Fetch, is RawEvent.Xhr -> {}
        }
        return ScriptAst(UUID.randomUUID().toString(), name, "", initial.url,
            SessionTemplate(runtimeUrlParams = extractParams(initial.url),
                refreshAfterEveryStep = setOf("sid", "token", "formhash")),
            steps = steps)
    }

    private fun extractParams(url: String): Map<String, String> {
        val q = url.substringAfter('?', "")
        if (q.isBlank()) return emptyMap()
        return q.split('&').mapNotNull { p -> val e = p.indexOf('='); if (e < 0) null else p.substring(0, e) to p.substring(e + 1) }.toMap()
    }
    private fun uuid() = UUID.randomUUID().toString()
}
