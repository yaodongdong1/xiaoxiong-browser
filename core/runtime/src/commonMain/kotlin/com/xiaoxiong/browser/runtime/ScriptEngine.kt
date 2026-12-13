package com.xiaoxiong.browser.runtime

import com.xiaoxiong.browser.dsl.ActionKind
import com.xiaoxiong.browser.dsl.Condition
import com.xiaoxiong.browser.dsl.Loop
import com.xiaoxiong.browser.dsl.ScriptAst
import com.xiaoxiong.browser.dsl.Step
import com.xiaoxiong.browser.dsl.ValueSource
import com.xiaoxiong.browser.dsl.WaitConfig
import com.xiaoxiong.browser.http.HttpClient
import com.xiaoxiong.browser.http.QueryString
import com.xiaoxiong.browser.model.HttpRequest
import com.xiaoxiong.browser.model.ParsedPage
import com.xiaoxiong.browser.parse.PageParser
import kotlinx.coroutines.delay

/**
 * 每个窗口一个独立的执行器。执行器**串行**处理 Step，多窗口之间可以并行，但同一个窗口内不能并发。
 *
 * 工作流：
 * 1. 打开 entryUrl（或从 session 恢复）。
 * 2. 对每个 Step：解析 → 执行 → 等待 → 更新当前页 → 判断条件/循环。
 * 3. 每条 action 都支持 WaitConfig 和 FailurePolicy。
 *
 * WebView 前端执行器会注入一个 HttpClient 实现（直接操作宿主会话），其他逻辑（条件判断、变量、循环）完全复用。
 */
