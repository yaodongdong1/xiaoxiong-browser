package com.xiaoxiong.browser

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * 首版主界面：只做三件事。
 * 1) 启动 WebView 页面，注入录制脚本；
 * 2) 展示已录制的脚本列表；
 * 3) 启动后台引擎跑脚本。
 *
 * 真正的时间轴编辑器、选择器候选高亮、条件/循环 UI 将在迭代中补入。
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                MainScreen()
            }
        }
    }
}

@Composable
private fun MainScreen() {
    val scripts = remember { mutableStateOf(listOf<ScriptRow>()) }
    Scaffold(
        topBar = { TopAppBar(title = { Text("小熊浏览器") }) }
    ) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).fillMaxSize()) {
            Text("第一阶段：录制器 + 后台引擎", style = MaterialTheme.typography.headlineSmall)
            Button(onClick = { /* TODO: 启动 WebView 并注入 RecorderInjection.main() */ }) {
                Text("开始录制")
            }
            Button(onClick = { /* TODO: 打开脚本编辑器 */ }) {
                Text("打开脚本编辑器")
            }
            Button(onClick = { /* TODO: 启动后台脚本引擎 Service */ }) {
                Text("启动后台执行服务")
            }
            LazyColumn(Modifier.padding(top = 16.dp)) {
                items(scripts.value) { s ->
                    Text("- ${s.name} (${s.stepCount} 步)")
                }
            }
        }
    }
}

private data class ScriptRow(val name: String, val stepCount: Int)
