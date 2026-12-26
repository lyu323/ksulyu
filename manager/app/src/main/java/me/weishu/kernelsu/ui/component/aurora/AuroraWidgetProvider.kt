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
 * KSUYU 应用挂件（桌面小组件 · OriginOS「原子组件」那样在桌面添加）。
 *
 * 只做只读 sysfs 采样与 RemoteViews 文本更新：
 *  - 默认：App 前台跟随 1s 采样每秒推送；退到后台 AlarmManager 60s 兜底；
 *  - 桌面「实时」按钮可开启前台服务 1s 更新，不受 App 前后台影响；
 *  - 点击卡片打开管理器，点击刷新立即采样并重新探测 root 状态；
 *  - 不申请额外权限、不联网、不修改任何系统节点。
 *
 * v40：全卡只有一处 root 状态行（修复重复 id 导致「正在检测」文本滞留），
 * 数值区改为固定行高紧凑布局（修复小尺寸格子裁切温度值）。
 */
class AuroraWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_REFRESH = "ksuyu.widget.refresh"
        private const val ALARM_INTERVAL = 60_000L

        private fun component(context: Context) =
            ComponentName(context.applicationContext, AuroraWidgetProvider::class.java)

        private fun refreshIntent(context: Context): PendingIntent =
            PendingIntent.getBroadcast(
                context.applicationContext, 7,
                Intent(context.applicationContext, AuroraWidgetProvider::class.java)
                    .setAction(ACTION_REFRESH),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

        private fun liveToggleIntent(context: Context): PendingIntent =
            PendingIntent.getService(
                context.applicationContext, 11,
                Intent(context.applicationContext, AuroraWidgetLiveService::class.java)
                    .setAction(AuroraWidgetLiveService.ACTION_TOGGLE),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

        /** 桌面长按 → 原子组件 / 小组件列表里出现「KSUYU 硬件监控」，点一下即可固定。 */
        fun requestPin(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
            val mgr = AppWidgetManager.getInstance(context.applicationContext)
            if (!mgr.isRequestPinAppWidgetSupported) return false
            return mgr.requestPinAppWidget(component(context), null, null)
        }

        /** App 前台采样推送：与采样同频（1s），不再节流，挂件数值跟手。 */
        fun push(context: Context, snap: HardwareSnapshot) {
            runCatching { render(context.applicationContext, snap) }
        }

        /** root 探测完成 / 桌面切换实时后，用最近一帧快照重绘，不重新采样。 */
        fun renderLatest(context: Context) {
            runCatching { render(context.applicationContext, AuroraDeviceMonitor.snapshot.value) }
        }

        /** 供实时服务 / 广播刷新 / 前台推送共用：从一份快照渲染整张挂件卡。 */
        fun render(context: Context, snap: HardwareSnapshot) {
            val rv = RemoteViews(context.packageName, R.layout.aurora_widget)
            rv.setTextViewText(R.id.w_cpu_freq, fmtFreq(snap.cpuFreqMhz))
            rv.setTextViewText(R.id.w_cpu_temp, fmtTemp(snap.cpuTempC))
            rv.setTextViewText(R.id.w_gpu_freq, fmtFreq(snap.gpuFreqMhz))
            rv.setTextViewText(R.id.w_batt_temp, fmtTemp(snap.batteryTempC))
            rv.setTextViewText(R.id.w_batt_power, fmtPower(snap.batteryPowerW))
            rv.setTextViewText(R.id.w_device_temp, fmtTemp(snap.deviceTempC))
            if (snap.updatedAt > 0L) {
                rv.setTextViewText(
                    R.id.w_time,
                    SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(snap.updatedAt)),
                )
            }
            val live = AuroraWidgetLiveService.isOn(context)
            rv.setTextViewText(R.id.w_status, when {
                live -> "● 实时"
                snap.charging -> "⚡ LIVE"
                else -> "● LIVE"
            })
            rv.setTextColor(R.id.w_status, if (live) 0xFF7FF0C6.toInt() else 0xFF8FE8D0.toInt())
            rv.setTextViewText(
                R.id.w_live,
                context.getString(if (live) R.string.aurora_widget_live_off_short
                                  else R.string.aurora_widget_live),
            )
            rv.setOnClickPendingIntent(R.id.w_live, liveToggleIntent(context))

            // 唯一 root 状态行：色点 + 本地化文案，跟随当前探测等级
            val level = AuroraWidgetRoot.info(context)
            val (text, color) = when (level) {
                AuroraWidgetRoot.Level.KSU ->
                    context.getString(R.string.aurora_widget_root_full) to 0xFF7FF0C6.toInt()
                AuroraWidgetRoot.Level.TEMP ->
                    context.getString(R.string.aurora_widget_root_temp) to 0xFFFFD08A.toInt()
                AuroraWidgetRoot.Level.NONE ->
                    context.getString(R.string.aurora_widget_root_none) to 0xFFFFB454.toInt()
                AuroraWidgetRoot.Level.PROBE ->
                    context.getString(R.string.aurora_widget_root_probe) to 0xFFA9C6D2.toInt()
            }
            rv.setTextViewText(R.id.w_root_state, text)
            rv.setTextColor(R.id.w_root_state, color)
            rv.setTextColor(R.id.w_root_dot, color)

            rv.setOnClickPendingIntent(
                R.id.w_root,
                PendingIntent.getActivity(
                    context, 8,
                    Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ),
            )
            rv.setOnClickPendingIntent(R.id.w_refresh, refreshIntent(context))
            AppWidgetManager.getInstance(context).updateAppWidget(component(context), rv)
        }

        /** 后台兜底：60s 一次不精确闹钟；实时服务开启时由服务接管。 */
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
            ACTION_REFRESH -> {
                AuroraWidgetRoot.invalidate()
                refreshAsync(context)
            }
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
