package com.xiaoxiong.browser.runtime

import com.xiaoxiong.browser.dsl.ActionKind
import com.xiaoxiong.browser.dsl.ClickIntent
import com.xiaoxiong.browser.dsl.ComparisonOp
import com.xiaoxiong.browser.dsl.Condition
import com.xiaoxiong.browser.dsl.Extract
import com.xiaoxiong.browser.dsl.LinkLocator
import com.xiaoxiong.browser.dsl.ScriptAst
import com.xiaoxiong.browser.dsl.SessionTemplate
import com.xiaoxiong.browser.dsl.Step
import com.xiaoxiong.browser.dsl.Submit
import com.xiaoxiong.browser.dsl.ValueSource
import com.xiaoxiong.browser.http.OkHttpSession
import com.xiaoxiong.browser.parse.JsoupPageParser
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class ScriptEngineTest {

    private lateinit var server: MockWebServer
    private lateinit var base: String

    @BeforeEach
    fun setup() {
        server = MockWebServer()
        server.start()
        base = server.url("/gCmd.do").toString()
    }

    @AfterEach
    fun teardown() { server.shutdown() }

    /**
     * 模拟游戏页面：每次 GET 命令码 cmd 都变化，但文本/表单保持不变。
     * 这验证引擎**不依赖固定 cmd**，而能按文本/上下文重新定位元素。
     */
    private fun enqueueHtml(cmd: String, stamina: Int) {
        val html = """
<!doctype html><html><head><title>龙服</title></head><body>
<p>
[东京广场]<br>
当前体力：$stamina<br>
<a href="gCmd.do?cmd=${cmd}0&sid=abc">刷新</a><br>
<a href="gCmd.do?cmd=${cmd}1&sid=abc">商城</a><br>
<a href="gCmd.do?cmd=${cmd}2&sid=abc">珍惜当下</a>
<a href="gCmd.do?cmd=${cmd}3&sid=abc">珍惜当下</a><br>
<form method="post" action="gCmd.do?cmd=${cmd}9&sid=abc">
<textarea name="msg"></textarea>
<input type="submit" name="submit" value="发送信息">
</form>
</p></body></html>
"""
        server.enqueue(MockResponse().setResponseCode(200).setBody(html).setHeader("Content-Type", "text/html; charset=utf-8"))
    }

    @Test
    fun `engine clicks dynamic-command link without relying on fixed cmd`() = runBlocking {
        // 第一次打开
        enqueueHtml("4e", 10)
        // 点击刷新 -> 引擎解析新页面并点击"商城"
        enqueueHtml("70", 10)
        // 点击商城 -> 提取体力
        enqueueHtml("71", 10)

        val ast = ScriptAst(
            id = "t1",
            name = "测试脚本",
            entryUrl = "$base?cmd=a&sid=abc",
            sessionTemplate = SessionTemplate(
                runtimeUrlParams = mapOf("sid" to "abc"),
                refreshAfterEveryStep = setOf("sid"),
            ),
            steps = listOf(
                Step.Action(
                    id = "s1",
                    label = "点击刷新",
                    action = ActionKind.Click(
                        target = LinkLocator(text = "刷新"),
                        intent = ClickIntent.Navigate,
                    ),
                ),
                Step.Action(
                    id = "s2",
                    label = "点击商城",
                    action = ActionKind.Click(
                        target = LinkLocator(text = "商城"),
                        intent = ClickIntent.Navigate,
                    ),
                ),
            ),
        )

        val http = OkHttpSession()
        val engine = ScriptEngine(ast, http, JsoupPageParser())
        val log = mutableListOf<String>()
        engine.run(listener = object : ScriptEngine.Listener {
            override fun onStepStart(stepId: String, label: String, currentUrl: String) { log += "START $label" }
            override fun onStepEnd(stepId: String, label: String, result: String) { log += "END $label" }
            override fun onLog(line: String) { log += line }
        })

        // 验证收到了 3 次请求：初始 + 点击刷新 + 点击商城
        assertEquals(3, server.requestCount)
        val urls = (0 until server.requestCount).map { server.takeRequest().path!! }
        assertTrue(urls.any { it.contains("cmd=a") || it.contains("cmd=4e") || it.contains("cmd=70") })
        assertTrue(urls.any { it.contains("cmd=71") })
        assertTrue(log.any { it.startsWith("匹配链接") })
    }

    @Test
    fun `engine extracts stamina and executes conditional branch`() = runBlocking {
        enqueueHtml("10", 5)
        enqueueHtml("20", 5) // 点击刷新后的新页面，体力仍>0
        enqueueHtml("30", 5) // 进入商城后的页面

        val ast = ScriptAst(
            id = "t2",
            name = "条件脚本",
            entryUrl = "$base?cmd=a&sid=abc",
            sessionTemplate = SessionTemplate(
                runtimeUrlParams = mapOf("sid" to "abc"),
                refreshAfterEveryStep = setOf("sid"),
            ),
            steps = listOf(
                Step.Action(
                    id = "e1",
                    label = "提取体力",
                    action = Extract(
                        variable = "stamina",
                        source = com.xiaoxiong.browser.dsl.ExtractSource.TextRegex("体力：(\\d+)"),
                    ),
                ),
                Step.Branch(
                    id = "b1",
                    label = "体力检查",
                    condition = Condition.Compare("stamina", ComparisonOp.Gt, ValueSource.Constant("0")),
                    thenSteps = listOf(
                        Step.Action(
                            id = "c1",
                            label = "点击刷新",
                            action = ActionKind.Click(
                                target = LinkLocator(text = "刷新"),
                                intent = ClickIntent.Navigate,
                            ),
                        ),
                        Step.Action(
                            id = "c2",
                            label = "点击商城",
                            action = ActionKind.Click(
                                target = LinkLocator(text = "商城"),
                                intent = ClickIntent.Navigate,
                            ),
                        ),
                    ),
                ),
            ),
        )

        val http = OkHttpSession()
        val engine = ScriptEngine(ast, http, JsoupPageParser())
        val log = mutableListOf<String>()
        engine.run(listener = object : ScriptEngine.Listener {
            override fun onStepStart(stepId: String, label: String, currentUrl: String) { log += "START $label" }
            override fun onStepEnd(stepId: String, label: String, result: String) { log += "END $label" }
            override fun onLog(line: String) { log += line }
        })

        assertEquals(3, server.requestCount)
        assertTrue(log.contains("变量 stamina = 5"))
        assertTrue(log.contains("条件[体力检查] -> true"))
        assertTrue(log.any { it.contains("点击刷新") })
        assertTrue(log.any { it.contains("点击商城") })
    }

    @Test
    fun `duplicate text link requires row context`() = runBlocking {
        // 重复文本"珍惜当下"出现在不同行。脚本没给 rowContains 时应报错。
        enqueueHtml("10", 5)
        val ast = ScriptAst(
            id = "t3",
            name = "重复文本测试",
            entryUrl = "$base?cmd=a&sid=abc",
            sessionTemplate = SessionTemplate(runtimeUrlParams = mapOf("sid" to "abc")),
            steps = listOf(
                Step.Action(
                    id = "s1",
                    label = "点击珍惜当下",
                    action = ActionKind.Click(
                        target = LinkLocator(text = "珍惜当下"),
                        intent = ClickIntent.Navigate,
                    ),
                ),
            ),
        )
        val http = OkHttpSession()
        val engine = ScriptEngine(ast, http, JsoupPageParser())
        val log = mutableListOf<String>()
        var threw: Throwable? = null
        try {
            engine.run(listener = object : ScriptEngine.Listener {
                override fun onStepStart(stepId: String, label: String, currentUrl: String) {}
                override fun onStepEnd(stepId: String, label: String, result: String) {}
                override fun onLog(line: String) { log += line }
            })
        } catch (t: Throwable) { threw = t }
        assertTrue(threw is IllegalArgumentException, "应该因为多候选项而抛出异常，实际：$threw")
        assertTrue((threw?.message ?: "").contains("多候选项"))
    }

    @Test
    fun `engine posts form and merges runtime params into url`() = runBlocking {
        enqueueHtml("10", 5)
        enqueueHtml("9c", 5) // 提交后页面

        server.enqueue(MockResponse().setResponseCode(200).setBody("ok").setHeader("Content-Type", "text/html"))

        val ast = ScriptAst(
            id = "t4",
            name = "表单测试",
            entryUrl = "$base?cmd=a&sid=abc",
            sessionTemplate = SessionTemplate(runtimeUrlParams = mapOf("sid" to "abc")),
            steps = listOf(
                Step.Action(
                    id = "s1",
                    label = "提交聊天",
                    action = Submit(
                        target = com.xiaoxiong.browser.dsl.FormLocator(formIndex = 0, method = "POST"),
                        payloadOverrides = mapOf(
                            "msg" to listOf(ValueSource.Constant("hello")),
                            "submit" to listOf(ValueSource.Constant("发送信息")),
                        ),
                    ),
                ),
            ),
        )
        val http = OkHttpSession()
        val engine = ScriptEngine(ast, http, JsoupPageParser())
        val log = mutableListOf<String>()
        engine.run(listener = object : ScriptEngine.Listener {
            override fun onStepStart(stepId: String, label: String, currentUrl: String) {}
            override fun onStepEnd(stepId: String, label: String, result: String) {}
            override fun onLog(line: String) { log += line }
        })

        // 两次请求：GET 首屏 + POST 表单
        assertEquals(2, server.requestCount)
        val req = server.takeRequest()
        assertEquals("GET", req.method)
        val post = server.takeRequest()
        assertEquals("POST", post.method)
        val body = post.body.readUtf8()
        assertTrue(body.contains("msg=hello"))
        assertTrue(body.contains("submit="))
    }
}
