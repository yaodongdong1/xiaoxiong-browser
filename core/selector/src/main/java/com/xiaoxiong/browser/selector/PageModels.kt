package com.xiaoxiong.browser.selector

import java.io.Serializable

data class FormControl(
    val key: String, val name: String?, val values: List<String>, val isEnabled: Boolean,
    val label: String? = null, val type: String = "text",
) : Serializable {
    companion object {
        fun hidden(key: String, name: String?, values: List<String>) = FormControl(key, name, values, false, type = "hidden")
        fun text(key: String, name: String?, values: List<String>, label: String? = null, type: String = "text") = FormControl(key, name, values, true, label, type)
        fun submit(key: String, name: String?, values: List<String>, label: String? = null) = FormControl(key, name, values, true, label, "submit")
    }
}

data class FormSnapshot(
    val formIndex: Int, val formName: String?, val action: String, val method: String,
    val controls: List<FormControl>, val submitKey: String?,
) : Serializable {
    fun submitPayload(overrides: Map<String, List<String>>): Map<String, List<String>> {
        val base = linkedMapOf<String, List<String>>()
        controls.forEach { c ->
            if (!c.isEnabled) return@forEach
            val n = c.name ?: return@forEach
            base[n] = overrides[n] ?: c.values
        }
        overrides.forEach { (k, v) -> base[k] = v }
        return base
    }
}

data class LinkRef(
    val index: Int, val text: String, val href: String, val rowText: String,
    val duplicateIndex: Int, val prevText: String?, val nextText: String?,
) : Serializable

data class ParsedPage(
    val url: String, val title: String, val text: String, val html: String,
    val links: List<LinkRef>, val forms: List<FormSnapshot>,
) : Serializable
