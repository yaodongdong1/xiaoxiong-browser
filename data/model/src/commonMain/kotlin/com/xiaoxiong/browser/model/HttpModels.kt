package com.xiaoxiong.browser.model

import kotlinx.serialization.Serializable

/**
 * HTTP 请求响应的通用结构，供 OkHttp 和 WebView 采集都用同一份类型。
 * 刻意避开了 Android 依赖，让 KMP 端也能解析脚本日志。
 */
@Serializable
data class HttpResponse(
    val url: String,
    val finalUrl: String,
    val statusCode: Int,
    val headers: Map<String, List<String>>,
    val bodyText: String,
    val contentType: String,
    val redirectChain: List<String> = emptyList(),
) {
    fun firstHeader(name: String): String? =
        headers.entries.firstOrNull { (k, _) -> k.equals(name, ignoreCase = true) }
            ?.value?.firstOrNull()

    fun charset(): String? {
        val contentType = firstHeader("Content-Type") ?: contentType
        val match = Regex("charset=([A-Za-z0-9._-]+)", RegexOption.IGNORE_CASE)
            .find(contentType)
        return match?.groupValues?.getOrNull(1)
    }
}

/** 序列化时稳定，不携带会话敏感值。 */
@Serializable
data class HttpRequest(
    val method: String,
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val formBody: Map<String, List<String>> = emptyMap(),
    val jsonBody: String? = null,
)
