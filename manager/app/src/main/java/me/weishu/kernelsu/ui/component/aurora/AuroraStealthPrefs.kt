package me.weishu.kernelsu.ui.component.aurora

import android.content.Context

/**
 * 后台隐藏与保活偏好：只影响实时服务的通知呈现与最近任务卡片，
 * 不改采样逻辑、不申请额外权限、不隐藏 App 图标或组件。
 *
 * - 静默通知：通知渠道切到 IMPORTANCE_MIN（无状态栏图标 / 无声音）、
 *   极简文案、锁屏不可见；前台服务通知本身仍由系统保留（Android 要求）。
 * - 隐藏最近任务：MainActivity 调用 AppTask.setExcludeFromRecents(true)，
 *   避免实时服务被「一键清后台」连带划掉；随时可关。
 */
object AuroraStealthPrefs {
    private const val PREFS = "settings"
    private const val KEY_SILENT = "aurora_stealth_silent"
    private const val KEY_RECENTS = "aurora_stealth_recents"

    fun silent(c: Context): Boolean = try {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_SILENT, false)
    } catch (_: Throwable) { false }

    fun hideRecents(c: Context): Boolean = try {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_RECENTS, false)
    } catch (_: Throwable) { false }

    fun setSilent(c: Context, on: Boolean) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_SILENT, on).apply()
        AuroraWidgetLiveService.refreshNotification(c)
    }

    fun setHideRecents(c: Context, on: Boolean) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_RECENTS, on).apply()
    }

    /** 首页展示的实时服务状态文案（进程内真实状态，进程被杀后自然回到「守护中」）。 */
    fun status(c: Context): String = when {
        AuroraWidgetLiveService.isRunning && AuroraWidgetLiveService.isOn(c) -> "实时服务运行中 · 1s 采样"
        AuroraWidgetLiveService.isOn(c) -> "实时服务守护中 · 等待系统拉起"
        else -> "实时服务已关闭 · 60s 兜底"
    }
}
