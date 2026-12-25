package me.weishu.kernelsu.ui.component.aurora

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.widget.RemoteViews
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.MainActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * KSUYU 应用挂件（桌面小组件 · 类似 OriginOS「原子组件」那样在桌面添加）。
 *
 * 只做只读 sysfs 采样与 RemoteViews 文本更新：
 *  - App 在前台时由 AuroraDeviceMonitor 每 5s 节流推送一次实时数值；
 *  - 退到后台由 AlarmManager 每 60s 兜底刷新，点击卡片也能立即刷新；
 *  - 不申请额外权限、不联网、不起后台服务、不修改任何系统节点。
 */
class AuroraWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_REFRESH = "ksuyu.widget.refresh"
        private const val ALARM_INTERVAL = 60_000L
        private const val PUSH_INTERVAL = 1_000L

        @Volatile private var lastPush = 0L

        private fun component(context: Context) =
            ComponentName(context.applicationContext, AuroraWidgetProvider::class.java)

        private fun refreshIntent(context: Context): PendingIntent =
            PendingIntent.getBroadcast(
                context.applicationContext, 7,
                Intent(context.applicationContext, AuroraWidgetProvider::class.java)
                    .setAction(ACTION_REFRESH),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

        /** 桌面长按 → 原子组件 / 小组件列表里出现「KSUYU 硬件监控」，点一下即可固定。 */
        fun requestPin(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
            val mgr = AppWidgetManager.getInstance(context.applicationContext)
            if (!mgr.isRequestPinAppWidgetSupported) return false
            return mgr.requestPinAppWidget(component(context), null, null)
        }

        /** App 前台采样时推送（与 1s 采样同频，挂件实时更新）。 */
        fun push(context: Context, snap: HardwareSnapshot) {
            val now = SystemClock.elapsedRealtime()
            if (now - lastPush < PUSH_INTERVAL) return
            lastPush = now
            runCatching { render(context.applicationContext, snap) }
        }

        private fun render(context: Context, snap: HardwareSnapshot) {
            val rv = RemoteViews(context.packageName, R.layout.aurora_widget)
            rv.setTextViewText(R.id.w_cpu_freq, fmtFreq(snap.cpuFreqMhz))
            rv.setTextViewText(R.id.w_cpu_temp, fmtTemp(snap.cpuTempC))
            rv.setTextViewText(R.id.w_gpu_freq, fmtFreq(snap.gpuFreqMhz))
            rv.setTextViewText(R.id.w_batt_temp, fmtTemp(snap.batteryTempC))
            rv.setTextViewText(R.id.w_batt_power, fmtPower(snap.batteryPowerW))
            rv.setTextViewText(R.id.w_device_temp, fmtTemp(snap.deviceTempC))
            rv.setTextViewText(
                R.id.w_time,
                SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(snap.updatedAt)),
            )
            rv.setTextViewText(
                R.id.w_status,
                if (snap.charging) "⚡ LIVE" else "● LIVE",
            )
            val (rootText, rootColor) = when (snap.rootLevel) {
                2 -> context.getString(R.string.aurora_widget_root_full) to 0xFF7FF0C6
                1 -> context.getString(R.string.aurora_widget_root_temp) to 0xFFFFC978
                else -> context.getString(R.string.aurora_widget_root_none) to 0xFFFF9AA8
            }
            rv.setTextViewText(R.id.w_root_state, rootText)
            rv.setTextColor(R.id.w_root_state, rootColor.toInt())
            // 整卡点击打开管理器
            rv.setOnClickPendingIntent(
                R.id.w_root,
                PendingIntent.getActivity(
                    context, 8,
                    Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ),
            )
            // 刷新按钮点击立即采样
            rv.setOnClickPendingIntent(R.id.w_refresh, refreshIntent(context))
            AppWidgetManager.getInstance(context).updateAppWidget(component(context), rv)
        }

        /** 后台兜底：60s 一次不精确闹钟（系统 inexact 下限）；前台由 push 提供 1s 实时数值。 */
        fun schedule(context: Context) {
            val am = context.applicationContext
                .getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            am.setInexactRepeating(
                AlarmManager.ELAPSED_REALTIME,
                SystemClock.elapsedRealtime() + ALARM_INTERVAL,
                ALARM_INTERVAL,
                refreshIntent(context),
            )
        }

        fun cancel(context: Context) {
            val am = context.applicationContext
                .getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            am.cancel(refreshIntent(context))
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        refreshAsync(context)
    }

    override fun onEnabled(context: Context) {
        schedule(context)
        refreshAsync(context)
    }

    override fun onDisabled(context: Context) {
        cancel(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_REFRESH -> refreshAsync(context)
            else -> super.onReceive(context, intent)
        }
    }

    /** 用 goAsync 在 IO 线程做一次只读采样，不阻塞广播主线程。 */
    private fun refreshAsync(context: Context) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val snap = AuroraDeviceMonitor.sampleOnce()
                render(context.applicationContext, snap)
            } catch (_: Exception) {
                // sysfs 读取失败时保留上一帧，不弹错、不重试风暴
            } finally {
                pending.finish()
            }
        }
    }
}
