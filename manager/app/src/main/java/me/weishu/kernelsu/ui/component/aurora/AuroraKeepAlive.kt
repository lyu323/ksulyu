package me.weishu.kernelsu.ui.component.aurora

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings

/**
 * 后台自动运行「死人开关」（dead-man switch）。
 *
 * 问题根因：vivo / OriginOS 把前台服务冻结后，守护广播的 goAsync 协程会在
 * 系统给的 ~10 秒窗口外被杀，链路只剩"用户手动点刷新"。
 *
 * 方案：
 *  - 每次成功渲染都调用 [markRendered] 并把 [scheduleWatchdog] 续期到 10s 后；
 *    只要还在 1s 实时渲染，看门狗永远不会被触发，不产生额外唤醒。
 *  - 一旦渲染中断（服务被冻结、划卡、进程被回收），10s 后看门狗必触发：
 *    用轻量采样补一帧 + 排精确闹钟豁免窗口把前台服务拉回 + 自排下一次。
 *  - 用 setExactAndAllowWhileIdle 而非 setAlarmClock 做看门狗，
 *    不产生状态栏闹钟图标；只有 FGS 启动才用 setAlarmClock 拿豁免窗口。
 *
 * 只做只读采样与 RemoteViews 更新，不改系统属性、不申请 root、不联网。
 */
object AuroraKeepAlive {
    private const val WATCHDOG_MS = 10_000L
    private const val REQ_WATCHDOG = 21

    const val ACTION_WATCHDOG = "ksuyu.widget.watchdog"

    /** 最近一次成功渲染时间（进程内即可：进程被杀后看门狗正是要发现这件事）。 */
    @Volatile private var lastRenderAt = 0L

    fun markRendered() { lastRenderAt = SystemClock.elapsedRealtime() }

    /** 渲染停滞判定：超过 4 秒没帧就认为实时链路被打断。 */
    fun isStalled(): Boolean =
        SystemClock.elapsedRealtime() - lastRenderAt > 4_000L

    fun sinceLastRenderMs(): Long =
        if (lastRenderAt == 0L) -1L else SystemClock.elapsedRealtime() - lastRenderAt

    private fun watchdogIntent(c: Context): PendingIntent =
        PendingIntent.getBroadcast(
            c.applicationContext, REQ_WATCHDOG,
            Intent(c.applicationContext, AuroraWidgetWakeReceiver::class.java)
                .setAction(ACTION_WATCHDOG),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    /** 续期看门狗：每次渲染都调用，FLAG_UPDATE_CURRENT 复用同一个 PendingIntent。 */
    fun scheduleWatchdog(c: Context, delayMs: Long = WATCHDOG_MS) {
        try {
            val am = c.applicationContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
                ?: return
            val pi = watchdogIntent(c)
            val at = SystemClock.elapsedRealtime() + delayMs
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, pi)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                am.setExact(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, pi)
            } else {
                am.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, pi)
            }
        } catch (_: Throwable) { }
    }

    fun cancelWatchdog(c: Context) {
        try {
            val am = c.applicationContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
                ?: return
            am.cancel(watchdogIntent(c))
        } catch (_: Throwable) { }
    }

    /** 首页展示的保活状态，直接反映"是不是还在自动跑"。 */
    fun status(c: Context): String = when {
        AuroraWidgetLiveService.isRunning && AuroraWidgetLiveService.isOn(c) && !isStalled() ->
            "自动运行中 · 1s 实时 · 看门狗 10s 守护"
        AuroraWidgetLiveService.isRunning && AuroraWidgetLiveService.isOn(c) ->
            "渲染停滞 · 看门狗即将补帧并拉回服务"
        AuroraWidgetLiveService.isOn(c) -> "守护中 · 精确闹钟正在拉起服务"
        else -> "已关闭 · 仅挂件系统更新"
    }

    /** 电池优化白名单（零权限，系统设置页）。 */
    fun openBatteryOptimization(c: Context): Boolean = startAny(c, listOf(
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + c.packageName)),
    ))

    /** Android 12+ 精确闹钟权限页：看门狗与 FGS 豁免窗口都依赖它。 */
    fun openExactAlarm(c: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
        return startAny(c, listOf(
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                Uri.parse("package:" + c.packageName)),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + c.packageName)),
        ))
    }

    /** 精确闹钟是否已可用（USED_EXACT_ALARM 自动授予，SCHEDULE_EXACT_ALARM 用户可关）。 */
    fun exactAlarmReady(c: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return try {
            val am = c.getSystemService(AlarmManager::class.java)
            am?.canScheduleExactAlarms() != false
        } catch (_: Throwable) { false }
    }

    /**
     * 厂商「自启动 / 关联启动 / 后台高耗电」管理页。
     * vivo / iQOO / OriginOS 组件名各版本不同，逐个尝试，全部失败回退应用详情。
     * 不反射、不调用隐藏 API，只用显式 Intent 打开系统已导出的设置页。
     */
    fun openAutoStart(c: Context): Boolean {
        val candidates = listOf(
            ComponentName("com.iqoo.powersaving", "com.iqoo.powersaving.PowerSavingManagerActivity"),
            ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartActivityManagerActivity"),
            ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.PurviewTabActivity"),
            ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.MainActivity"),
            ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
            ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
            ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
        )
        val intents = candidates.map { Intent(Intent.ACTION_MAIN).setComponent(it) } +
            listOf(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + c.packageName)))
        return startAny(c, intents)
    }

    private fun startAny(c: Context, intents: List<Intent>): Boolean {
        for (i in intents) {
            try {
                val intent = i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (intent.resolveActivity(c.packageManager) == null) continue
                c.startActivity(intent)
                return true
            } catch (_: Throwable) { }
        }
        return false
    }
}
