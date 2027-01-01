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
    /**
     * slot 是内容装配键：首页按 slot 装卡片，不再按 list 下标硬塞。
     * v62 的真 bug 正是「root 版内容按下标装、无 root 分区表是另一套」，整体错位一位。
     */
    data class Section(
        val id: String,
        val slot: String,
        val title: String,
        val hint: String,
    )

    data class Blueprint(
        val sense: Sense,
        val gate: Gate,
        val directive: AuroraSchedulerV2.Directive,
        val style: AuroraUiV2.Scheme,
        val chrome: String,
        val headline: String,
        val nav: AuroraNavArch.Policy,
        val power: AuroraPowerArch.Mode,
        val wallpaper: String,
        val deck: String,
        val boot: String,
        val sections: List<Section>,
    ) {
        val trackLabel: String get() = directive.track.label
        val summary: String get() =
            "${sense.level} / ${gate.status} / ${directive.tier.label} / ${sections.size} 分区 / ${style.name}"

        /**
         * 副标题按语义段去重。v63 用整串 LinkedHashSet，
         * 「L3 · 内核态」与「内核态 · 可写」是两个不同串，两个「内核态」仍会同时出现
         * （v64 真机截图可复现）；这里拆成段再去重。
         */
        val statusLine: String get() {
            val parts = (sense.level.split(" · ") + gate.status.split(" · ") + ("档位 " + directive.tier.label))
            return parts.distinct().joinToString(" · ")
        }
    }

    /** root 后与无 root 是两套不同的分区蓝图，不是同一套改文案。 */
    private val ROOT_SECTIONS = listOf(
        Section("01", "hardware", "实时硬件", "引擎快照 · 温度 / 频率 / 功耗"),
        Section("02", "tools", "环境工具", "隐藏 / 路线 / 对照 / Profile / KPM"),
        Section("03", "kernel", "内核与直达", "LKM 矩阵 · 官方功能直达 · 驱动状态"),
        Section("04", "status", "核心状态", "工作模式 / 快捷操作 / 版本信息"),
        Section("05", "extras", "扩展与资源", "签名 / 内置模块 / 支持链接"),
    )
    /** 无 root：00 授权路径为专属块，01 起与内核态共用槽位，只换标题与提示。 */
    private val READ_ONLY_SECTIONS = listOf(
        Section("00", "authorize", "授权路径", "Shizuku / 无线调试 · 只读态不渲染写动作"),
        Section("01", "hardware", "实时硬件", "只读诊断 · 不写任何属性"),
        Section("02", "tools", "工具中心", "调试 / 外观 / 自查 / 路线"),
        Section("03", "kernel", "内核与直达", "官方功能直达 / LKM 清单 / 驱动状态"),
        Section("04", "status", "核心状态", "工作模式 / 版本信息"),
        Section("05", "extras", "资源与说明", "官方直达 / 签名 / 内置模块 / 支持链接"),
    )

    /** compact 时去掉最后的扩展分区，保证页头报的分区数与实际渲染数一致。 */
    fun assemble(
        s: Sense,
        dark: Boolean = true,
        tier: AuroraSchedulerV2.Tier? = null,
        compact: Boolean = false,
    ): Blueprint {
        val g = gate(s)
        val d = schedule(s, tier)
        val root = s.root
        val all = if (root) ROOT_SECTIONS else READ_ONLY_SECTIONS
        return Blueprint(
            sense = s,
            gate = g,
            directive = d,
            style = AuroraUiV2.forRoot(root, dark),
            chrome = if (root) "AURORA / 内核控制台" else "AURORA / 只读诊断台",
            headline = if (root) "内核控制台" else "只读诊断台",
            nav = AuroraNavArch.forRoot(root),
            power = AuroraPowerArch.current(),
            wallpaper = AuroraWallpaperArch.stateLine(dark),
            deck = "默认展开前 ${AuroraDeckArch.DEFAULT_OPEN} 个分区 / 共 ${(if (root) ROOT_SECTIONS else READ_ONLY_SECTIONS).size} 个",
            boot = AuroraBootArch.stateLine(),
            sections = if (compact) all.dropLast(1) else all,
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
        appendLine("Render：${b.chrome} / ${b.style.name} / ${b.sections.size} 分区（slot 驱动装配）")
        appendLine("Nav：${b.nav.summary}")
        appendLine("Power：${AuroraPowerArch.stateLine(b.power)}")
        appendLine("Wallpaper：${b.wallpaper}")
        appendLine("Deck：${b.deck}")
        appendLine("Boot：${b.boot}")
        b.sections.forEach { appendLine("  ${it.id} [${it.slot}] ${it.title} · ${it.hint}") }
        append(actSurface(b))
        appendLine("说明：Blueprint 真实驱动 AuroraV2Shell 分区骨架，不是纯说明文本")
    }
}
