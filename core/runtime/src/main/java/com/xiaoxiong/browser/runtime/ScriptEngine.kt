package com.xiaoxiong.browser.runtime

import com.xiaoxiong.browser.dsl.*
import com.xiaoxiong.browser.selector.findForm
import com.xiaoxiong.browser.selector.matchCandidates
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking

/**
 * 每个窗口一个独立的执行器，**串行**处理 Step，防止同一窗口并发请求导致页面错位。
 * WebView 前端模式也会调用它——只是 OkHttpSession 换成宿主会话桥接。
 */
class ScriptEngine(
    private val script: ScriptAst,
    private val http: OkHttpSession,
) {
    data class RuntimeState(
        var page: com.xiaoxiong.browser.selector.ParsedPage,
        val variables: MutableMap<String, String>,
    )

    interface Listener {
        fun onStepStart(id: String, label: String, url: String) {}
        fun onStepEnd(id: String, label: String, result: String) {}
        fun onLog(line: String) {}
    }

    private val formDrafts = linkedMapOf<String, LinkedHashMap<String, List<String>>>()

    fun run(
        listener: Listener = object : Listener {},
        startUrl: String? = script.entryUrl,
        initialVars: Map<String, String> = emptyMap(),
        initialPage: com.xiaoxiong.browser.selector.ParsedPage? = null,
    ) = runBlocking {
        http.runtimeParams.putAll(script.sessionTemplate.runtimeUrlParams)
        val bootstrap = initialPage ?: startUrl?.let { fetch(it) }
        checkNotNull(bootstrap) { "没有初始页面且未提供 entryUrl" }
        val state = RuntimeState(bootstrap, initialVars.toMutableMap().apply {
            script.variables.forEach { putIfAbsent(it.name, it.defaultValue) }
        })
        listener.onLog("开始执行：${script.name}")
        runBlock(script.steps, state, listener, 0)
        listener.onLog("脚本执行结束")
    }

    private suspend fun runBlock(steps: List<Step>, state: RuntimeState, l: Listener, depth: Int) {
        var i = 0
        while (i < steps.size) {
            val step = steps[i]
            if (!step.enabled) { i++; continue }
            l.onStepStart(step.id, step.label, state.page.url)
            try {
                when (step) {
                    is Step.Action -> runAction(step, state, l)
                    is Step.Branch -> {
                        val ok = ConditionEvaluator.evaluate(step.condition, state.page, state.variables)
                        l.onLog("条件[${step.label}] -> $ok")
                        if (ok) runBlock(step.thenSteps, state, l, depth + 1)
                        else runBlock(step.elseSteps, state, l, depth + 1)
                    }
                    is Step.Loop -> runLoop(step, state, l, depth + 1)
                }
                l.onStepEnd(step.id, step.label, "OK")
            } catch (t: Throwable) {
                l.onLog("失败[${step.label}]：${t.message}")
                when (step.onFailure) { FailurePolicy.Stop -> throw t; else -> {} }
            }
            i++
        }
    }

    private suspend fun runLoop(loop: Step.Loop, state: RuntimeState, l: Listener, depth: Int) {
        var it = 0
        when (val k = loop.kind) {
            is LoopKind.Fixed -> while (it++ in 1..minOf(k.times, loop.maxIterations)) runBlock(loop.body, state, l, depth + 1)
            is LoopKind.While -> while (ConditionEvaluator.evaluate(k.condition, state.page, state.variables) && it++ < loop.maxIterations) runBlock(loop.body, state, l, depth + 1)
            is LoopKind.Until -> while (!ConditionEvaluator.evaluate(k.condition, state.page, state.variables) && it++ < loop.maxIterations) runBlock(loop.body, state, l, depth + 1)
        }
    }

    private suspend fun runAction(a: Step.Action, state: RuntimeState, l: Listener) {
        when (val k = a.action) {
            is ActionKind.Click -> executeClick(k, state, l)
            is ActionKind.Input -> executeInput(k, state, l)
            is ActionKind.Select -> executeSelect(k, state, l)
            is ActionKind.Submit -> executeSubmit(k, state, l)
            is ActionKind.Extract -> state.variables[k.variable] = VariableExtractor.extract(k.source, state.page, state.variables).also { l.onLog("变量 ${k.variable}=$it") }
            is ActionKind.HttpRequest -> {
                val body = linkedMapOf<String, List<String>>()
                k.formBody.forEach { (kk, vv) -> body[kk] = vv.map { ValueResolver.resolve(it, state.variables) } }
                val resp = http.request(
                    method = k.method,
                    url = ValueResolver.resolveUrl(k.urlTemplate, state.variables, http.runtimeParams),
                    form = body,
                    headers = k.headers.entries.associate { (kk, vv) -> kk to ValueResolver.resolve(vv, state.variables) },
                    jsonBody = k.jsonBody?.let { ValueResolver.resolve(it, state.variables) },
                )
                refreshAndParse(resp, state)
            }
            is ActionKind.Delay -> delay(k.ms)
            is ActionKind.Goto -> l.onLog("goto 暂未实现：${k.label}（请用 Loop 替代）")
            is ActionKind.Stop -> throw ScriptStopException(k.reason)
            is ActionKind.EvalJs -> l.onLog("EvalJs 在后台引擎已跳过")
        }
        waitFor(a.wait, state, l)
    }

    private suspend fun executeClick(k: ActionKind.Click, state: RuntimeState, l: Listener) {
        val cands = k.target.matchCandidates(state.page)
        require(cands.isNotEmpty()) { "点击目标无匹配：${k.target.text}（当前页 ${state.page.url}）" }
        require(cands.size == 1 || cands.minOf { it.score } <= 1) {
            "点击目标有多候选项：${k.target.text} 匹配 ${cands.size} 个，请补全定位器"
        }
        val link = cands.first().link
        l.onLog("匹配链接 [${link.duplicateIndex}]：${link.text} -> ${link.href}")
        val resp = http.get(link.href)
        refreshAndParse(resp, state)
    }

    private suspend fun executeInput(k: ActionKind.Input, state: RuntimeState, l: Listener) {
        val form = requireNotNull(k.target.findForm(state.page)) { "找不到表单：${k.target}" }
        val key = "${state.page.url}#${form.formIndex}"
        val draft = formDrafts.getOrPut(key) { linkedMapOf() }
        val value = ValueResolver.resolve(k.valueSource, state.variables)
        val name = k.target.fieldName ?: form.controls.firstOrNull { it.name != null }?.name ?: return
        draft[name] = listOf(value)
        l.onLog("写入 $name=$value")
    }

    private suspend fun executeSelect(k: ActionKind.Select, state: RuntimeState, l: Listener) {
        val form = requireNotNull(k.target.findForm(state.page)) { "找不到表单" }
        val name = k.target.fieldName ?: return
        val key = "${state.page.url}#${form.formIndex}"
        formDrafts.getOrPut(key) { linkedMapOf() }[name] = k.values.map { ValueResolver.resolve(it, state.variables) }
    }

    private suspend fun executeSubmit(k: ActionKind.Submit, state: RuntimeState, l: Listener) {
        val form = requireNotNull(k.target.findForm(state.page)) { "找不到表单" }
        val key = "${state.page.url}#${form.formIndex}"
        val draft = formDrafts.remove(key) ?: linkedMapOf()
        val final = linkedMapOf<String, List<String>>()
        form.controls.forEach { c ->
            val n = c.name ?: return@forEach
            final[n] = k.payloadOverrides[n]?.map { ValueResolver.resolve(it, state.variables) }
                ?: draft[n] ?: c.values
        }
        k.payloadOverrides.forEach { (kk, vv) -> final[kk] = vv.map { ValueResolver.resolve(it, state.variables) } }
        val resp = http.postForm(form.action, final)
        refreshAndParse(resp, state)
    }

    private suspend fun waitFor(wait: WaitConfig, state: RuntimeState, l: Listener) {
        when (wait.kind) {
            WaitConfig.Kind.Navigate -> Unit
            WaitConfig.Kind.Delay -> delay(wait.timeoutMs)
            WaitConfig.Kind.TextAppear -> {
                val start = System.currentTimeMillis()
                while (!state.page.text.contains(wait.target)) {
                    if (System.currentTimeMillis() - start > wait.timeoutMs) throw IllegalStateException("等待文本出现超时：${wait.target}")
                    delay(250)
                }
            }
            WaitConfig.Kind.TextGone -> {
                val start = System.currentTimeMillis()
                while (state.page.text.contains(wait.target)) {
                    if (System.currentTimeMillis() - start > wait.timeoutMs) throw IllegalStateException("等待文本消失超时：${wait.target}")
                    delay(250)
                }
            }
            WaitConfig.Kind.ElementExist, WaitConfig.Kind.XhrIdle -> delay(100)
        }
    }

    private suspend fun fetch(url: String): com.xiaoxiong.browser.selector.ParsedPage {
        val resp = http.get(url)
        refreshAndParse(resp, RuntimeState(com.xiaoxiong.browser.selector.ParsedPage("", "", "", "", emptyList(), emptyList()), mutableMapOf()))
        return PageParser.parse(resp.bodyText, resp.finalUrl)
    }

    private fun refreshAndParse(resp: ResponseResult, state: RuntimeState) {
        script.sessionTemplate.refreshAfterEveryStep.forEach { http.refreshFromUrlParams(it) }
        state.page = PageParser.parse(resp.bodyText, resp.finalUrl)
    }
}

