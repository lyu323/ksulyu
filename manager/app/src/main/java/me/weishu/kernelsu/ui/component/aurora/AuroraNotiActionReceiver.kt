package me.weishu.kernelsu.ui.component.aurora

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** 通知栏配对助手的三个动作：复制授权命令 / 重新采样。 */
class AuroraNotiActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        AuroraWirelessAdb.notificationReceiverAction(intent, context)
    }
}
