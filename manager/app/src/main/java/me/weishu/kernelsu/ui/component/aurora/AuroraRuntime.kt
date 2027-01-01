package me.weishu.kernelsu.ui.component.aurora

import android.content.Context
import java.util.concurrent.ConcurrentHashMap
import kotlin.collections.ArrayDeque

/**
 * v59 新底层系统架构：单一运行时容器。
 *
 * 取代 v57/v58 里"能力 / 门控 / 启动 / 采样 / 内核 / 诊断"六个平铺 object，
 * 收敛为一个 Runtime，内含七层；所有层都是纯值对象或同步逻辑，
 * 不持有 Context、不执行 shell、不联网、不引入新依赖。
 *
 * UI 只通过 Runtime 取快照与报告；AuroraSystem 保留为兼容门面（委托到此处）。
 */
object AuroraRuntime {

    // ---------------- 1. 能力层 ----------------

    /** 全 App 共享的不可变能力快照（L0 只读 ~ L3 内核 root）。 */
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

    // ---------------- 2. 门控层 ----------------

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

    // ---------------- 3. 生命周期层 ----------------

    object Lifecycle {
        @Volatile private var bootstrapped = false
        @Volatile private var attempts = 0
        @Volatile private var lastFailure: String? = null

        /**
         * 单次启动引导。v57 把标志在 refresh 之前就置 true，若调用抛异常则
         * 永远不会重试；这里失败复位标志并记录原因，下次进入组合可再试一次。
         */
        suspend fun bootstrap() {
            val first = synchronized(this) {
                if (bootstrapped) false else {
                    bootstrapped = true
                    attempts++
                    true
                }
            }
            if (!first) return
            try {
                AuroraRootState.refresh()
                AuroraRootState.watchAuthorization()
                lastFailure = null
            } catch (t: Throwable) {
                lastFailure = t.javaClass.simpleName ?: "unknown"
                synchronized(this) { bootstrapped = false }
            }
        }

        fun state(): String = when {
            bootstrapped -> "已就绪（单次门控 · 尝试 $attempts 次）"
            lastFailure != null -> "上次失败：$lastFailure（可重试）"
            else -> "待执行"
        }
        fun attempts(): Int = attempts
    }

    // ---------------- 4. 帧调度层 ----------------

    object Frames {
        private val records = ArrayDeque<AuroraFrameArch.FrameRecord>()
        private const val MAX_RECORDS = 32

        /** 只记数值，不做探测；有界队列避免长会话无限增长。 */
        @Synchronized
        fun record(label: String, startNs: Long, endNs: Long) {
            records.addLast(AuroraFrameArch.FrameRecord(label, startNs, endNs))
            while (records.size > MAX_RECORDS) records.removeFirst()
        }

        @Synchronized
        fun snapshot(): List<AuroraFrameArch.FrameRecord> = records.toList()

        @Synchronized
        fun stats(): String {
            if (records.isEmpty()) return "暂无观测"
            val avg = records.map { it.costMs }.average()
            val over = records.count { !it.withinBudget }
            return "观测 ${records.size} 次 · 均值 ${"%.2f".format(avg)}ms · 超预算 $over 次"
        }
    }

    // ---------------- 5. 缓存层 ----------------

    /**
     * 带 key 的只读值缓存。v58 的 Sampling 只有"展示用"的 key，
     * 并未真正短路探测；这里命中即复用值对象，让缓存成为一等公民。
     * 只缓存不可变值对象（Detect / String / 报告文本），绝不缓存 Context。
     */
    object Cache {
        private val map = ConcurrentHashMap<String, Any>()
        @Volatile private var hits = 0
        @Volatile private var misses = 0

        @Suppress("UNCHECKED_CAST")
        fun <T : Any> getOrPut(key: String, producer: () -> T): T {
            val v = map[key]
            if (v != null) { hits++; return v as T }
            misses++
            val created = producer()
            map[key] = created
            return created
        }

