package com.xiaoxiong.browser.recording

import com.xiaoxiong.browser.dsl.ActionKind
import com.xiaoxiong.browser.dsl.LinkLocator
import com.xiaoxiong.browser.dsl.ScriptAst
import com.xiaoxiong.browser.dsl.Step
import com.xiaoxiong.browser.dsl.FormLocator as DslFormLocator
import com.xiaoxiong.browser.dsl.Input as InputAction
import com.xiaoxiong.browser.dsl.Select as SelectAction
import com.xiaoxiong.browser.dsl.Submit as SubmitAction
import com.xiaoxiong.browser.dsl.ValueSource
import com.xiaoxiong.browser.model.FormControl
import com.xiaoxiong.browser.model.ParsedPage
import com.xiaoxiong.browser.selector.IntentAnnotator
import com.xiaoxiong.browser.selector.LocatorBuilder
import java.util.UUID

/** 从 WebView/网络里采集到的原始事件。与页面 DOM 强绑定，需要归一化为脚本 Step。 */
sealed class RawEvent {
    data class Click(val snapshot: ClickSnapshot, val pageBefore: ParsedPage) : RawEvent()
    data class Input(val snapshot: InputSnapshot, val pageBefore: ParsedPage) : RawEvent()
    data class Submit(val snapshot: FormSubmitSnapshot, val pageBefore: ParsedPage, val pageAfter: ParsedPage?) : RawEvent()
    data class Navigate(val fromUrl: String, val toUrl: String, val pageAfter: ParsedPage) : RawEvent()
    data class Fetch(val method: String, val url: String, val body: Any?) : RawEvent()
    data class Xhr(val method: String, val url: String, val body: Any?) : RawEvent()
}

data class ClickSnapshot(
    val text: String,
    val href: String?,
    val rowText: String,
    val duplicateIndex: Int,
    val prevText: String?,
    val nextText: String?,
    val pageAnchorIndex: Int,
)

data class InputSnapshot(
    val fieldName: String?,
    val fieldKey: String,
    val fieldType: String,
    val placeholder: String,
    val formAction: String,
    val formMethod: String,
    val formIndex: Int,
    val label: String,
)

data class FormSubmitSnapshot(
    val formName: String?,
    val formAction: String,
    val formMethod: String,
    val formIndex: Int,
    val submitKey: String?,
    val submitLabel: String,
    val fields: Map<String, List<String>>,
)

/**
 * 把原始事件序列归一化为 Step 列表。
 * 规则：
 * - 单次 Click 对应一个 ActionKind.Click。
 * - Submit 前的 Input 事件折叠成草稿；Submit 发生时一起写入 payloadOverrides。
 * - 页面跳转后，自动附加一个隐式 Wait(Navigate)。
 */
object EventNormalizer {

