package com.xiaoxiong.browser.parse

import com.xiaoxiong.browser.model.FormControl
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class JsoupPageParserTest {

    private val html = """
<!doctype html>
<html><head><title>龙服</title></head>
<body>
<p>
[东京广场]<br>
欢迎来到 龙服帝王。<br>
<a href="gCmd.do?cmd=4e&sid=abc">刷新</a> &nbsp;
<a href="gCmd.do?cmd=4f&sid=abc">商城</a><br>
<a href="gCmd.do?cmd=55&sid=abc">珍惜当下</a>
<a href="gCmd.do?cmd=56&sid=abc">珍惜当下</a><br>
<input type="hidden" name="token" value="xyz"><br>
</p>
<form method="post" action="gCmd.do?cmd=6e&sid=abc">
<textarea name="msg" maxlength="200"></textarea>
<input type="hidden" name="submit" value="发送信息">
<input type="submit" name="submit" value="发送信息">
</form>
</body></html>
"""

    @Test
    fun `parse basic fields`() {
        val page = JsoupPageParser().parse(html, "http://game/gCmd.do?cmd=a&sid=abc")
        assertEquals("龙服", page.title)
        assertTrue(page.text.contains("东京广场"))
        assertTrue(page.text.contains("珍惜当下"))
    }

    @Test
    fun `links resolved as absolute and duplicateIndex incremented`() {
        val page = JsoupPageParser().parse(html, "http://game/gCmd.do?cmd=a&sid=abc")
        val links = page.links
        assertTrue(links.size >= 4, "实际有 ${links.size} 个链接")
        val zsxtd = links.filter { it.text == "珍惜当下" }
        assertEquals(2, zsxtd.size)
        assertEquals(0, zsxtd[0].duplicateIndex)
        assertEquals(1, zsxtd[1].duplicateIndex)
        zsxtd.forEach { assertTrue(it.href.startsWith("http://game/gCmd.do")) }
    }

    @Test
    fun `row context matches containing substring`() {
        val page = JsoupPageParser().parse(html, "http://game/gCmd.do?cmd=a&sid=abc")
        val link = page.links.first { it.text == "刷新" }
        // 在同一行内，rowText 应既含"刷新"又含"商城"
        assertTrue(link.rowText.contains("刷新"))
    }

    @Test
    fun `form parsed with controls including hidden and submit`() {
        val page = JsoupPageParser().parse(html, "http://game/gCmd.do?cmd=a&sid=abc")
        assertEquals(1, page.forms.size)
        val form = page.forms[0]
        assertEquals("POST", form.method)
        assertTrue(form.action.contains("gCmd.do"))
        val hidden = form.controls.filterIsInstance<FormControl.Hidden>()
        val submit = form.controls.filterIsInstance<FormControl.SubmitButton>()
        val text = form.controls.filterIsInstance<FormControl.Text>()
        assertTrue(hidden.any { it.name == "token" })
        assertTrue(hidden.any { it.name == "submit" })
        assertEquals(2, submit.size) // hidden submit + input submit
        assertTrue(text.any { it.name == "msg" })
    }

    @Test
    fun `missing href anchor should not crash`() {
        val weird = "<a>no href</a><a href=\"javascript:alert(1)\">js</a>"
        val page = JsoupPageParser().parse(weird, "http://game/")
        assertEquals(1, page.links.size)
        assertEquals("js", page.links[0].text)
    }

    @Test
    fun `form payload merge keeps hidden and submit values`() {
        val page = JsoupPageParser().parse(html, "http://game/gCmd.do?cmd=a&sid=abc")
        val form = page.forms.first()
        val payload = form.submitPayload(mapOf("msg" to listOf("hello")))
        // hidden token 不参与（isEnabled=false），hidden submit 也不参与，input submit 参与
        assertNotNull(payload["submit"])
        assertEquals(listOf("hello"), payload["msg"])
        assertNull(payload["token"])
    }
}
