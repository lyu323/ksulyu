package me.weishu.kernelsu.ui.component.aurora

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 挂件实时刷新守护：开机 / 应用替换 / 60s 守护闹钟 / 划掉最近任务后的短闹钟都走这里。
 *
 * 只做两件只读的事：尽力拉起 1s 前台服务，并立即渲染一帧；
 * Android 12+ 禁止从后台广播启动 FGS 时 ensureLive 会返回 false，
 * 此时至少这一帧的刷新已经完成，下一次闹钟继续尝试，不会留常驻轮询。
 */
class AuroraWidgetWakeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_LOCKED_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED &&
            action != AuroraWidgetProvider.ACTION_WAKE
        ) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                AuroraWidgetProvider.ensureLive(context.applicationContext)
                val snap = AuroraDeviceMonitor.sampleOnce()
                AuroraWidgetProvider.render(context.applicationContext, snap)
            } catch (_: Exception) {
                // 后台广播上下文读不到节点时保留上一帧
            } finally {
                pending.finish()
            }
        }
    }
}
