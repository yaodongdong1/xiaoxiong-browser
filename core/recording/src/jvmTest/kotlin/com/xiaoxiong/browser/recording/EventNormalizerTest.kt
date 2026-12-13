package com.xiaoxiong.browser.recording

import com.xiaoxiong.browser.dsl.ActionKind
import com.xiaoxiong.browser.model.ParsedPage
import com.xiaoxiong.browser.parse.JsoupPageParser
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class EventNormalizerTest {

    private val home = """
<p>欢迎</p>
<a href="gCmd.do?cmd=4e&sid=abc">刷新</a>
<a href="gCmd.do?cmd=4f&sid=abc">商城</a>
<form method="post" action="gCmd.do?cmd=6e&sid=abc">
<textarea name="msg"></textarea>
<input type="submit" name="submit" value="发送信息">
</form>
"""

    private fun page() = JsoupPageParser().parse(home, "http://game/gCmd.do?cmd=a&sid=abc")

    @Test
    fun `single click event normalizes to Click action with Navigate intent`() {
        val p = page()
        val target = p.links.first { it.text == "刷新" }
        val events = listOf(
            RawEvent.Click(
                snapshot = ClickSnapshot(
                    text = target.text,
                    href = target.href,
                    rowText = target.rowText,
                    duplicateIndex = target.duplicateIndex,
                    prevText = target.prevText,
                    nextText = target.nextText,
                    pageAnchorIndex = target.index,
                ),
                pageBefore = p,
            ),
        )
        val script = EventNormalizer.buildScript(events, p)
        assertEquals(1, script.steps.size)
        val step = script.steps.first() as com.xiaoxiong.browser.dsl.Step.Action
        val click = step.action as ActionKind.Click
        assertEquals("刷新", click.target.text)
        assertEquals(com.xiaoxiong.browser.dsl.ClickIntent.Navigate, click.intent)
    }

    @Test
    fun `input plus submit produce two steps and submit payload keeps hidden`() {
        val p = page()
        val events = listOf(
            RawEvent.Input(
                InputSnapshot("msg", "msg", "textarea", "", "gCmd.do?cmd=6e&sid=abc", "POST", 0, "msg"),
                pageBefore = p,
            ),
            RawEvent.Submit(
                FormSubmitSnapshot(
                    formName = null,
                    formAction = "gCmd.do?cmd=6e&sid=abc",
                    formMethod = "POST",
                    formIndex = 0,
                    submitKey = "submit",
                    submitLabel = "发送信息",
                    fields = mapOf(
                        "msg" to listOf("hello"),
                        "submit" to listOf("发送信息"),
                    ),
                ),
                pageBefore = p,
                pageAfter = p.copy(url = "http://game/gCmd.do?cmd=4c&sid=abc"),
            ),
        )
        val script = EventNormalizer.buildScript(events, p)
        assertTrue(script.steps.size >= 2)
        val submitStep = script.steps.last() as com.xiaoxiong.browser.dsl.Step.Action
        val submit = submitStep.action as ActionKind.Submit
        assertTrue(submit.payloadOverrides.containsKey("msg"))
        assertEquals(listOf("hello"), submit.payloadOverrides["msg"]?.map { (it as com.xiaoxiong.browser.dsl.ValueSource.Constant).value })
    }

    @Test
    fun `session template captures sid from entry URL`() {
        val p = page()
        val script = EventNormalizer.buildScript(emptyList(), p)
        assertEquals("abc", script.sessionTemplate.runtimeUrlParams["sid"])
        assertTrue(script.sessionTemplate.refreshAfterEveryStep.contains("sid"))
    }
}
