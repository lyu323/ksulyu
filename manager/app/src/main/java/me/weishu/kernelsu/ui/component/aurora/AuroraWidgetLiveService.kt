package me.weishu.kernelsu.ui.component.aurora

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.MainActivity

/**
 * 桌面挂件「实时刷新」前台服务：1s 只读采样并更新 RemoteViews。
 *
 * v42 关键修复（划掉后台 / 自动实时失效的根因）：
 *  - Android 12+ 后台广播里 startForegroundService 会被系统拒绝
 *    （ForegroundServiceStartNotAllowedException），v41 的守护接收器从广播直接起服务必失败。
 *    现在守护广播只负责「排精确闹钟」，由 setAlarmClock 的豁免窗口启动服务；
 *  - 服务被杀 / 划卡 / 开机 / 应用替换后，用精确闹钟 + APPWIDGET 更新双通道恢复；
 *  - 支持静默通知（隐藏后台通知）与最近任务隐藏，均可在首页随时开关；
 *  - 不联网、不写系统节点、不加载驱动。
 */
class AuroraWidgetLiveService : Service() {

    companion object {
        private const val PREFS = "settings"
        private const val KEY = "aurora_widget_live"
        private const val CHANNEL = "ksuyu_widget_live"
        private const val CHANNEL_SILENT = "ksuyu_widget_live_silent"
        private const val NOTIF_ID = 42
        const val ACTION_TOGGLE = "ksuyu.widget.toggle"
        const val ACTION_SILENT = "ksuyu.widget.silent"
        private const val ACTION_STOP = "ksuyu.widget.stop"

        /** 进程内真实运行状态：进程被杀后复位，首页状态文案据此显示。 */
        @Volatile var isRunning = false
            private set

        fun isOn(c: Context): Boolean =
            c.getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean(KEY, false)

        /** 只写偏好不启动服务：供后台广播在无 FGS 启动豁免时使用。 */
        fun markOn(c: Context, on: Boolean) {
            c.getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(KEY, on).apply()
        }

        fun setOn(c: Context, on: Boolean) {
            markOn(c, on)
            if (on) startNow(c) else c.stopService(Intent(c, AuroraWidgetLiveService::class.java))
        }

        /** 直接启动：仅在前台 Activity / 精确闹钟豁免窗口里调用才不会被系统拒绝。 */
        fun startNow(c: Context): Boolean = try {
            val i = Intent(c.applicationContext, AuroraWidgetLiveService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                c.applicationContext.startForegroundService(i)
            else c.applicationContext.startService(i)
            true
        } catch (_: Throwable) { false }

        /** 切换静默通知后刷新常驻通知（渠道 importance 需重建）。 */
        fun refreshNotification(c: Context) {
            if (!isRunning) return
            try {
                c.startService(Intent(c, AuroraWidgetLiveService::class.java).setAction(ACTION_SILENT))
            } catch (_: Throwable) { }
        }

        /**
         * 精确闹钟是 Android 12+ 少数允许「从后台启动前台服务」的豁免窗口。
         * setAlarmClock 同时能穿透低电/Doze 冻结，用于把被杀的服务快速拉回。
         */
        fun scheduleStart(c: Context, delayMs: Long = 1200L) {
            try {
                val am = c.applicationContext.getSystemService(ALARM_SERVICE) as? AlarmManager ?: return
                val pi = PendingIntent.getBroadcast(
                    c.applicationContext, 13,
                    Intent(c.applicationContext, AuroraWidgetWakeReceiver::class.java)
                        .setAction(AuroraWidgetWakeReceiver.ACTION_START_FGS),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                val at = System.currentTimeMillis() + delayMs
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    am.setAlarmClock(AlarmManager.AlarmClockInfo(at, pi), pi)
                } else {
                    am.set(AlarmManager.RTC_WAKEUP, at, pi)
                }
            } catch (_: Throwable) { }
        }
    }

    private var job: Job? = null

    override fun onCreate() {
        super.onCreate()
        createChannels()
        startForeground(NOTIF_ID, buildNotification())
        isRunning = true
        // 服务一起来就挂上死人开关，掉了 10s 内必被唤醒
        AuroraKeepAlive.scheduleWatchdog(applicationContext)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_SILENT -> {
                // 静默偏好已写，只需用新渠道重建通知
                createChannels()
                refreshNotif()
            }
            ACTION_TOGGLE -> {
                val next = !isOn(this)
                markOn(this, next)
                AuroraWidgetProvider.renderLatest(this)
                if (!next) {
                    AuroraKeepAlive.cancelWatchdog(applicationContext)
                    stopForegroundCompat()
                    stopSelf()
                    return START_NOT_STICKY
                }
            }
            ACTION_STOP -> {
                markOn(this, false)
                AuroraKeepAlive.cancelWatchdog(applicationContext)
                AuroraWidgetProvider.renderLatest(this)
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }
        }
        job?.cancel()
        job = CoroutineScope(Dispatchers.IO).launch {
            while (isActive) {
                try {
                    val snap = AuroraDeviceMonitor.sampleOnce()
                    AuroraWidgetProvider.render(this@AuroraWidgetLiveService, snap)
                    // 每帧续一次看门狗：服务活着时它永远不触发，停了 10s 内补帧
                    AuroraKeepAlive.scheduleWatchdog(applicationContext)
                } catch (_: Exception) {
                    // sysfs 单次读失败保留上一帧
                }
                delay(1000L)
            }
        }
        return START_STICKY
    }