    fun buildScript(events: List<RawEvent>, initial: ParsedPage): ScriptAst {
        val steps = mutableListOf<Step>()
        var lastPage = initial
        val pendingInputs = mutableListOf<InputSnapshot>()

        for (event in events) {
            when (event) {
                is RawEvent.Click -> {
                    val linkRef = event.pageBefore.links.firstOrNull {
                        it.text.trim() == event.snapshot.text.trim() &&
                            it.duplicateIndex == event.snapshot.duplicateIndex &&
                            it.index == event.snapshot.pageAnchorIndex
                    } ?: event.pageBefore.links.firstOrNull { it.text.trim() == event.snapshot.text.trim() }

                    val locator = if (linkRef != null) {
                        LocatorBuilder.buildLinkCandidates(event.pageBefore, linkRef).first().first
                    } else {
                        LinkLocator(
                            text = event.snapshot.text.trim(),
                            duplicateIndex = event.snapshot.duplicateIndex,
                            rowContains = listOf(event.snapshot.rowText.trim()).filter { it.isNotBlank() },
                            prevText = event.snapshot.prevText?.trim(),
                            nextText = event.snapshot.nextText?.trim(),
                            pageIndex = event.snapshot.pageAnchorIndex.takeIf { it >= 0 },
                        )
                    }

                    val intent = linkRef?.let { IntentAnnotator.annotate(locator, it.href, event.pageBefore) }
                        ?: event.snapshot.href?.let { IntentAnnotator.annotate(locator, it, event.pageBefore) }
                        ?: com.xiaoxiong.browser.dsl.ClickIntent.Automatic

                    val action = Step.Action(
                        id = uuid(),
                        label = "点击「${event.snapshot.text.trim()}」",
                        action = ActionKind.Click(
                            target = locator,
                            intent = intent,
                            forceMode = IntentAnnotator.suggestReplayMode(intent),
                        ),
                        wait = com.xiaoxiong.browser.dsl.WaitConfig(kind = com.xiaoxiong.browser.dsl.WaitConfig.Kind.Navigate),
                    )
                    steps += action
                    event.pageAfter()?.let { lastPage = it }
                }
                is RawEvent.Input -> {
                    pendingInputs += event.snapshot
                    // 输入本身生成一个 Input Action；若随后紧跟 Submit，则会折叠到 Submit 中。
                    val target = findFormLocator(event.pageBefore, event.snapshot)
                    steps += Step.Action(
                        id = uuid(),
                        label = "填写 ${event.snapshot.fieldName ?: event.snapshot.fieldKey}",
                        action = InputAction(
                            target = target,
                            valueSource = ValueSource.Constant("__TO_FILL__"),
                        ),
                        wait = com.xiaoxiong.browser.dsl.WaitConfig.None,
                    )
                }
                is RawEvent.Submit -> {
                    val locator = DslFormLocator(
                        formName = event.snapshot.formName,
                        actionContains = event.snapshot.formAction.substringBefore('?'),
                        method = event.snapshot.formMethod.uppercase(),
                        formIndex = event.snapshot.formIndex.takeIf { it >= 0 },
                    )
                    val overrides = linkedMapOf<String, List<ValueSource>>()
                    for ((k, v) in event.snapshot.fields) {
                        overrides[k] = v.map { ValueSource.Constant(it) }
                    }
                    steps += Step.Action(
                        id = uuid(),
                        label = "提交表单",
                        action = SubmitAction(
                            target = locator,
                            payloadOverrides = overrides,
                        ),
                        wait = com.xiaoxiong.browser.dsl.WaitConfig(kind = com.xiaoxiong.browser.dsl.WaitConfig.Kind.Navigate),
                    )
                    pendingInputs.clear()
                    event.pageAfter?.let { lastPage = it }
                }
                is RawEvent.Navigate -> {
                    // Navigate 事件本身不会生成 step，它隐含在 click/submit 的 wait 里。
                    event.pageAfter?.let { lastPage = it }
                }
                is RawEvent.Fetch, is RawEvent.Xhr -> {
                    // AJAX 事件暂不自动生成 step；后期录制器 UI 里用户可选择"补录为 HttpRequest"。
                }
            }
        }

        return ScriptAst(
            id = uuid(),
            name = "未命名录制脚本",
            entryUrl = initial.url,
            sessionTemplate = com.xiaoxiong.browser.dsl.SessionTemplate(
                runtimeUrlParams = extractSessionParams(initial.url),
                refreshAfterEveryStep = setOf("sid", "token", "formhash"),
            ),
            variables = pendingInputs.map {
                com.xiaoxiong.browser.dsl.VariableDef(
                    name = "input_${it.fieldKey}",
                    description = "来自录制器的输入占位",
                )
            },
            steps = steps,
        )
    }

    private fun RawEvent.pageAfter(): ParsedPage? = when (this) {
        is RawEvent.Click -> null // 浏览器会导航，但录制器要主动再抓一次
        is RawEvent.Submit -> pageAfter
        is RawEvent.Navigate -> pageAfter
        is RawEvent.Fetch, is RawEvent.Xhr -> null
    }

    private fun findFormLocator(
        page: ParsedPage,
        input: InputSnapshot,
    ): DslFormLocator {
        val form = page.forms.firstOrNull {
            if (input.formIndex >= 0) it.formIndex == input.formIndex
            else true
        }
        return DslFormLocator(
            formName = form?.formName,
            actionContains = form?.action?.substringBefore('?') ?: input.formAction.substringBefore('?'),
            method = (form?.method ?: input.formMethod).uppercase(),
            fieldName = input.fieldName,
            fieldLabel = input.label.takeIf { it.isNotBlank() },
            formIndex = input.formIndex.takeIf { it >= 0 },
        )
    }

    private fun extractSessionParams(url: String): Map<String, String> {
        val q = url.substringAfter('?', "")
        if (q.isBlank()) return emptyMap()
        return q.split('&').mapNotNull { part ->
            val eq = part.indexOf('=')
            if (eq < 0) null else part.substring(0, eq) to part.substring(eq + 1)
        }.toMap()
    }

    private fun uuid(): String = UUID.randomUUID().toString()
}

/** 提交时保留的控件，不能漏。 */
fun submitControlNames(snapshot: FormSubmitSnapshot): Set<String> {
    val out = mutableSetOf<String>()
    if (snapshot.submitKey != null) out += snapshot.submitKey
    out += snapshot.fields.keys
    return out
}
