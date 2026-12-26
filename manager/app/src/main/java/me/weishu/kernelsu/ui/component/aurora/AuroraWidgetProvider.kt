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
 * v41 行为：
 *  - 添加挂件即自动开启 1s 前台服务实时刷新，划掉最近任务后由守护闹钟拉回；
 *  - 采样与挂件渲染共用「最近一帧」，后台/广播上下文不再出现空快照覆盖数值；
 *  - 显示 3 行数值 + 负载/运行/核数 + 采样通道 + root 三态；
 *  - 只做只读采样与 RemoteViews 文本更新，不联网、不写系统节点。
 */
class AuroraWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_REFRESH = "ksuyu.widget.refresh"
        const val ACTION_WAKE = AuroraWidgetWakeReceiver.ACTION_WATCH
        private const val ALARM_INTERVAL = 60_000L

        /** 最近一次成功渲染的采样帧：root 探测完成 / 桌面切换按钮重绘时复用，绝不退化成空快照。 */
        @Volatile private var lastSnap: HardwareSnapshot? = null

        private fun component(context: Context) =
            ComponentName(context.applicationContext, AuroraWidgetProvider::class.java)

        private fun refreshIntent(context: Context): PendingIntent =
            PendingIntent.getBroadcast(
                context.applicationContext, 7,
                Intent(context.applicationContext, AuroraWidgetProvider::class.java)
                    .setAction(ACTION_REFRESH),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

        private fun wakeIntent(context: Context): PendingIntent =
            PendingIntent.getBroadcast(
                context.applicationContext, 12,
                Intent(context.applicationContext, AuroraWidgetWakeReceiver::class.java)
                    .setAction(AuroraWidgetWakeReceiver.ACTION_WATCH),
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

        /** 是否还有挂件实例：没有就不启动服务，避免无谓常驻通知。 */
        fun hasWidgets(context: Context): Boolean = runCatching {
            AppWidgetManager.getInstance(context.applicationContext)
                .getAppWidgetIds(component(context)).isNotEmpty()
        }.getOrDefault(false)

        /**
         * 自动开启实时：写偏好 + 尝试直接启动（前台/豁免窗口会成功），
         * 失败则排 setAlarmClock 精确闹钟，由闹钟豁免窗口补启动。
         * 这是「不用手动点实时、划掉后台也能自己回来」的核心。
         */
        fun ensureLive(context: Context): Boolean {
            if (!hasWidgets(context)) return false
            val app = context.applicationContext
            AuroraWidgetLiveService.markOn(app, true)
            AuroraKeepAlive.scheduleWatchdog(app)
            if (AuroraWidgetLiveService.isRunning) return true
            val ok = AuroraWidgetLiveService.startNow(app)
            if (!ok) AuroraWidgetLiveService.scheduleStart(app, 1200L)
            return ok
        }

        /** App 前台采样推送：与采样同频（1s），不再节流，挂件数值跟手。 */
        fun push(context: Context, snap: HardwareSnapshot) {
            runCatching { render(context.applicationContext, snap) }
        }

        /** root 探测完成 / 桌面切换实时后，用最近一帧快照重绘，不重新采样、不覆盖成「—」。 */
        fun renderLatest(context: Context) {
            runCatching {
                val snap = lastSnap ?: AuroraDeviceMonitor.snapshot.value
                render(context.applicationContext, snap)
            }
        }

        /** 供实时服务 / 广播刷新 / 前台推送共用：从一份快照渲染整张挂件卡。 */
        fun render(context: Context, snap: HardwareSnapshot) {
            lastSnap = snap
            // 死人开关续期：只要还在渲染，10s 看门狗永不触发
            AuroraKeepAlive.markRendered()
            if (AuroraWidgetLiveService.isOn(context)) AuroraKeepAlive.scheduleWatchdog(context)
            val rv = RemoteViews(context.packageName, R.layout.aurora_widget)
            // 数值区：3 行 × 3 列
            rv.setTextViewText(R.id.w_cpu_freq, fmtFreq(snap.cpuFreqMhz))
            rv.setTextViewText(R.id.w_gpu_freq, fmtFreq(snap.gpuFreqMhz))
            rv.setTextViewText(R.id.w_batt_power, fmtPower(snap.batteryPowerW))
            rv.setTextViewText(R.id.w_cpu_temp, fmtTemp(snap.cpuTempC))
            rv.setTextViewText(R.id.w_gpu_temp, fmtTemp(snap.gpuTempC))
            rv.setTextViewText(R.id.w_batt_temp, fmtTemp(snap.batteryTempC))
            rv.setTextViewText(R.id.w_device_temp, fmtTemp(snap.deviceTempC))
            rv.setTextViewText(R.id.w_mem, if (snap.memAvailMb != null) {
                String.format(Locale.US, "%.1fG", snap.memAvailMb / 1024f)
            } else "—")
            rv.setTextViewText(R.id.w_batt_pct, if (snap.batteryPct != null) {
                String.format(Locale.US, "%.0f%%%s", snap.batteryPct, if (snap.charging) " ⚡" else "")
            } else "—")
            // 更多指标行
            rv.setTextViewText(R.id.w_load, context.getString(R.string.aurora_widget_load_fmt,
                if (snap.load1 != null) String.format(Locale.US, "%.2f", snap.load1) else "—"))
            rv.setTextViewText(R.id.w_uptime, context.getString(R.string.aurora_widget_uptime_fmt,
                String.format(Locale.US, "%.1fh", snap.uptimeH)))
            rv.setTextViewText(R.id.w_cores, context.getString(R.string.aurora_widget_cores_fmt,
                if (snap.coreFreqsMhz.isNotEmpty()) "${snap.coreFreqsMhz.size}" else "—"))
            val ch = snap.channel.ifBlank { "BatteryAPI/直读" }
            val gpu = if (snap.gpuSource.isNotBlank() && snap.gpuSource != "—")
                " · GPU ${snap.gpuSource}" else ""
            rv.setTextViewText(R.id.w_channel, context.getString(R.string.aurora_widget_channel_fmt, ch) + gpu)
            if (snap.updatedAt > 0L) {
                rv.setTextViewText(
                    R.id.w_time,
                    SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(snap.updatedAt)),
                )
            }
            val live = AuroraWidgetLiveService.isOn(context)
            val running = live && AuroraWidgetLiveService.isRunning
            rv.setTextViewText(R.id.w_status, when {
                running -> "● 实时"
                live -> "● 守护"
                snap.charging -> "⚡ LIVE"
                else -> "● LIVE"
            })
            rv.setTextColor(R.id.w_status,
                if (running) 0xFF7FF0C6.toInt()
                else if (live) 0xFFFFD08A.toInt() else 0xFF8FE8D0.toInt())
            rv.setTextViewText(
                R.id.w_live,
                context.getString(if (live) R.string.aurora_widget_live_off_short
                                  else R.string.aurora_widget_live),
            )
            rv.setOnClickPendingIntent(R.id.w_live, liveToggleIntent(context))

            // 唯一 root 状态行：直接采纳采样帧的 rootLevel，后台渲染不再额外起 su
            val level = when (snap.rootLevel) {
                2 -> AuroraWidgetRoot.Level.KSU
                1 -> AuroraWidgetRoot.Level.TEMP
                else -> AuroraWidgetRoot.Level.NONE
            }
            AuroraWidgetRoot.adopt(level)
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

        /** 60s 守护闹钟：唤醒接收器检查服务存活并触发一次刷新，被系统冻结也能慢慢拉回。 */
        fun schedule(context: Context) {
            val am = context.applicationContext
                .getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            am.setInexactRepeating(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                SystemClock.elapsedRealtime() + ALARM_INTERVAL,
                ALARM_INTERVAL,
                wakeIntent(context),
            )
            // 主守护改成 10s 精确闹钟链；60s 闹钟仅作双保险
            AuroraKeepAlive.scheduleWatchdog(context)
        }

        /** 划掉最近任务时由服务排一次 3s 短闹钟，尽快把实时刷新拉回。 */
        fun scheduleQuickWake(context: Context) {
            val am = context.applicationContext
                .getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            try {
                val pi = wakeIntent(context)
                am.setAlarmClock(
                    AlarmManager.AlarmClockInfo(System.currentTimeMillis() + 3_000L, pi), pi)
            } catch (_: Throwable) {
                am.set(AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    SystemClock.elapsedRealtime() + 3_000L, wakeIntent(context))
            }
        }

        fun cancel(context: Context) {
            val am = context.applicationContext
                .getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            am.cancel(wakeIntent(context))
            AuroraKeepAlive.cancelWatchdog(context)
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        ensureLive(context)
        refreshAsync(context)
    }

    override fun onEnabled(context: Context) {
        schedule(context)
        ensureLive(context)
        refreshAsync(context)
    }

    override fun onDisabled(context: Context) {
        cancel(context)
        AuroraKeepAlive.cancelWatchdog(context)
        AuroraWidgetLiveService.setOn(context.applicationContext, false)
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_REFRESH -> {
                if (AuroraWidgetLiveService.isOn(context)) AuroraKeepAlive.scheduleWatchdog(context)
                refreshAsync(context)
            }
            ACTION_WAKE -> {
                ensureLive(context)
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
