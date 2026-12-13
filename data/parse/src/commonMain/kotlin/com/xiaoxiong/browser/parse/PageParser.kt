package com.xiaoxiong.browser.parse

import com.xiaoxiong.browser.model.FormControl
import com.xiaoxiong.browser.model.FormSnapshot
import com.xiaoxiong.browser.model.ParsedPage

/**
 * 页面解析器接口。commonMain 只放接口，实际实现由 JVM/JS 平台提供。
 * Android/JVM 端用 Jsoup，后续若要 WebAssembly 也可以独立实现。
 */
interface PageParser {
    /** 输入原始 HTML 和当前 URL，输出结构化页面。编码由平台实现负责。 */
    fun parse(html: String, url: String, title: String? = null): ParsedPage
}

/** 简单工厂，Android 端默认用 Jsoup。 */
object PageParserFactory {
    val default: PageParser by lazy { JsoupPageParser() }
}
