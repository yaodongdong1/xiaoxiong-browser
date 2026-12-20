package com.xiaoxiong.browser.runtime

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.Charset
import java.util.concurrent.TimeUnit

/**
 * 每个窗口一份的 HTTP 会话，完全隔离 Cookie / 当前 URL / 运行时参数。
 * 支持在每次请求后从响应 URL 自动刷新 sid / token 等参数。
 */
class OkHttpSession(
    private val userAgent: String = "Mozilla/5.0 (Linux; Android 11) AppleWebKit/537.36 Chrome/124",
) {
    private val cookieJar = InMemoryCookieJar()
    val client = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .followRedirects(true)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    var currentUrl: String = ""; private set
    var lastHtml: String = ""; private set
    val runtimeParams = linkedMapOf<String, String>()

    suspend fun get(url: String): ResponseResult = withContext(Dispatchers.IO) {
        val u = applyParams(url)
        val req = Request.Builder().url(u).get().header("User-Agent", userAgent)
            .header("Accept", "text/html,*/*").build()
        execute(req, u)
    }

    suspend fun postForm(url: String, form: Map<String, List<String>>): ResponseResult =
        withContext(Dispatchers.IO) {
            val u = applyParams(url)
            val body = FormBody.Builder().apply {
                form.forEach { (k, vs) -> vs.forEach { add(k, it) } }
            }.build()
            val req = Request.Builder().url(u).post(body).header("User-Agent", userAgent).build()
            execute(req, u)
        }

    suspend fun request(
        method: String, url: String,
        form: Map<String, List<String>> = emptyMap(),
        headers: Map<String, String> = emptyMap(),
        jsonBody: String? = null,
    ): ResponseResult = withContext(Dispatchers.IO) {
        val u = applyParams(url)
        val body: okhttp3.RequestBody? = when {
            form.isNotEmpty() -> FormBody.Builder().apply {
                form.forEach { (k, vs) -> vs.forEach { add(k, it) } }
            }.build()
            jsonBody != null -> jsonBody.toRequestBody("application/json; charset=utf-8".toMediaType())
            else -> null
        }
        val rb = Request.Builder().url(u).method(method.uppercase(), body)
        headers.forEach { (k, v) -> rb.header(k, v) }
        rb.header("User-Agent", userAgent)
        execute(rb.build(), u)
    }

    private fun execute(req: Request, requestedUrl: String): ResponseResult {
        client.newCall(req).execute().use { resp ->
            val html = resp.body?.string().orEmpty()
            val finalUrl = resp.request.url.toString()
            currentUrl = finalUrl; lastHtml = html
            val hdrs = linkedMapOf<String, List<String>>()
            resp.headers.names().forEach { hdrs[it] = resp.headers.values(it) }
            return ResponseResult(requestedUrl, finalUrl, resp.code, html, hdrs)
        }
    }

    private fun applyParams(url: String): String {
        if (runtimeParams.isEmpty()) return url
        val u = url.toHttpUrlOrNull() ?: return url
        val b = u.newBuilder()
        runtimeParams.forEach { (k, v) -> if (v.isNotBlank()) b.setQueryParameter(k, v) }
        return b.build().toString()
    }

    fun refreshFromUrlParams(vararg names: String) {
        val q = currentUrl.substringAfter('?', "")
        val params = QueryString.decode(q)
        names.forEach { params[it]?.firstOrNull()?.let { v -> runtimeParams[it] = v } }
    }

    fun cookiesFor(url: String) = url.toHttpUrlOrNull()?.let { cookieJar.loadForRequest(it) }.orEmpty()

    fun addCookie(url: String, cookie: String) {
        val httpUrl = url.toHttpUrlOrNull() ?: return
        val parsed = Cookie.parse(httpUrl, cookie) ?: return
        cookieJar.saveFromResponse(httpUrl, listOf(parsed))
    }
}

data class ResponseResult(
    val url: String, val finalUrl: String, val statusCode: Int,
    val bodyText: String, val headers: Map<String, List<String>>,
)

object QueryString {
    fun decode(query: String, charset: Charset = Charsets.UTF_8): Map<String, List<String>> {
        if (query.isBlank()) return emptyMap()
        val out = linkedMapOf<String, MutableList<String>>()
        query.split('&').forEach { part ->
            val eq = part.indexOf('=')
            val (k, v) = if (eq < 0) part to "" else part.substring(0, eq) to part.substring(eq + 1)
            out.getOrPut(URLDecoder.decode(k, charset.name())) { mutableListOf() } +=
                URLDecoder.decode(v, charset.name())
        }
        return out
    }
}

class InMemoryCookieJar : CookieJar {
    private val store = mutableMapOf<String, MutableList<Cookie>>()
    override fun saveFromResponse(url: okhttp3.HttpUrl, cookies: List<Cookie>) {
        store.getOrPut(url.host) { mutableListOf() }.addAll(cookies)
    }
    override fun loadForRequest(url: okhttp3.HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        val list = store.getOrPut(url.host) { mutableListOf() }
        val out = mutableListOf<Cookie>()
        val keep = mutableListOf<Cookie>()
        list.forEach { c ->
            if (c.expiresAt > now || !c.persistent) {
                if (c.matches(url)) out += c
                keep += c
            }
        }
        store[url.host] = keep
        return out
    }
}
