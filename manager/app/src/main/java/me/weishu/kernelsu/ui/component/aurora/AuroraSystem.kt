package me.weishu.kernelsu.ui.component.aurora

import android.content.Context

/**
 * v59 兼容门面：真正的底层系统架构已迁移到 [AuroraRuntime]（分层单一运行时容器）。
 *
 * 保留原有 API 只是为了让 v57/v58 时期的卡片无需改动即可继续工作；
 * 新代码请直接使用 AuroraRuntime。此处不持有任何状态，全部委托。
 */
object AuroraSystem {

    /** 能力快照统一由 Runtime 定义，避免两份 data class 漂移。 */
    fun capability(root: Boolean, shizuku: Boolean, adbSecure: Boolean): AuroraRuntime.Capability =
        AuroraRuntime.Capability(root, shizuku, adbSecure)

    object Gate {
        fun canWrite(c: AuroraRuntime.Capability): Boolean = AuroraRuntime.Gate.canWrite(c)
        fun reason(c: AuroraRuntime.Capability): String = AuroraRuntime.Gate.reason(c)
        fun statusText(c: AuroraRuntime.Capability): String = AuroraRuntime.Gate.statusText(c)
        fun statusOk(c: AuroraRuntime.Capability): Boolean = AuroraRuntime.Gate.statusOk(c)
    }

    suspend fun bootstrap() = AuroraRuntime.Lifecycle.bootstrap()

    fun bootstrapState(): String = AuroraRuntime.Lifecycle.state()

    /** 采样判定委托 Runtime.Cache / Runtime.Frames，缓存现在真正短路探测。 */
    object Sampling {
        fun shouldAssess(oldRoot: Boolean?, newRoot: Boolean, oldDevice: ChunqiuDevice?, newDevice: ChunqiuDevice): Boolean =
            oldRoot == null || oldDevice == null || oldRoot != newRoot || oldDevice != newDevice

        fun shouldDetect(oldKey: String?, newKey: String): Boolean =
            oldKey == null || oldKey != newKey || !AuroraRuntime.Cache.contains(newKey)

        fun detectKey(release: String, arch: String, totalAssets: Int): String =
            AuroraRuntime.Kernel.fingerprint(release, arch, totalAssets)

        fun cachedKey(): String? = AuroraRuntime.Cache.keys().firstOrNull { it.startsWith("kernel|") }

        fun markDetected(key: String) {
            if (!AuroraRuntime.Cache.contains(key)) AuroraRuntime.Cache.put(key, key)
        }

        fun cacheState(): String = AuroraRuntime.Cache.stats()
    }

    object Diagnostics {
        fun systemReport(c: AuroraRuntime.Capability): String = AuroraRuntime.Diagnostics.systemReport(c)

        suspend fun fullReport(context: Context, c: AuroraRuntime.Capability, device: ChunqiuDevice): String =
            AuroraRuntime.Diagnostics.fullReport(context, c, device)
    }

    /** 分层清单指向新架构，设计页与文档自动跟随。 */
    val LAYERS: List<Pair<String, String>> get() = AuroraRuntime.LAYERS
}
