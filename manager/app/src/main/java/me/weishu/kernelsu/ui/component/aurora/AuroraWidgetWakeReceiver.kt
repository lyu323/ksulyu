package me.weishu.kernelsu.ui.component.aurora

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 挂件实时刷新守护：开机 / 应用替换 / APPWIDGET 更新 / 60s 守护闹钟 /
 * 划掉最近任务后的精确闹钟都走这里。
 *
 * v42：后台广播**不直接** startForegroundService（Android 12+ 会拒绝），
 * 改为：普通守护广播只排 setAlarmClock 精确闹钟；
 * ACTION_START_FGS 正是该闹钟的豁免窗口，此时启动前台服务合法。
 * 每次广播都至少渲染一帧，服务没起来也不会让挂件停在旧数据。
 */
class AuroraWidgetWakeReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_START_FGS = "ksuyu.widget.startfgs"
        const val ACTION_WATCH = "ksuyu.widget.watch"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_LOCKED_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED &&
            action != AuroraWidgetProvider.ACTION_WAKE &&
            action != ACTION_START_FGS &&
            action != ACTION_WATCH
        ) return
        val app = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (action) {
                    ACTION_START_FGS -> {
                        // 精确闹钟豁免窗口：可以安全启动前台服务
                        if (AuroraWidgetProvider.hasWidgets(app)) {
                            AuroraWidgetLiveService.markOn(app, true)
                            AuroraWidgetLiveService.startNow(app)
                        }
                    }
                    else -> {
                        // 普通后台广播：先排豁免闹钟，再由闹钟窗口拉起服务
                        if (AuroraWidgetProvider.hasWidgets(app) &&
                            !AuroraWidgetLiveService.isRunning) {
                            AuroraWidgetLiveService.markOn(app, true)
                            AuroraWidgetLiveService.scheduleStart(app, 1200L)
                        }
                    }
                }
                val snap = AuroraDeviceMonitor.sampleOnce()
                AuroraWidgetProvider.render(app, snap)
            } catch (_: Exception) {
                // 后台广播上下文读不到节点时保留上一帧
            } finally {
                pending.finish()
            }
        }
    }
}
