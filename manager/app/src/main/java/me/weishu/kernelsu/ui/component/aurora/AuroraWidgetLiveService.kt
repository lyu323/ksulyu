package me.weishu.kernelsu.ui.component.aurora

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.MainActivity

/**
 * 桌面挂件「实时刷新」：可选的前台服务，1s 只读采样并更新 RemoteViews。
 *
 * 默认关闭（此时走 App 前台 1s 推送 + 后台 60s 兜底），
 * 用户在首页硬件卡里显式开启后才启动；会有常驻通知，随时可关。
 * 不联网、不写系统节点、不加载驱动。
 */
class AuroraWidgetLiveService : Service() {

    companion object {
        private const val PREFS = "settings"
        private const val KEY = "aurora_widget_live"
        private const val CHANNEL = "ksuyu_widget_live"
        private const val NOTIF_ID = 42
        const val ACTION_TOGGLE = "ksuyu.widget.toggle"

        fun isOn(c: Context): Boolean =
            c.getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean(KEY, false)

        fun setOn(c: Context, on: Boolean) {
            c.getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(KEY, on).apply()
            val i = Intent(c, AuroraWidgetLiveService::class.java)
            if (on) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) c.startForegroundService(i)
                else c.startService(i)
            } else c.stopService(i)
        }
    }

    private var job: Job? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(NOTIF_ID, buildNotification())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_TOGGLE) {
            // 直接改偏好，避免 setOn() 再次 startService 造成重复 onStartCommand
            val next = !isOn(this)
            getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(KEY, next).apply()
            AuroraWidgetProvider.renderLatest(this)
            if (!next) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N)
                    stopForeground(STOP_FOREGROUND_REMOVE)
                else @Suppress("DEPRECATION") stopForeground(true)
                stopSelf()
                return START_NOT_STICKY
            }
        } else if (intent?.action == "ksuyu.widget.stop") {
            setOn(this, false)
            AuroraWidgetProvider.renderLatest(this)
            stopSelf()
            return START_NOT_STICKY
        }
        job?.cancel()
        job = CoroutineScope(Dispatchers.IO).launch {
            while (isActive) {
                try {
                    val snap = AuroraDeviceMonitor.sampleOnce()
                    AuroraWidgetProvider.render(this@AuroraWidgetLiveService, snap)
                } catch (_: Exception) {
                    // sysfs 单次读失败保留上一帧
                }
                delay(1000L)
            }
        }
        return START_STICKY
    }

    /** 划掉最近任务：部分国产 ROM 会连带杀掉前台服务，排一个 3s 短闹钟把实时刷新拉回。 */
    override fun onTaskRemoved(rootIntent: Intent?) {
        if (isOn(this)) AuroraWidgetProvider.scheduleQuickWake(applicationContext)
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        job?.cancel()
        job = null
        if (isOn(this)) AuroraWidgetProvider.scheduleQuickWake(applicationContext)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = getSystemService(NotificationManager::class.java) ?: return
        if (mgr.getNotificationChannel(CHANNEL) != null) return
        mgr.createNotificationChannel(
            NotificationChannel(CHANNEL, "挂件实时刷新", NotificationManager.IMPORTANCE_LOW).apply {
                description = "保持桌面挂件每秒更新硬件状态与 root 状态"
                setShowBadge(false)
            },
        )
    }

    private fun buildNotification(): Notification {
        val open = PendingIntent.getActivity(
            this, 9,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stop = PendingIntent.getService(
            this, 10,
            Intent(this, AuroraWidgetLiveService::class.java).setAction("ksuyu.widget.stop"),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val b = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            Notification.Builder(this, CHANNEL)
        else @Suppress("DEPRECATION") Notification.Builder(this)
        return b.setSmallIcon(R.drawable.ic_widget_stat)
            .setContentTitle("KSUYU 挂件实时刷新")
            .setContentText("划掉后台仍每 1 秒更新硬件与 root 状态 · 点此关闭")
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(Notification.Action.Builder(R.drawable.ic_widget_stat, "关闭实时刷新", stop).build())
            .build()
    }
}
