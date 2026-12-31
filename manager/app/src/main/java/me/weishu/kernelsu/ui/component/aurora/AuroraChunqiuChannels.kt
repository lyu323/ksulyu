package me.weishu.kernelsu.ui.component.aurora

/**
 * 与配套词条模块 channels.tsv 同源的唯一数据源。
 * 文档明确未给出缩写表，释义由社区实测与行为观察整理，仅供定位参考，
 * 不冒充官方判据；本文件只存文本，不执行任何命令、不联网。
 */
object ChunqiuChannels {
    val ITEMS: List<Pair<String, String>> = listOf(
        "dir / pm" to "风险应用双通道；只压一条无效，目录名夹零宽字符会被归一化",
        "gpi / intent / receiver" to "包可见性 / Intent 查询类，HMA-OSS 黑名单主要拦截面",
        "cgroup / ppid / avc" to "异常进程聚类与审计日志泄露通道",
        "keystore / tee" to "证书链与密钥属性比对，误报与偶发命中较多",
        "dex2oat-flags" to "LSP / Xposed 类模块常改（Misc(a)）",
        "side-channel / soft-reboot" to "时序侧信道与热重启残留，先排除偶发",
    )

    fun text(): String = buildString {
        append("通道标记（文档未给缩写表，释义由社区实测整理，仅作定位参考）\n")
        ITEMS.forEach { (tag, note) -> append("  · ").append(tag).append(" — ").append(note).append('\n') }
    }
}