class ScriptEngine(
    private val script: ScriptAst,
    private val http: HttpClient,
    private val parser: PageParser,
    /** 窗口级会话参数（如 sid）。Engine 每步后会刷新其中指定 key。 */
    private val runtimeParams: MutableMap<String, String> = linkedMapOf(),
) {
    data class RuntimeState(
        val page: ParsedPage,
        val variables: MutableMap<String, String> = mutableMapOf(),
        val startedAt: Long = System.currentTimeMillis(),
        val loopDepth: Int = 0,
        val loopIterations: Map<String, Int> = emptyMap(),
    )

    interface Listener {
        fun onStepStart(stepId: String, label: String, currentUrl: String)
        fun onStepEnd(stepId: String, label: String, result: String)
        fun onLog(line: String)
    }

    private val labelToStepId = mutableMapOf<String, String>()

    suspend fun run(
        startUrl: String? = script.entryUrl,
        listener: Listener? = null,
        initialVars: Map<String, String> = emptyMap(),
        initialPage: ParsedPage? = null,
    ) {
        initIndex()
        val bootstrap = initialPage ?: startUrl?.let { fetchParsedPage(it) }
        checkNotNull(bootstrap) { "没有初始页面且未提供 entryUrl，无法启动" }
        val state = RuntimeState(
            page = bootstrap,
            variables = initialVars.toMutableMap().apply {
                script.variables.forEach { putIfAbsent(it.name, it.defaultValue) }
            },
        )
        listener?.onLog("开始执行脚本：${script.name}（共 ${script.steps.size} 个顶层步骤）")
        runBlock(script.steps, state, listener, depth = 0)
        listener?.onLog("脚本执行结束。")
    }

    private suspend fun runBlock(
        steps: List<Step>,
        state: RuntimeState,
        listener: Listener?,
        depth: Int,
    ) {
        var i = 0
        while (i < steps.size) {
            if (script.maxDurationMs > 0 && System.currentTimeMillis() - state.startedAt > script.maxDurationMs) {
                listener?.onLog("超过 maxDurationMs，中止脚本")
                return
            }
            val step = steps[i]
            if (!step.enabled) {
                listener?.onLog("跳过禁用步骤：${step.label}")
                i++
                continue
            }
            listener?.onStepStart(step.id, step.label, state.page.url)
            try {
                when (step) {
                    is Step.Action -> runAction(step, state, listener)
                    is Step.Branch -> {
                        val ok = ConditionEvaluator.evaluate(step.condition, state.page, state.variables)
                        listener?.onLog("条件[${step.label}] -> $ok")
                        if (ok) runBlock(step.thenSteps, state, listener, depth + 1)
                        else runBlock(step.elseSteps, state, listener, depth + 1)
                    }
                    is Step.Loop -> runLoop(step, state, listener, depth + 1)
                }
                listener?.onStepEnd(step.id, step.label, "OK")
            } catch (t: Throwable) {
                listener?.onLog("步骤[${step.label}] 失败：${t.message}")
                when (step.onFailure) {
                    com.xiaoxiong.browser.dsl.FailurePolicy.Stop -> throw t
                    com.xiaoxiong.browser.dsl.FailurePolicy.Skip -> listener?.onLog("按 FailurePolicy.Skip 继续")
                    com.xiaoxiong.browser.dsl.FailurePolicy.Retry -> { throw t }
                    com.xiaoxiong.browser.dsl.FailurePolicy.JumpToLabel -> throw t
                }
            }
            i++
        }
    }

    private suspend fun runLoop(loop: Step.Loop, state: RuntimeState, listener: Listener?, depth: Int) {
        var iteration = 0
        when (val k = loop.kind) {
            is com.xiaoxiong.browser.dsl.LoopKind.Fixed -> {
                while (iteration++ in 1..minOf(k.times, loop.maxIterations)) {
                    listener?.onLog("循环第 $iteration / ${k.times} 次")
                    runBlock(loop.body, state, listener, depth + 1)
                }
            }
            is com.xiaoxiong.browser.dsl.LoopKind.While -> {
                while (ConditionEvaluator.evaluate(k.condition, state.page, state.variables) && iteration++ < loop.maxIterations) {
                    listener?.onLog("while 循环第 $iteration 次")
                    runBlock(loop.body, state, listener, depth + 1)
                }
            }
            is com.xiaoxiong.browser.dsl.LoopKind.Until -> {
                while (!ConditionEvaluator.evaluate(k.condition, state.page, state.variables) && iteration++ < loop.maxIterations) {
                    listener?.onLog("until 循环第 $iteration 次")
                    runBlock(loop.body, state, listener, depth + 1)
                }
            }
        }
    }

    private suspend fun runAction(action: Step.Action, state: RuntimeState, listener: Listener?) {
        when (val k = action.action) {
            is ActionKind.Click -> executeClick(k, state, listener)
            is ActionKind.Input -> executeInput(k, state, listener)
            is ActionKind.Select -> executeSelect(k, state, listener)
            is ActionKind.Submit -> executeSubmit(k, state, listener)
            is ActionKind.Extract -> executeExtract(k, state, listener)
            is ActionKind.HttpRequest -> executeHttp(k, state, listener)
            is ActionKind.Delay -> delay(k.ms)
            is ActionKind.Goto -> {
                // 首版不实现真正 goto；脚本编辑器里尽量用 Loop 替代。
                listener?.onLog("goto 暂未实现：${k.label}")
            }
            is ActionKind.Stop -> throw ScriptStopException(k.reason)
            is ActionKind.EvalJs -> listener?.onLog("EvalJs 在后台模式已跳过")
        }
        waitFor(action.wait, state, listener)
    }

    private fun applyRuntimeParams(url: String): String {
        if (runtimeParams.isEmpty()) return url
        val idx = url.indexOf('?')
        val (base, query) = if (idx >= 0) url.substring(0, idx) to url.substring(idx + 1) else url to ""
        val params = QueryString.decode(query).toMutableMap()
        runtimeParams.forEach { (k, v) ->
            if (v.isNotBlank()) params[k] = listOf(v)
        }
        return base + "?" + QueryString.encode(params)
    }

    private suspend fun executeClick(k: ActionKind.Click, state: RuntimeState, listener: Listener?) {
        val candidates = k.target.matchCandidates(state.page)
        require(candidates.isNotEmpty()) { "点击目标无匹配：${k.target.text}（当前页 ${state.page.url}）" }
        require(candidates.size == 1 || candidates.minOf { it.score } <= 1) {
            "点击目标有多候选项，请补全定位器：${k.target.text} 匹配 ${candidates.size} 个"
        }
        val link = candidates.first().link
        listener?.onLog("匹配链接 [${link.duplicateIndex}]：${link.text} -> ${link.href}")
        val resp = http.get(applyRuntimeParams(link.href))
        refreshSessionFromResponse(resp)
        state.page = parser.parse(resp.bodyText, resp.finalUrl)
        listener?.onLog("请求 -> ${resp.finalUrl} (${resp.statusCode})")
    }

    private val formDrafts = linkedMapOf<String, LinkedHashMap<String, List<String>>>()

    private suspend fun executeInput(k: ActionKind.Input, state: RuntimeState, listener: Listener?) {
        val form = requireNotNull(k.target.findForm(state.page)) { "找不到表单：${k.target}" }
        val key = "${state.page.url}#${form.formIndex}"
        val draft = formDrafts.getOrPut(key) { linkedMapOf() }
        val value = ValueResolver.resolve(k.valueSource, state.variables)
        listener?.onLog("写入草稿 [${k.target.fieldName ?: k.target.formName ?: k.target.formIndex}] = $value")
        val name = k.target.fieldName ?: form.controls.firstOrNull { it.name != null }?.name ?: return
        draft[name] = listOf(value)
    }

    private suspend fun executeSelect(k: ActionKind.Select, state: RuntimeState, listener: Listener?) {
        val form = requireNotNull(k.target.findForm(state.page)) { "找不到表单：${k.target}" }
        val name = k.target.fieldName ?: return
        val values = k.values.map { ValueResolver.resolve(it, state.variables) }
        val key = "${state.page.url}#${form.formIndex}"
        val draft = formDrafts.getOrPut(key) { linkedMapOf() }
        draft[name] = values
        listener?.onLog("选择 $name = $values")
    }

    private suspend fun executeSubmit(k: ActionKind.Submit, state: RuntimeState, listener: Listener?) {
        val form = requireNotNull(k.target.findForm(state.page)) { "找不到表单：${k.target}" }
        val draftKey = "${state.page.url}#${form.formIndex}"
        val draft = formDrafts.remove(draftKey) ?: linkedMapOf()

        val final = linkedMapOf<String, List<String>>()
        form.controls.forEach { c ->
            val name = c.name ?: return@forEach
            val override = k.payloadOverrides[name]?.map { ValueResolver.resolve(it, state.variables) }
            val draftValue = draft[name]
            final[name] = override ?: draftValue ?: c.values
        }
        k.payloadOverrides.forEach { (k2, v2) ->
            final[k2] = v2.map { ValueResolver.resolve(it, state.variables) }
        }
        val resp = http.postForm(applyRuntimeParams(form.action), final)
        refreshSessionFromResponse(resp)
        state.page = parser.parse(resp.bodyText, resp.finalUrl)
        listener?.onLog("表单提交 -> ${resp.finalUrl} (${resp.statusCode})")
    }

    private suspend fun executeExtract(k: ActionKind.Extract, state: RuntimeState, listener: Listener?) {
        val value = VariableExtractor.extract(k.source, state.page, state.variables)
        state.variables[k.variable] = value
        listener?.onLog("变量 ${k.variable} = $value")
    }

    private suspend fun executeHttp(k: ActionKind.HttpRequest, state: RuntimeState, listener: Listener?) {
        val url = ValueResolver.resolveUrl(k.urlTemplate, state.variables, runtimeParams)
        val headers = k.headers.entries.associate { (kk, vv) -> kk to ValueResolver.resolve(vv, state.variables) }
        val body = linkedMapOf<String, List<String>>()
        k.formBody.forEach { (kk, vv) -> body[kk] = vv.map { ValueResolver.resolve(it, state.variables) } }
        val req = HttpRequest(
            method = k.method.uppercase(),
            url = applyRuntimeParams(url),
            headers = headers,
            formBody = body,
            jsonBody = k.jsonBody?.let { ValueResolver.resolve(it, state.variables) },
        )
        val resp = http.request(req)
        refreshSessionFromResponse(resp)
        state.page = parser.parse(resp.bodyText, resp.finalUrl)
        listener?.onLog("HTTP ${k.method} $url -> ${resp.statusCode}")
    }

    private suspend fun waitFor(wait: WaitConfig, state: RuntimeState, listener: Listener?) {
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

    private suspend fun fetchParsedPage(url: String): ParsedPage {
        val resp = http.get(applyRuntimeParams(url))
        refreshSessionFromResponse(resp)
        return parser.parse(resp.bodyText, resp.finalUrl)
    }

    private fun refreshSessionFromResponse(resp: com.xiaoxiong.browser.model.HttpResponse) {
        // 简单策略：每次请求后从当前响应 URL 的查询参数里把 sid/token 等同步回来。
        val q = resp.finalUrl.substringAfter('?', "")
        val params = QueryString.decode(q)
        script.sessionTemplate.refreshAfterEveryStep.forEach { name ->
            params[name]?.firstOrNull()?.let { runtimeParams[name] = it }
        }
    }

    private fun initIndex() {
        runtimeParams.putAll(script.sessionTemplate.runtimeUrlParams)
        script.labels.forEach { (label, id) -> labelToStepId[label] = id }
    }
}

object ConditionEvaluator {
    fun evaluate(cond: Condition, page: ParsedPage, vars: Map<String, String>): Boolean = when (cond) {
        is Condition.TextPresent -> page.text.contains(cond.text)
        is Condition.TextGone -> !page.text.contains(cond.text)
        is Condition.ElementExists -> true
        is Condition.UrlMatches -> Regex(cond.regex).containsMatchIn(page.url)
        is Condition.Compare -> {
            val actual = vars[cond.variable] ?: ""
            val expected = ValueResolver.resolve(cond.value, vars)
            compare(actual, expected, cond.op)
        }
        is Condition.All -> cond.list.all { evaluate(it, page, vars) }
        is Condition.Any -> cond.list.any { evaluate(it, page, vars) }
        is Condition.Not -> !evaluate(cond.inner, page, vars)
    }

    private fun compare(a: String, b: String, op: com.xiaoxiong.browser.dsl.ComparisonOp): Boolean {
        val an = a.toLongOrNull()
        val bn = b.toLongOrNull()
        return when (op) {
            com.xiaoxiong.browser.dsl.ComparisonOp.Eq -> a == b
            com.xiaoxiong.browser.dsl.ComparisonOp.Ne -> a != b
            com.xiaoxiong.browser.dsl.ComparisonOp.Contains -> a.contains(b)
            com.xiaoxiong.browser.dsl.ComparisonOp.NotContains -> !a.contains(b)
            com.xiaoxiong.browser.dsl.ComparisonOp.Lt -> if (an != null && bn != null) an < bn else a < b
            com.xiaoxiong.browser.dsl.ComparisonOp.Le -> if (an != null && bn != null) an <= bn else a <= b
            com.xiaoxiong.browser.dsl.ComparisonOp.Gt -> if (an != null && bn != null) an > bn else a > b
            com.xiaoxiong.browser.dsl.ComparisonOp.Ge -> if (an != null && bn != null) an >= bn else a >= b
        }
    }
}

object ValueResolver {
    fun resolve(v: ValueSource, vars: Map<String, String>): String = when (v) {
        is ValueSource.Constant -> v.value
        is ValueSource.Variable -> vars[v.name] ?: ""
        is ValueSource.Runtime -> vars[v.key] ?: ""
        is ValueSource.UserPrompt -> throw IllegalStateException("UserPrompt 需要在 UI 中交互，后台模式暂不支持")
    }

    fun resolveUrl(template: String, vars: Map<String, String>, runtime: Map<String, String>): String {
        val sb = StringBuilder()
        var i = 0
        while (i < template.length) {
            if (template[i] == '$' && i + 1 < template.length && template[i + 1] == '{') {
                val end = template.indexOf('}', i + 2)
                if (end < 0) { sb.append(template[i]); i++ }
                else {
                    val key = template.substring(i + 2, end)
                    sb.append(vars[key] ?: runtime[key] ?: "")
                    i = end + 1
                }
            } else {
                sb.append(template[i]); i++
            }
        }
        return sb.toString()
    }
}

object VariableExtractor {
    fun extract(
        source: com.xiaoxiong.browser.dsl.ExtractSource,
        page: ParsedPage,
        vars: Map<String, String>,
    ): String = when (source) {
        is com.xiaoxiong.browser.dsl.ExtractSource.TextRegex -> {
            val m = Regex(source.regex).find(page.text) ?: return ""
            if (source.group == 0) m.value else m.groupValues.getOrNull(source.group).orEmpty()
        }
        is com.xiaoxiong.browser.dsl.ExtractSource.Element -> page.text
        is com.xiaoxiong.browser.dsl.ExtractSource.UrlParam ->
            QueryString.decode(page.url.substringAfter('?', ""))[source.name]?.firstOrNull().orEmpty()
        is com.xiaoxiong.browser.dsl.ExtractSource.Header -> ""
    }
}

class ScriptStopException(reason: String) : Exception("脚本停止：$reason")

private fun minOf(a: Int, b: Int): Int = if (a < b) a else b