object ConditionEvaluator {
    fun evaluate(cond: Condition, page: com.xiaoxiong.browser.selector.ParsedPage, vars: Map<String, String>): Boolean = when (cond) {
        is Condition.TextPresent -> page.text.contains(cond.text)
        is Condition.TextGone -> !page.text.contains(cond.text)
        is Condition.ElementExists -> true
        is Condition.UrlMatches -> Regex(cond.regex).containsMatchIn(page.url)
        is Condition.Compare -> compare(vars[cond.variable] ?: "", ValueResolver.resolve(cond.value, vars), cond.op)
        is Condition.All -> cond.list.all { evaluate(it, page, vars) }
        is Condition.Any -> cond.list.any { evaluate(it, page, vars) }
        is Condition.Not -> !evaluate(cond.inner, page, vars)
    }

    private fun compare(a: String, b: String, op: ComparisonOp): Boolean {
        val an = a.toLongOrNull(); val bn = b.toLongOrNull()
        return when (op) {
            ComparisonOp.Eq -> a == b; ComparisonOp.Ne -> a != b
            ComparisonOp.Contains -> a.contains(b); ComparisonOp.NotContains -> !a.contains(b)
            ComparisonOp.Lt -> if (an != null && bn != null) an < bn else a < b
            ComparisonOp.Le -> if (an != null && bn != null) an <= bn else a <= b
            ComparisonOp.Gt -> if (an != null && bn != null) an > bn else a > b
            ComparisonOp.Ge -> if (an != null && bn != null) an >= bn else a >= b
        }
    }
}

