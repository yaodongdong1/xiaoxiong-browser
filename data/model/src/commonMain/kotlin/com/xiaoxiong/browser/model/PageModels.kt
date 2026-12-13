package com.xiaoxiong.browser.model

import kotlinx.serialization.Serializable

/** 表单控件的稳定抽象，不绑定 DOM 细节。 */
@Serializable
sealed class FormControl {
    /** 控件唯一标识：若 name 存在，优先用；否则用控件在表单中的索引。 */
    abstract val key: String
    abstract val name: String?
    abstract val values: List<String>
    abstract val isEnabled: Boolean

    @Serializable
    data class Text(
        override val key: String,
        override val name: String?,
        override val values: List<String>,
        val placeholder: String? = null,
        override val isEnabled: Boolean = true,
    ) : FormControl()

    @Serializable
    data class Hidden(
        override val key: String,
        override val name: String?,
        override val values: List<String>,
        override val isEnabled: Boolean = false,
    ) : FormControl()

    @Serializable
    data class SubmitButton(
        override val key: String,
        override val name: String?,
        override val values: List<String>,
        val label: String? = null,
        override val isEnabled: Boolean = true,
    ) : FormControl()

    @Serializable
    data class CheckGroup(
        override val key: String,
        override val name: String?,
        override val values: List<String>,
        val options: List<Option>,
        val multi: Boolean,
        override val isEnabled: Boolean = true,
    ) : FormControl()

    @Serializable
    data class Select(
        override val key: String,
        override val name: String?,
        override val values: List<String>,
        val options: List<Option>,
        val multi: Boolean,
        override val isEnabled: Boolean = true,
    ) : FormControl()

    @Serializable
    data class Option(val value: String, val label: String, val selected: Boolean)
}

@Serializable
data class FormSnapshot(
    /** 表单在页面中的索引，兜底用。 */
    val formIndex: Int,
    /** form name，没有则为 null。 */
    val formName: String?,
    /** action URL，不绑定会话值。 */
    val action: String,
    /** method 统一大写。 */
    val method: String,
    /** 原始字段名顺序（含重复），后台提交时要保序。 */
    val controls: List<FormControl>,
    /** 提交按钮（成功控件），没识别到时为 null。 */
    val submitKey: String?,
) {
    fun controlByName(name: String): FormControl? =
        controls.firstOrNull { it.name == name }

    fun submitPayload(
        overrides: Map<String, List<String>>,
    ): Map<String, List<String>> {
        val base = linkedMapOf<String, List<String>>()
        controls.forEach { c ->
            if (!c.isEnabled) return@forEach
            val name = c.name ?: return@forEach
            base[name] = overrides[name] ?: c.values
        }
        return base
    }
}

@Serializable
data class ParsedPage(
    val url: String,
    val title: String,
    /** 去除 script/style 后的可见文本。 */
    val text: String,
    /** 原始 HTML，供定位器二次解析。 */
    val html: String,
    /** 链接集合，按页面顺序排列。 */
    val links: List<LinkRef>,
    val forms: List<FormSnapshot>,
) {
    @Serializable
    data class LinkRef(
        val index: Int,
        val text: String,
        val href: String,
        /** 所在行的完整文本（相邻 br 之间）。 */
        val rowText: String,
        /** 同文本中的序号（从 0 开始）。 */
        val duplicateIndex: Int,
        /** 前一个兄弟链接文本（首元素为 null）。 */
        val prevText: String?,
        /** 后一个兄弟链接文本（末元素为 null）。 */
        val nextText: String?,
    )
}
