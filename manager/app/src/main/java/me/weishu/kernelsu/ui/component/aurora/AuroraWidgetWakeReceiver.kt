package me.weishu.kernelsu.ui.component.aurora

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 挂件实时刷新守护：开机 / 应用替换 / APPWIDGET 更新 / 60s 守护闹钟 /
 * 划掉最近任务后的精确闹钟 / 10s 看门狗都走这里。
 *
 * v43 关键修复（"只更新 10 秒就要手动刷新"）：
 * 之前服务被冻结后，守护广播在 goAsync 协程里跑完整采样，无 root 设备 su 尝试
 * 常常超过系统给的 ~10 秒窗口，广播被杀且没有下一次唤醒。现在：
 *  - ACTION_WATCHDOG 走 [AuroraDeviceMonitor.sampleLite]：只读 BatteryAPI / 直读 /
 *    已有 shellCache，毫秒级完成，绝不触碰慢 shell；
 *  - 每次广播无论成败都自排下一次看门狗，形成不会断的链；
 *  - 服务不在运行时排 setAlarmClock 豁免窗口把它拉回，恢复 1s 实时。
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
            action != ACTION_WATCH &&
            action != AuroraKeepAlive.ACTION_WATCHDOG
        ) return
        val app = context.applicationContext
        // 先无条件续上链条：即使下面任何一步抛异常，10s 后仍会被唤醒
        if (AuroraWidgetLiveService.isOn(app) || action == ACTION_START_FGS)
            AuroraKeepAlive.scheduleWatchdog(app)

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (!AuroraWidgetProvider.hasWidgets(app)) {
                    AuroraKeepAlive.cancelWatchdog(app)
                    return@launch
                }
                when (action) {
                    ACTION_START_FGS -> {
                        // 精确闹钟豁免窗口：可以安全启动前台服务
                        AuroraWidgetLiveService.markOn(app, true)
                        AuroraWidgetLiveService.startNow(app)
                    }
                    AuroraKeepAlive.ACTION_WATCHDOG -> {
                        // 死人开关触发：说明实时渲染已经断了（或前台服务没起来）
                        if (!AuroraWidgetLiveService.isRunning) {
                            AuroraWidgetLiveService.markOn(app, true)
                            AuroraWidgetLiveService.scheduleStart(app, 800L)
                        }
                    }
                    else -> {
                        if (!AuroraWidgetLiveService.isRunning) {
                            AuroraWidgetLiveService.markOn(app, true)
                            AuroraWidgetLiveService.scheduleStart(app, 1200L)
                        }
                    }
                }
                // 轻量采样 + 渲染一帧：保证挂件数值真的变化，而不是只重画旧帧
                val snap = AuroraDeviceMonitor.sampleLite()
                AuroraWidgetProvider.render(app, snap)
            } catch (_: Exception) {
                // 后台广播上下文读不到节点时保留上一帧
                runCatching { AuroraWidgetProvider.renderLatest(app) }
            } finally {
                // 无论成功失败都再续一次，链不会断
                if (AuroraWidgetLiveService.isOn(app)) AuroraKeepAlive.scheduleWatchdog(app)
                pending.finish()
            }
        }
    }
}
