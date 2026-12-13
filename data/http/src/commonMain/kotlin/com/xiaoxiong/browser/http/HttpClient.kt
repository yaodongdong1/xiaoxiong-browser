package com.xiaoxiong.browser.http

import com.xiaoxiong.browser.model.HttpRequest
import com.xiaoxiong.browser.model.HttpResponse

/**
 * 平台无关的 HTTP 客户端接口。
 * 实现：
 * - JVM/Android 端：OkHttp；
 * - 前端 WebView 内嵌模式：直接走宿主 WebView 会话。
 */
interface HttpClient {
    suspend fun request(req: HttpRequest): HttpResponse
    suspend fun get(url: String): HttpResponse
    suspend fun postForm(url: String, form: Map<String, List<String>>): HttpResponse
}
