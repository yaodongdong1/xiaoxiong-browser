package com.xiaoxiong.browser.webview

import android.webkit.*
import com.xiaoxiong.browser.recording.RecorderInjection

/**
 * 给游戏 WebView 的封装：
 * 1) 自动注入录制器脚本；
 * 2) 设置 UserAgent、允许 JS/DOMStorage/FileAccess；
 * 3) 暴露 Cookie 同步到 OkHttpSession 的接口。
 *
 * 真正的 ScriptEngine 运行在 OkHttpSession（后台）；
 * WebView 仅在"用户正在查看"时创建，切走即销毁/切后台。
 */
class XbWebView private constructor() {
    companion object {
        fun setup(view: WebView, hostOnPayload: ((String) -> Unit)? = null) {
            view.settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                allowFileAccess = true
                allowContentAccess = true
                loadsImagesAutomatically = true
                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                userAgentString = "Mozilla/5.0 (Linux; Android 11) AppleWebKit/537.36 Chrome/124 Mobile"
            }
            view.webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    view?.evaluateJavascript(RecorderInjection.main(), null)
                    // 桥接 JS 回调到宿主
                    view?.addJavascriptInterface(HostApi(hostOnPayload), "XB_HOST")
                    // 重新注入一遍，确保每次导航后录制脚本都在
                    view?.post { view.evaluateJavascript(RecorderInjection.main(), null) }
                }
            }
            view.webChromeClient = WebChromeClient()
        }
    }
}

class HostApi(private val onPayload: ((String) -> Unit)?) {
    @JavascriptInterface
    fun record(payload: String) { onPayload?.invoke(payload) }
}
