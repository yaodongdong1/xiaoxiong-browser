package com.xiaoxiong.browser.webview

import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.xiaoxiong.browser.recording.RecorderInjection

/**
 * WebView 查看器封装：自动打开 JS/DOMStorage、注入录制脚本、桥接 payload 回宿主。
 *
 * 生命周期：
 * - 只在"用户正在查看"时创建一个 WebView；
 * - 切走或后台化时释放，后台脚本引擎继续用 OkHttpSession 跑；
 * - 这样既保留了用户手动操作的自由度，又不牺牲电量和 CPU。
 */
object XbWebView {

    /** 给 Activity / Fragment 里的 WebView 做一次性配置。 */
    fun setup(view: WebView, onPayload: ((String) -> Unit)? = null) {
        view.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = true
            allowContentAccess = true
            loadsImagesAutomatically = true
            mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            userAgentString = "Mozilla/5.0 (Linux; Android 11) AppleWebKit/537.36 Chrome/124 Mobile"
        }
        view.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                view?.addJavascriptInterface(HostBridge(onPayload), "XB_HOST")
                view?.evaluateJavascript(RecorderInjection.main(), null)
            }
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                return super.shouldOverrideUrlLoading(view, request)
            }
        }
        view.webChromeClient = WebChromeClient()
    }
}

/**
 * 暴露给 JS 的桥接对象。
 * JS 侧可以 `window.XB_RECORDER.push(...)` 或主动 `XB_HOST.record(JSON.stringify(payload))`。
 */
class HostBridge(private val onPayload: ((String) -> Unit)?) {
    @JavascriptInterface
    fun record(payload: String) { onPayload?.invoke(payload) }
}
