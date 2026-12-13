package com.xiaoxiong.browser.http

import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.Charset

/** URL 查询参数的简单编解码工具，暴露给脚本层使用。 */
object QueryString {
    fun encode(params: Map<String, List<String>>, charset: Charset = Charsets.UTF_8): String =
        params.flatMap { (k, vs) -> vs.map { k to it } }
            .joinToString("&") { (k, v) ->
                k.urlEncode(charset) + "=" + v.urlEncode(charset)
            }

    fun decode(query: String, charset: Charset = Charsets.UTF_8): Map<String, List<String>> {
        if (query.isBlank()) return emptyMap()
        val out = linkedMapOf<String, MutableList<String>>()
        query.split('&').forEach { part ->
            val eq = part.indexOf('=')
            val (k, v) = if (eq < 0) part to "" else part.substring(0, eq) to part.substring(eq + 1)
            val key = URLDecoder.decode(k, charset.name())
            val value = URLDecoder.decode(v, charset.name())
            out.getOrPut(key) { mutableListOf() } += value
        }
        return out
    }

    private fun String.urlEncode(charset: Charset): String =
        URLEncoder.encode(this, charset.name()).replace("+", "%20")
}
