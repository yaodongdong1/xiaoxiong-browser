package com.xiaoxiong.browser.runtime

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat

/**
 * 后台脚本执行服务。首版只负责把 Engine 放到前台服务上下文里，
 * 真正的调度由 ScheduledTaskDao + WorkManager 或协程调度器接管。
 */
class ScriptExecutionService : Service() {
    private lateinit var nm: NotificationManager

    override fun onCreate() {
        super.onCreate()
        nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "脚本执行",
                NotificationManager.IMPORTANCE_LOW,
            )
            nm.createNotificationChannel(channel)
        }
        startForeground(NOTIFICATION_ID, buildNotification("空闲中"))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val scriptName = intent?.getStringExtra("scriptName") ?: "未命名"
        nm.notify(NOTIFICATION_ID, buildNotification("正在执行：$scriptName"))
        return START_STICKY
    }

    private fun buildNotification(text: String): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("小熊浏览器 - 脚本引擎")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setOngoing(true)
            .build()

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "xb_script_engine"
        private const val NOTIFICATION_ID = 1001
    }
}
