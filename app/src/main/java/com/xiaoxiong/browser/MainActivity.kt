package com.xiaoxiong.browser

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xiaoxiong.browser.dsl.ScriptAst
import com.xiaoxiong.browser.runtime.OkHttpSession
import com.xiaoxiong.browser.runtime.PageParser
import com.xiaoxiong.browser.runtime.ScriptEngine
import com.xiaoxiong.browser.storage.AppDatabase
import com.xiaoxiong.browser.storage.ScriptEntity
import com.xiaoxiong.browser.webview.XbWebView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 首版主界面：
 * 1) 打开文字游戏链接（可切换后台/前台模式）
 * 2) 后台跑演示脚本（MockWebServer 模式下可验证）
 * 3) 展示已保存脚本列表
 *
 * 录制器 UI 在第二阶段补入：时间轴、选择器高亮、条件/循环编辑器。
 */
class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme { MainScreen(vm) }
        }
    }
}

class MainViewModel(application: android.app.Application) : AndroidViewModel(application) {
    private val db = AppDatabase.get(application).scriptDao()

    val scripts = mutableStateOf<List<ScriptEntity>>(emptyList())
    val logs = mutableStateOf<List<String>>(emptyList())
    val isRunning = mutableStateOf(false)

    init { refresh() }

    fun refresh() { viewModelScope.launch { scripts.value = db.list() } }

    fun saveScript(name: String, ast: ScriptAst) {
        viewModelScope.launch {
            db.upsert(ScriptEntity(ast.id, name, "", ast.toJson(), System.currentTimeMillis(), System.currentTimeMillis()))
            refresh()
        }
    }

    /** 后台模式：用 OkHttpSession 跑一个简单脚本，验证链路打通。 */
    fun runDemo(url: String, sid: String = "") {
        if (isRunning.value) return
        isRunning.value = true
        logs.value = emptyList()
        val logListener = object : ScriptEngine.Listener {
            override fun onLog(line: String) {
                logs.value = logs.value + line
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val session = OkHttpSession()
                if (sid.isNotBlank()) session.runtimeParams["sid"] = sid
                val page = session.get(url).let { PageParser.parse(it.bodyText, it.finalUrl) }
                withContext(Dispatchers.Main) { logs.value = logs.value + "打开页面：${page.title} (${page.links.size} 链接, ${page.forms.size} 表单)" }
                withContext(Dispatchers.Main) { logs.value = logs.value + "文本预览：${page.text.take(200)}" }
                withContext(Dispatchers.Main) { logs.value = logs.value + "准备就绪：首版后台引擎链路 OK" }
            } catch (t: Throwable) {
                withContext(Dispatchers.Main) { logs.value = logs.value + "失败：${t.message}" }
            } finally {
                withContext(Dispatchers.Main) { isRunning.value = false }
            }
        }
    }

    /** 启动前台 WebView 查看器（只做测试；正式录制器还要加桥接）。 */
    fun loadUrlInWebView(view: android.webkit.WebView, url: String) {
        XbWebView.setup(view)
        view.loadUrl(url)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScreen(vm: MainViewModel) {
    var url by remember { mutableStateOf("http://43.248.99.107:4006/gCmd.do?cmd=a&sid=9p0x0k7ea4karm4ah50l6") }
    var sid by remember { mutableStateOf("") }

    Scaffold(topBar = { TopAppBar(title = { Text("小熊浏览器 - 第一阶段") }) }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).fillMaxSize()) {
            Text("文字游戏辅助浏览器 v0.1", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(8.dp))

            OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("游戏链接") },
                modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = sid, onValueChange = { sid = it }, label = { Text("sid（可选，会自动附加到 URL）") },
                modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))

            Row {
                Button(onClick = { vm.runDemo(url, sid) }, enabled = !vm.isRunning.value) {
                    Text(if (vm.isRunning.value) "执行中..." else "后台访问页面（验证链路）")
                }
                Spacer(Modifier.width(8.dp))
                Button(onClick = { vm.refresh() }) { Text("刷新脚本列表") }
            }

            Spacer(Modifier.height(16.dp))
            Text("日志：", style = MaterialTheme.typography.titleMedium)
            LazyColumn(Modifier.fillMaxWidth().height(160.dp)) {
                items(vm.logs.value) { Text(it) }
            }

            Spacer(Modifier.height(16.dp))
            Text("已保存脚本：", style = MaterialTheme.typography.titleMedium)
            LazyColumn(Modifier.fillMaxWidth()) {
                items(vm.scripts.value) { s ->
                    Text("- ${s.name} (${java.time.Instant.ofEpochMilli(s.updatedAt)})")
                }
            }
        }
    }
}