        fun peek(key: String): Any? = map[key]
        fun put(key: String, value: Any) { map[key] = value }
        fun contains(key: String): Boolean = map.containsKey(key)
        fun keys(): List<String> = map.keys.toList().sorted()
        fun stats(): String = "命中 $hits / 未命中 $misses · 条目 ${map.size}"
        fun clear() { map.clear() }
    }

    // ---------------- 6. 内核层 ----------------

    /** 内核矩阵与授信链仍由 AuroraKernelArch 提供，Runtime 只做索引与缓存键。 */
    object Kernel {
        fun fingerprint(release: String, arch: String, totalAssets: Int): String =
            "kernel|$release|$arch|$totalAssets"
        fun summary(): String =
            "${AuroraKernelArch.Mode.values().size} 路径 · ${AuroraLkmLocal.KMI_TABLE.size} KMI · ${AuroraKernelArch.ASSETS.size} 资产"
    }

    // ---------------- 7. 诊断层 ----------------

    object Diagnostics {
        /** 同步系统报告：七层 + UI 架构 + 流畅度架构 + 内核矩阵，一次聚合。 */
        fun systemReport(c: Capability): String = buildString {
            appendLine("KSUYU · 系统架构诊断（v59）")
            appendLine("运行时：AuroraRuntime（七层单一入口）")
            appendLine("能力层：${c.level} · 通道 ${c.channel}")
            appendLine("门控层：${Gate.reason(c)} · 可写=${Gate.canWrite(c)}")
            appendLine("生命周期层：${Lifecycle.state()}")
            appendLine("帧调度层：${Frames.stats()}")
            appendLine("缓存层：${Cache.stats()} · 键 ${Cache.keys().joinToString().ifEmpty { "（空）" }}")
            appendLine("内核层：${Kernel.summary()}")
            appendLine("诊断层：能力 → 词条 → 内核 → 流畅度 → 通道 → 架构 一次聚合")
            appendLine()
            append(AuroraFrameArch.report(Frames.snapshot()))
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

        /** 完整诊断：一次内核探测 + 一次词条评估，复用同一缓存键，不重复 IO。 */
        suspend fun fullReport(context: Context, c: Capability, device: ChunqiuDevice): String = buildString {
            append(systemReport(c))
            appendLine()
            appendLine("===== 本地只读词条评估 · ${device.label} =====")
            val r = AuroraChunqiuEngine.assess(context, device, c.root)
            appendLine("命中 ${r.hits} · 疑似 ${r.suspects} · 需复验 ${r.unknown} · 信号 ${r.signals.size} 组")
            appendLine(AuroraChunqiuEngine.buildReport(r))
            appendLine()
            append("===== 内核本机探测 =====\n")
            append(AuroraKernelArch.localReport(context))
        }
    }

    /** 分层清单：设计页与文档共用，避免说明文本硬编码在 Composable 里。 */
    val LAYERS: List<Pair<String, String>> = listOf(
        "能力层" to "Runtime.Capability 不可变快照（L0~L3）",
        "门控层" to "Runtime.Gate 统一写动作判定与状态文案",
        "生命周期层" to "Runtime.Lifecycle 单次引导（失败可重试）",
        "帧调度层" to "Runtime.Frames + AuroraFrameArch 帧预算 / 重组抑制 / IO 合并",
        "缓存层" to "Runtime.Cache 键控只读值对象，命中即复用（含命中统计）",
        "内核层" to "AuroraKernelArch 双模式 / ${AuroraLkmLocal.KMI_TABLE.size} KMI / ${AuroraKernelArch.ASSETS.size} 资产",
        "诊断层" to "Runtime.Diagnostics 一份报告聚合七层 + UI + 流畅度",
        "UI 层" to "AuroraTokens / AuroraSection / AuroraHubSpec / AuroraRenderPolicy",
    )
}
