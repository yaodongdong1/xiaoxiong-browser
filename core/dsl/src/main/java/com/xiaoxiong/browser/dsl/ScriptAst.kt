package com.xiaoxiong.browser.dsl

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer

@Serializable
data class ScriptAst(
    val id: String,
    val name: String,
    val description: String = "",
    val entryUrl: String? = null,
    val sessionTemplate: SessionTemplate = SessionTemplate(),
    val variables: List<VariableDef> = emptyList(),
    val steps: List<Step> = emptyList(),
    val labels: Map<String, String> = emptyMap(),
    val maxDurationMs: Long = 0,
    val stepTimeoutMs: Long = 30_000,
    val version: Int = 1,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    companion object {
        val json: Json = Json { prettyPrint = true; isLenient = true; ignoreUnknownKeys = true; encodeDefaults = true }
        fun fromJson(text: String): ScriptAst = json.decodeFromString(serializer(), text)
    }
    fun toJson(): String = json.encodeToString(serializer(), this)
}

@Serializable
data class SessionTemplate(
    val runtimeUrlParams: Map<String, String> = emptyMap(),
    val refreshAfterEveryStep: Set<String> = emptySet(),
)

@Serializable
data class VariableDef(
    val name: String,
    val defaultValue: String = "",
    val description: String = "",
    val sensitive: Boolean = false,
)

@Serializable
sealed class Step {
    abstract val id: String
    abstract val label: String
    abstract val enabled: Boolean
    abstract val onFailure: FailurePolicy

    @Serializable
    data class Action(
        override val id: String,
        override val label: String,
        val action: ActionKind,
        val wait: WaitConfig = WaitConfig.None,
        override val onFailure: FailurePolicy = FailurePolicy.Stop,
        override val enabled: Boolean = true,
    ) : Step()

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
data class WaitConfig(val kind: Kind = Kind.Navigate, val target: String = "", val timeoutMs: Long = 15_000) {
    enum class Kind { Navigate, TextAppear, TextGone, ElementExist, XhrIdle, Delay }
    companion object { val None = WaitConfig(kind = Kind.Navigate) }
}

@Serializable
enum class FailurePolicy { Stop, Retry, Skip, JumpToLabel }
@Serializable
enum class ClickIntent { Automatic, Navigate, Submit, Javascript, CustomHttp }
@Serializable
enum class ReplayMode { Automatic, FrontendOnly, BackendOnly }
@Serializable
enum class ActionKindType { Click, Input, Select, Submit, Extract, HttpRequest, Delay, Goto, Stop, EvalJs }
@Serializable
enum class ComparisonOp { Eq, Ne, Lt, Le, Gt, Ge, Contains, NotContains }
@Serializable
sealed class LoopKind {
    @Serializable data class Fixed(val times: Int) : LoopKind()
    @Serializable data class While(val condition: Condition) : LoopKind()
    @Serializable data class Until(val condition: Condition) : LoopKind()
}

@Serializable
sealed class ActionKind {
    abstract val type: ActionKindType
    @Serializable data class Click(
        val target: LinkLocator,
        val intent: ClickIntent = ClickIntent.Automatic,
        val forceMode: ReplayMode = ReplayMode.Automatic,
    ) : ActionKind() { override val type = ActionKindType.Click }

    @Serializable data class Input(
        val target: FormLocator,
        val valueSource: ValueSource,
    ) : ActionKind() { override val type = ActionKindType.Input }

    @Serializable data class Select(val target: FormLocator, val values: List<ValueSource>) : ActionKind() { override val type = ActionKindType.Select }

    @Serializable data class Submit(
        val target: FormLocator,
        val payloadOverrides: Map<String, List<ValueSource>> = emptyMap(),
    ) : ActionKind() { override val type = ActionKindType.Submit }

    @Serializable data class Extract(val variable: String, val source: ExtractSource) : ActionKind() { override val type = ActionKindType.Extract }

    @Serializable data class HttpRequest(
        val method: String,
        val urlTemplate: String,
        val headers: Map<String, ValueSource> = emptyMap(),
        val formBody: Map<String, List<ValueSource>> = emptyMap(),
        val jsonBody: ValueSource? = null,
    ) : ActionKind() { override val type = ActionKindType.HttpRequest }

    @Serializable data class Delay(val ms: Long) : ActionKind() { override val type = ActionKindType.Delay }
    @Serializable data class Goto(val label: String) : ActionKind() { override val type = ActionKindType.Goto }
    @Serializable data class Stop(val reason: String = "") : ActionKind() { override val type = ActionKindType.Stop }
    @Serializable data class EvalJs(val script: String) : ActionKind() { override val type = ActionKindType.EvalJs }
}

@Serializable
sealed class ValueSource {
    @Serializable data class Constant(val value: String) : ValueSource()
    @Serializable data class Variable(val name: String) : ValueSource()
    @Serializable data class Runtime(val key: String) : ValueSource()
    @Serializable data class UserPrompt(val hint: String = "") : ValueSource()
}

@Serializable
sealed class ExtractSource {
    @Serializable data class TextRegex(val regex: String, val group: Int = 1) : ExtractSource()
    @Serializable data class Element(val locator: ElementLocator, val attr: String = "text") : ExtractSource()
    @Serializable data class UrlParam(val name: String) : ExtractSource()
    @Serializable data class Header(val name: String) : ExtractSource()
}

@Serializable
sealed class Condition {
    @Serializable data class TextPresent(val text: String) : Condition()
    @Serializable data class TextGone(val text: String) : Condition()
    @Serializable data class ElementExists(val locator: ElementLocator) : Condition()
    @Serializable data class UrlMatches(val regex: String) : Condition()
    @Serializable data class Compare(val variable: String, val op: ComparisonOp, val value: ValueSource) : Condition()
    @Serializable data class All(val list: List<Condition>) : Condition()
    @Serializable data class Any(val list: List<Condition>) : Condition()
    @Serializable data class Not(val inner: Condition) : Condition()
}

@Serializable
data class LinkLocator(
    val text: String,
    val duplicateIndex: Int? = null,
    val rowContains: List<String> = emptyList(),
    val prevText: String? = null,
    val nextText: String? = null,
    val pageIndex: Int? = null,
)

@Serializable
data class FormLocator(
    val formName: String? = null,
    val actionContains: String? = null,
    val method: String? = null,
    val fieldName: String? = null,
    val fieldLabel: String? = null,
    val formIndex: Int? = null,
)

@Serializable
data class ElementLocator(
    val tag: String? = null,
    val cssSelector: String? = null,
    val xpath: String? = null,
    val textContains: List<String> = emptyList(),
    val attr: Map<String, String> = emptyMap(),
)