object ValueResolver {
    fun resolve(v: ValueSource, vars: Map<String, String>): String = when (v) {
        is ValueSource.Constant -> v.value
        is ValueSource.Variable -> vars[v.name] ?: ""
        is ValueSource.Runtime -> vars[v.key] ?: ""
        is ValueSource.UserPrompt -> ""
    }

    fun resolveUrl(template: String, vars: Map<String, String>, runtime: Map<String, String>): String {
        val sb = StringBuilder(); var i = 0
        while (i < template.length) {
            if (template[i] == '$' && i + 1 < template.length && template[i + 1] == '{') {
                val end = template.indexOf('}', i + 2)
                if (end < 0) { sb.append(template[i]); i++ }
                else { sb.append(vars[template.substring(i + 2, end)] ?: runtime[template.substring(i + 2, end)] ?: ""); i = end + 1 }
            } else { sb.append(template[i]); i++ }
        }
        return sb.toString()
    }
}

object VariableExtractor {
    fun extract(source: ExtractSource, page: com.xiaoxiong.browser.selector.ParsedPage, vars: Map<String, String>): String = when (source) {
        is ExtractSource.TextRegex -> Regex(source.regex).find(page.text)?.let {
            if (source.group == 0) it.value else it.groupValues.getOrNull(source.group).orEmpty()
        } ?: ""
        is ExtractSource.Element -> page.text
        is ExtractSource.UrlParam -> QueryString.decode(page.url.substringAfter('?', ""))[source.name]?.firstOrNull().orEmpty()
        is ExtractSource.Header -> ""
    }
}

class ScriptStopException(reason: String) : Exception("脚本停止：$reason")
private fun minOf(a: Int, b: Int) = if (a < b) a else b
