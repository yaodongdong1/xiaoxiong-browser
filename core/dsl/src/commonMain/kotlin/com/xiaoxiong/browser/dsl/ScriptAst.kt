package com.xiaoxiong.browser.dsl

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** 脚本 AST 的顶层容器。所有步骤节点都必须有稳定 ID，方便跨版本回放与跳转。 */
@Serializable
data class ScriptAst(
    val id: String,
    val name: String,
    val description: String = "",
    /** 入口 URL，仅作为默认起点；运行时可覆盖。 */
    val entryUrl: String? = null,
    /** 会话模板里的占位符，例如 sid、token、动态表单名。 */
    val sessionTemplate: SessionTemplate = SessionTemplate(),
    /** 全局变量定义，运行时会和页面提取变量合并。 */
    val variables: List<VariableDef> = emptyList(),
    /** 有序步骤。 */
    val steps: List<Step> = emptyList(),
    /** 标签名 -> 步骤 ID 映射，脚本内 goto 使用。 */
    val labels: Map<String, String> = emptyMap(),
    /** 执行保护：最大总时长（毫秒），0 表示无上限。 */
    val maxDurationMs: Long = 0,
    /** 单步默认超时，毫秒。 */
    val stepTimeoutMs: Long = 30_000,
    val version: Int = 1,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    companion object {
        val json: Json = Json {
            prettyPrint = true
            isLenient = true
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        fun fromJson(text: String): ScriptAst = json.decodeFromString(text)
        fun ScriptAst.toJson(): String = json.encodeToString(this)
    }
}

@Serializable
data class SessionTemplate(
    /** 当前窗口的会话参数；默认从运行时 Cookie 或首屏 URL 自动补齐。 */
    val runtimeUrlParams: Map<String, String> = emptyMap(),
    /** 需要在每次请求后自动从响应里刷新的参数名（比如 sid）。 */
    val refreshAfterEveryStep: Set<String> = emptySet(),
)

@Serializable
data class VariableDef(
    val name: String,
    /** 常量值；若来自页面则由 extract 步骤写入。 */
    val defaultValue: String = "",
    val description: String = "",
    val sensitive: Boolean = false,
)

/** 统一的步骤容器；不同类型放在 children 里。 */
@Serializable
sealed class Step {
    abstract val id: String
    abstract val label: String
    abstract val enabled: Boolean
    abstract val onFailure: FailurePolicy

    /** 叶子动作：点击、输入、等待、httpRequest 等。 */
    @Serializable
    data class Action(
        override val id: String,
        override val label: String,
        val action: ActionKind,
        /** 执行后等待条件。 */
        val wait: WaitConfig = WaitConfig.None,
        /** 失败策略。 */
        override val onFailure: FailurePolicy = FailurePolicy.Stop,
        override val enabled: Boolean = true,
    ) : Step()

    /** 条件分支。 */
    @Serializable
    data class Branch(
        override val id: String,
        override val label: String,
        val condition: Condition,
        val thenSteps: List<Step> = emptyList(),
        val elseSteps: List<Step> = emptyList(),
        override val onFailure: FailurePolicy = FailurePolicy.Stop,
        override val enabled: Boolean = true,
    ) : Step()

    /** 循环：固定次数 / until / while。 */
    @Serializable
    data class Loop(
        override val id: String,
        override val label: String,
        val kind: LoopKind,
        val body: List<Step> = emptyList(),
        val maxIterations: Int = 100,
        override val onFailure: FailurePolicy = FailurePolicy.Stop,
        override val enabled: Boolean = true,
    ) : Step()
}

@Serializable
data class WaitConfig(
    val kind: Kind = Kind.Navigate,
    /** 等待的目标文本；或 until 的条件文本。 */
    val target: String = "",
    val timeoutMs: Long = 15_000,
) {
    enum class Kind { Navigate, TextAppear, TextGone, ElementExist, XhrIdle, Delay }
    companion object { val None = WaitConfig(kind = Kind.Navigate) }
}

@Serializable
enum class FailurePolicy { Stop, Retry, Skip, JumpToLabel }

@Serializable
enum class ActionKindType {
    Click, Input, Select, Submit, Extract, HttpRequest, Delay, Goto, Stop, EvalJs
}

@Serializable
sealed class ActionKind {
    abstract val type: ActionKindType

    /** 链接点击：优先按当前最新页面里的定位器找目标。 */
    @Serializable
    data class Click(
        val target: LinkLocator,
        /** 动作意图，回放前自动标注，允许用户改写。 */
        val intent: ClickIntent = ClickIntent.Automatic,
        /** 强制使用某种回放模式；Automatic 根据能力判断。 */
        val forceMode: ReplayMode = ReplayMode.Automatic,
    ) : ActionKind() { override val type = ActionKindType.Click }

    /** 表单输入：先写草稿，提交时再合并。 */
    @Serializable
    data class Input(
        val target: FormLocator,
        /** 字段 value 的来源：常量 / 变量 / 运行时输入。 */
        val valueSource: ValueSource,
    ) : ActionKind() { override val type = ActionKindType.Input }

    @Serializable
    data class Select(
        val target: FormLocator,
        val values: List<ValueSource>,
    ) : ActionKind() { override val type = ActionKindType.Select }

    /** 表单提交：从 target 找到 submit 按钮，然后 POST。 */
    @Serializable
    data class Submit(
        val target: FormLocator,
        /** 与当前草稿中输入值合并，生成最终 payload。 */
        val payloadOverrides: Map<String, List<ValueSource>> = emptyMap(),
    ) : ActionKind() { override val type = ActionKindType.Submit }

    /** 从当前页面提取变量。 */
    @Serializable
    data class Extract(
        val variable: String,
        val source: ExtractSource,
    ) : ActionKind() { override val type = ActionKindType.Extract }

    /** 通用 HTTP 请求，允许在录制器外补录。 */
    @Serializable
    data class HttpRequest(
        val method: String,
        val urlTemplate: String,
        val headers: Map<String, ValueSource> = emptyMap(),
        val formBody: Map<String, List<ValueSource>> = emptyMap(),
        val jsonBody: ValueSource? = null,
    ) : ActionKind() { override val type = ActionKindType.HttpRequest }

    data class Delay(val ms: Long) : ActionKind() { override val type = ActionKindType.Delay }
    data class Goto(val label: String) : ActionKind() { override val type = ActionKindType.Goto }
    data class Stop(val reason: String = "") : ActionKind() { override val type = ActionKindType.Stop }
    data class EvalJs(val script: String) : ActionKind() { override val type = ActionKindType.EvalJs }
}

@Serializable
enum class ClickIntent {
    /** 自动判断：href 走 Navigate，form 内走 Submit，其余 JS。 */
    Automatic,
    /** 纯链接跳转，后台 GET。 */
    Navigate,
    /** 提交表单，后台 POST。 */
    Submit,
    /** 页面内局部刷新或 JS 更新，后台可能无法完全复刻。 */
    Javascript,
    /** 用户手写 HTTP 重放模板。 */
    CustomHttp,
}

@Serializable
enum class ReplayMode { Automatic, FrontendOnly, BackendOnly }

@Serializable
sealed class ValueSource {
    @Serializable
    data class Constant(val value: String) : ValueSource()
    @Serializable
    data class Variable(val name: String) : ValueSource()
    /** 回放前从当前 URL / header / form 重新读取。 */
    @Serializable
    data class Runtime(val key: String) : ValueSource()
    @Serializable
    data class UserPrompt(val hint: String = "") : ValueSource()
}

@Serializable
sealed class ExtractSource {
    @Serializable
    data class TextRegex(val regex: String, val group: Int = 1) : ExtractSource()
    @Serializable
    data class Element(val locator: ElementLocator, val attr: String = "text") : ExtractSource()
    @Serializable
    data class UrlParam(val name: String) : ExtractSource()
    @Serializable
    data class Header(val name: String) : ExtractSource()
}

@Serializable
enum class ComparisonOp { Eq, Ne, Lt, Le, Gt, Ge, Contains, NotContains }

@Serializable
sealed class Condition {
    @Serializable
    data class TextPresent(val text: String) : Condition()
    @Serializable
    data class TextGone(val text: String) : Condition()
    @Serializable
    data class ElementExists(val locator: ElementLocator) : Condition()
    @Serializable
    data class UrlMatches(val regex: String) : Condition()
    @Serializable
    data class Compare(val variable: String, val op: ComparisonOp, val value: ValueSource) : Condition()
    @Serializable
    data class All(val list: List<Condition>) : Condition()
    @Serializable
    data class Any(val list: List<Condition>) : Condition()
    @Serializable
    data class Not(val inner: Condition) : Condition()
}

@Serializable
sealed class LoopKind {
    @Serializable
    data class Fixed(val times: Int) : LoopKind()
    @Serializable
    data class While(val condition: Condition) : LoopKind()
    @Serializable
    data class Until(val condition: Condition) : LoopKind()
}
