package me.weishu.kernelsu.ui.component.aurora

import android.content.Context

/**
 * v57 底层系统架构：能力快照 → 能力门控 → 启动引导 → 诊断聚合 四层单一入口。
 *
 * 以前能力判定（root / shizuku / adb）与"能否执行写动作"分散在 HubCard、
 * HideCard、AppProfileCard、KpmCard 各自的 when 分支里，启动刷新也被两处
 * LaunchedEffect 各调一次。这里收敛成不持有 Context、不执行 shell、不联网的
 * 纯值对象与同步逻辑层；UI 只负责取快照并展示，不再各自判能力。
 */
object AuroraSystem {

    /** 能力快照：全 App 共享的不可变值对象，取代散落的布尔 when 判定。 */
    data class Capability(
        val root: Boolean,
        val shizuku: Boolean,
        val adbSecure: Boolean,
    ) {
        val level: String get() = when {
            root -> "L3 · 内核 root"
            shizuku && adbSecure -> "L2 · Shizuku + adb"
            shizuku -> "L1 · Shizuku"
            adbSecure -> "L1 · adb"
            else -> "L0 · 只读"
        }
        val channel: String get() = when {
            root -> "ksud / 内核 supercall"
            shizuku -> "Shizuku binder"
            adbSecure -> "secure settings"
            else -> "无授权通道"
        }
    }

    /** 门控层：所有需要 root 的动作统一从这里取判定与文案。 */
    object Gate {
        fun canWrite(c: Capability): Boolean = c.root

        fun reason(c: Capability): String =
            if (c.root) "KSU 驱动工作中 · 写动作需用户二次确认"
            else "当前 ${c.level}（${c.channel}），仅提供只读诊断与配置引导"

        fun statusText(c: Capability): String = when {
            c.root -> "KSU 驱动工作中 · 单页渲染"
            c.shizuku && c.adbSecure -> "Shizuku / adb 已授权"
            c.shizuku -> "Shizuku 已授权"
            c.adbSecure -> "adb 已授权"
            else -> "Shizuku / adb 未授权"
        }

        fun statusOk(c: Capability): Boolean = c.root || c.shizuku || c.adbSecure
    }

    // ---------------- 启动层 ----------------

    @Volatile
    private var bootstrapped = false

    /**
     * 单次启动引导：能力刷新与授权监听在全进程只执行一次。
     * 以前 HubCard 与 HideCard 各跑一次 `AuroraRootState.refresh()`，
     * 且 `watchAuthorization()` 重复注册；这里用双检锁收敛。
     */
    suspend fun bootstrap() {
        val first = synchronized(this) {
            if (bootstrapped) false else {
                bootstrapped = true
                true
            }
        }
        if (!first) return
        AuroraRootState.refresh()
        AuroraRootState.watchAuthorization()
    }

    /** 仅供设计页自检展示，不暴露重置能力。 */
    fun bootstrapState(): String = if (bootstrapped) "已完成（单次门控）" else "待执行"

    /** 采样调度：纯判定 + 内核探测缓存，避免多渠道重复起完整探测。 */
    object Sampling {
        /** 词条评估是否需要重算：设备类型或能力变化时必算。 */
        fun shouldAssess(oldRoot: Boolean?, newRoot: Boolean, oldDevice: ChunqiuDevice?, newDevice: ChunqiuDevice): Boolean =
            oldRoot == null || oldDevice == null || oldRoot != newRoot || oldDevice != newDevice

        /** 内核探测是否需要重跑：uname -r / 架构 / 资产清单变化时必算。 */
        fun shouldDetect(oldKey: String?, newKey: String): Boolean = oldKey == null || oldKey != newKey

        @Volatile
        private var detectKey: String? = null

        /** 同一内核指纹只跑一次 assets 枚举；不持有 Context，不缓存 Context。 */
        fun detectKey(release: String, arch: String, totalAssets: Int): String = "$release|$arch|$totalAssets"

        fun cachedKey(): String? = detectKey

        fun markDetected(key: String) { detectKey = key }

        fun cacheState(): String = detectKey?.let { "已缓存 $it" } ?: "未缓存"
    }

    // ---------------- 诊断层 ----------------

    object Diagnostics {
        /** 同步系统报告：能力 / 门控 / 启动 / 架构，一处生成，复制即自包含。 */
        fun systemReport(c: Capability): String = buildString {
            appendLine("KSUYU · 底层系统架构诊断（v57）")
            appendLine("能力层：${c.level} · 通道 ${c.channel}")
            appendLine("门控层：${Gate.reason(c)} · 可写=${Gate.canWrite(c)}")
            appendLine("启动层：${bootstrapState()}")
            appendLine("采样层：设备类型 / 能力变化触发重算；内核指纹缓存 ${Sampling.cacheState()}")
            appendLine("诊断层：能力 → 词条评估 → 内核矩阵 → 通道释义 → 架构摘要 一次聚合")
            appendLine()
            append(AuroraHubSpec.summary(c.root))
            appendLine()
            append(AuroraKernelArch.report())
            appendLine()
            append(ChunqiuChannels.text())
            appendLine(ChunqiuGuide.SAFETY)
            appendLine(ChunqiuGuide.DISCLAIMER)
            appendLine("文档：${ChunqiuGuide.DOC_URL}")
        }

        /**
         * 完整诊断：在 IO 线程做一次只读词条评估后，与系统报告合并。
         * 只在用户主动点击「复制完整系统诊断」时调用，不参与重组。
         */
        suspend fun fullReport(context: Context, c: Capability, device: ChunqiuDevice): String = buildString {
            append(systemReport(c))
            appendLine()
            appendLine("===== 本地只读词条评估 · ${device.label} =====")
            val r = AuroraChunqiuEngine.assess(context, device, c.root)
            appendLine("命中 ${r.hits} · 疑似 ${r.suspects} · 需复验 ${r.unknown} · 信号 ${r.signals.size} 组")
            appendLine(AuroraChunqiuEngine.buildReport(r))
            appendLine()
            append("===== 内核本机探测 =====\n")
            append(AuroraKernelArch.fullReport(context).substringAfter("===== 本机只读探测 =====").trim())
        }
    }

    /** 分层清单：设计页展示用，避免把架构说明硬编码在 Composable 里。 */
    val LAYERS: List<Pair<String, String>> = listOf(
        "能力层" to "AuroraSystem.Capability 不可变快照（L0~L3）",
        "门控层" to "AuroraSystem.Gate 统一写动作判定与状态文案",
        "启动层" to "bootstrap() 双检锁单次刷新授权链",
        "采样层" to "Sampling 纯判定 + 内核指纹缓存 + 引擎 IO 线程只读探测",
        "内核层" to "AuroraKernelArch 双模式 / ${AuroraLkmLocal.KMI_TABLE.size} KMI / ${AuroraKernelArch.ASSETS.size} 资产 / 授信链",
        "诊断层" to "Diagnostics 一份报告聚合能力/词条/通道/架构",
        "UI 层" to "AuroraTokens / AuroraSection / AuroraHubSpec",
    )
}
