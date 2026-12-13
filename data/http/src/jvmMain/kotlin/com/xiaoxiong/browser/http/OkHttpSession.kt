package com.xiaoxiong.browser.http

import com.xiaoxiong.browser.model.HttpRequest
import com.xiaoxiong.browser.model.HttpResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.internal.EMPTY_REQUEST
import java.util.concurrent.TimeUnit

/**
 * 每个窗口一份，完全隔离 Cookie、当前 URL 和最新会话参数。
 * - 运行时注入 sid/token 等会话参数；
 * - 每次请求后自动保留响应页 HTML 供执行器解析；
 * - 与 WebView 共享 Cookie 时，上层 Activity 负责同步。
 */
class OkHttpSession(
    private val userAgent: String = DEFAULT_UA,
) : HttpClient {
    private val cookieJar = InMemoryCookieJar()
    private val client = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    var currentUrl: String = ""; private set
    var lastHtml: String = ""; private set
    var lastContentType: String = ""; private set

    /** 运行时参数覆盖，比如 sid、token。 */
    val runtimeParams = linkedMapOf<String, String>()

    override suspend fun request(req: HttpRequest): HttpResponse = withContext(Dispatchers.IO) {
        val url = applyRuntimeParams(req.url)
        val builder = Request.Builder().url(url).method(req.method.uppercase(), buildBody(req))
        req.headers.forEach { (k, v) -> builder.header(k, v) }
        builder.header("User-Agent", userAgent)
        val built = builder.build()
        if (built.header("Accept") == null) builder.header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
        execute(builder.build(), url)
    }

    override suspend fun get(url: String): HttpResponse = withContext(Dispatchers.IO) {
        val u = applyRuntimeParams(url)
        val req = Request.Builder()
            .url(u)
            .get()
            .header("User-Agent", userAgent)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .build()
        execute(req, u)
    }

    override suspend fun postForm(url: String, form: Map<String, List<String>>): HttpResponse = withContext(Dispatchers.IO) {
        val u = applyRuntimeParams(url)
        val body = FormBody.Builder().apply {
            form.forEach { (k, values) -> values.forEach { add(k, it) } }
        }.build()
        val req = Request.Builder()
            .url(u)
            .post(body)
            .header("User-Agent", userAgent)
            .build()
        execute(req, u)
    }

    private fun execute(req: Request, requestedUrl: String): HttpResponse {
        client.newCall(req).execute().use { resp ->
            val finalUrl = resp.request.url.toString()
            val html = resp.body?.string().orEmpty()
            val contentType = resp.header("Content-Type").orEmpty()
            currentUrl = finalUrl
            lastHtml = html
            lastContentType = contentType
            val headers = mutableMapOf<String, List<String>>()
            resp.headers.names().forEach { name ->
                headers[name] = resp.headers.values(name)
            }
            val chain = resp.priorResponse?.let { listOf(it.request.url.toString()) } ?: emptyList()
            return HttpResponse(
                url = requestedUrl,
                finalUrl = finalUrl,
                statusCode = resp.code,
                headers = headers,
                bodyText = html,
                contentType = contentType,
                redirectChain = chain,
            )
        }
    }

    private fun buildBody(req: HttpRequest): okhttp3.RequestBody {
        val method = req.method.uppercase()
        if (req.formBody.isNotEmpty()) {
            val fb = FormBody.Builder()
            req.formBody.forEach { (k, values) -> values.forEach { fb.add(k, it) } }
            return fb.build()
        }
        req.jsonBody?.let {
            val ct = req.headers["Content-Type"] ?: "application/json; charset=utf-8"
            return it.toRequestBody(ct.toMediaTypeOrNull())
        }
        return when (method) {
            "POST", "PUT", "PATCH" -> EMPTY_REQUEST
            else -> EMPTY_REQUEST
        }
    }

    private fun applyRuntimeParams(url: String): String {
        if (runtimeParams.isEmpty()) return url
        val u = url.toHttpUrlOrNull() ?: return url
        val b = u.newBuilder()
        runtimeParams.forEach { (k, v) ->
            if (v.isBlank()) return@forEach
            val existing = u.queryParameter(k)
            if (existing == null) b.addQueryParameter(k, v)
            else b.setQueryParameter(k, v)
        }
        return b.build().toString()
    }

    fun cookiesFor(url: String): List<Cookie> =
        url.toHttpUrlOrNull()?.let { cookieJar.loadForRequest(it) }.orEmpty()

    fun addCookie(url: String, cookie: String) {
        val parsed = Cookie.parse(url.toHttpUrlOrNull() ?: return, cookie) ?: return
        cookieJar.saveFromResponse(parsed.domain, listOf(parsed))
    }

    /** 从响应头 Set-Cookie 里刷新运行时参数，比如新 sid。 */
    fun refreshRuntimeParamsFromCookies(vararg names: String) {
        val current = currentUrl.toHttpUrlOrNull() ?: return
        val cookies = cookieJar.loadForRequest(current)
        names.forEach { name ->
            val value = cookies.firstOrNull { it.name == name }?.value
            if (!value.isNullOrBlank()) runtimeParams[name] = value
        }
    }

    companion object {
        const val DEFAULT_UA = "Mozilla/5.0 (Linux; Android 11; SM-G991B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
    }
}

private fun String.toMediaTypeOrNull() = okhttp3.MediaType.parse(this)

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
