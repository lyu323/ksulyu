package me.weishu.kernelsu.ui.component.aurora

/**
 * v62 新底层系统架构：管线式内核，取代 v59~v61 的「平铺 object 索引」。
 *
 * Sense → Gate → Schedule → Render → Act 五阶段单向流动，每阶段只接受上一阶段的
 * 不可变产物；不再让各卡各自读能力、各自判门控、各自决定刷新。
 *
 * 纯逻辑层：不持有 Context、不执行 shell、不联网、不启动协程、不引入新依赖。
 * 真实接入点：assemble() 产出的 Blueprint 直接驱动首页分区骨架（AuroraV2Shell），
 * 不是只写在报告里的说明文本。
 */
object AuroraCoreV2 {

    /** 阶段一 · 感知：把分散的能力信号收敛为一份不可变快照。 */
    data class Sense(
        val root: Boolean,
        val shizuku: Boolean,
        val adb: Boolean,
        val probed: Boolean,
    ) {
        val level: String get() = when {
            root -> "L3 · 内核态"
            shizuku && adb -> "L2 · 授权态"
            shizuku || adb -> "L1 · 受限态"
            else -> "L0 · 只读态"
        }
        val track: AuroraSchedulerV2.Track get() =
            if (root) AuroraSchedulerV2.Track.ROOT else AuroraSchedulerV2.Track.READ_ONLY
    }

    fun sense(state: AuroraRootState.Capability, adbSecure: Boolean): Sense =
        Sense(state.root, state.shizuku, adbSecure, state.probed)

    /** 阶段二 · 门控：一次判定，全页共用。 */
    data class Gate(
        val allowWrite: Boolean,
        val reason: String,
        val status: String,
    )

    fun gate(s: Sense): Gate = if (s.root) Gate(
        true,
        "内核态通道可用 · 写动作需二次确认",
        "内核态 · 可写",
    ) else Gate(
        false,
        "当前 ${s.level}，仅提供只读诊断与授权引导",
        "只读态 · 禁写",
    )

    /** 阶段三 · 调度：委托双轨性能调度架构。 */
    fun schedule(s: Sense, tier: AuroraSchedulerV2.Tier? = null) =
        AuroraSchedulerV2.resolve(s.track, tier)

    /** 阶段四 · 渲染：产出首页分区蓝图，真实决定 UI 骨架与顺序。 */
    data class Section(
        val id: String,
        val title: String,
        val hint: String,
    )

    data class Blueprint(
        val sense: Sense,
        val gate: Gate,
        val directive: AuroraSchedulerV2.Directive,
        val style: AuroraUiV2.Scheme,
        val chrome: String,
        val sections: List<Section>,
    ) {
        val trackLabel: String get() = directive.track.label
        val summary: String get() =
            "${sense.level} / ${gate.status} / ${directive.tier.label} / ${sections.size} 分区 / ${style.name}"
    }

    /** root 后与无 root 是两套不同的分区蓝图，不是同一套改文案。 */
    private val ROOT_SECTIONS = listOf(
        Section("01", "实时硬件", "引擎快照 · 温度 / 频率 / 功耗"),
        Section("02", "环境工具", "隐藏 / 路线 / 对照 / Profile / KPM"),
        Section("03", "内核与直达", "LKM 矩阵 · 官方功能直达 · 驱动状态"),
        Section("04", "核心状态", "工作模式 / 快捷操作 / 版本信息"),
        Section("05", "扩展与资源", "签名 / 内置模块 / 支持链接"),
    )
    private val READ_ONLY_SECTIONS = listOf(
        Section("01", "授权路径", "Shizuku / 无线调试 / 只读引导"),
        Section("02", "实时硬件", "只读诊断 · 不写任何属性"),
        Section("03", "工具中心", "调试 / 外观 / 自查 / 路线"),
        Section("04", "核心状态", "工作模式 / 版本信息"),
        Section("05", "资源与说明", "官方直达 / LKM 清单 / 支持链接"),
    )

    fun assemble(s: Sense, dark: Boolean = true, tier: AuroraSchedulerV2.Tier? = null): Blueprint {
        val g = gate(s)
        val d = schedule(s, tier)
        return Blueprint(
            sense = s,
            gate = g,
            directive = d,
            style = AuroraUiV2.forRoot(s.root, dark),
            chrome = if (s.root) "AURORA / 内核控制台" else "AURORA / 只读诊断台",
            sections = if (s.root) ROOT_SECTIONS else READ_ONLY_SECTIONS,
        )
    }

    /** 阶段五 · 执行：只描述允许的执行面，实际命令仍在各卡内二次确认后发出。 */
    fun actSurface(b: Blueprint): String = buildString {
        appendLine("执行面：${b.trackLabel}")
        appendLine("采样间隔 ${b.directive.intervalMs}ms · 并发 ${b.directive.maxConcurrent} · IO 预算 ${"%.2f".format(b.directive.ioBudgetMs)}ms")
        appendLine("写动作：${if (b.gate.allowWrite) "允许（需二次确认）" else "禁止"}")
        appendLine("通道：${b.directive.track.channel}")
    }

    fun report(b: Blueprint): String = buildString {
        appendLine("===== 新底层系统架构（v62 · 管线式）=====")
        appendLine("Sense → Gate → Schedule → Render → Act（单向，阶段产物不可变）")
        appendLine("Sense：${b.sense.level} · 已探测=${b.sense.probed} · 轨道 ${b.trackLabel}")
        appendLine("Gate：${b.gate.reason}")
        appendLine("Schedule：${b.directive.summary}")
        appendLine("Render：${b.chrome} / ${b.style.name} / ${b.sections.size} 分区")
        b.sections.forEach { appendLine("  ${it.id} ${it.title} · ${it.hint}") }
        append(actSurface(b))
        appendLine("说明：Blueprint 真实驱动 AuroraV2Shell 分区骨架，不是纯说明文本")
    }
}