    private fun refreshNotif() {
        try {
            val mgr = getSystemService(NotificationManager::class.java)
            mgr?.notify(NOTIF_ID, buildNotification())
        } catch (_: Throwable) { }
    }

    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) stopForeground(STOP_FOREGROUND_REMOVE)
        else @Suppress("DEPRECATION") stopForeground(true)
    }

    /** 划掉最近任务：精确闹钟是后台拉起 FGS 的合法窗口，比普通广播更可靠。 */
    override fun onTaskRemoved(rootIntent: Intent?) {
        if (isOn(this)) scheduleStart(applicationContext, 1200L)
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        job?.cancel()
        job = null
        isRunning = false
        if (isOn(this)) scheduleStart(applicationContext, 1200L)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = getSystemService(NotificationManager::class.java) ?: return
        if (mgr.getNotificationChannel(CHANNEL) == null) {
            mgr.createNotificationChannel(
                NotificationChannel(CHANNEL, "挂件实时刷新", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "保持桌面挂件每秒更新硬件状态与 root 状态"
                    setShowBadge(false)
                },
            )
        }
        if (mgr.getNotificationChannel(CHANNEL_SILENT) == null) {
            mgr.createNotificationChannel(
                NotificationChannel(CHANNEL_SILENT, "挂件后台守护", NotificationManager.IMPORTANCE_MIN).apply {
                    description = "静默守护，不显示状态栏图标与声音"
                    setShowBadge(false)
                    setSound(null, null)
                    enableVibration(false)
                },
            )
        }
    }

    private fun buildNotification(): Notification {
        val silent = AuroraStealthPrefs.silent(this)
        val open = PendingIntent.getActivity(
            this, 9,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stop = PendingIntent.getService(
            this, 10,
            Intent(this, AuroraWidgetLiveService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val b = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            Notification.Builder(this, if (silent) CHANNEL_SILENT else CHANNEL)
        else @Suppress("DEPRECATION") Notification.Builder(this)
        b.setSmallIcon(R.drawable.ic_widget_stat)
            .setContentTitle(if (silent) "KSUYU" else "KSUYU 挂件实时刷新")
            .setContentText(if (silent) "" else "划掉后台仍每 1 秒更新硬件与 root 状态 · 点此关闭")
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP)
            b.setVisibility(Notification.VISIBILITY_SECRET)
        if (!silent) b.addAction(Notification.Action.Builder(R.drawable.ic_widget_stat, "关闭实时刷新", stop).build())
        return b.build()
    }
}
