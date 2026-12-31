package me.weishu.kernelsu.ui.component.aurora

/**
 * 春秋检测器（4.6.6 / 79）检测项词条库 · 离线内置。
 *
 * 依据公开文档 《春秋检测项解决方案（跟进最新版本）中文版》整理：
 * https://mingzun09.github.io/Chunqiu-Detector-Problem-solution/#/language/answer_zh
 *
 * 用途约束（与原文档声明一致）：仅面向 Android 技术爱好者，用于**技术学习、
 * 环境研究与自查定位**。严禁用于绕过应用反作弊、规避风控机制、游戏作弊等
 * 违法违规场景。词条中的「解决办法」是社区实测记录，仅作定位参考，
 * 不保证生效，也不代表对任何检测结果的绝对判定。
 *
 * 本文件只存文本，不执行任何命令、不联网、不读写系统分区。
 */
object ChunqiuCategory {
    const val PROP = 1
    const val MOUNT = 2
    const val PROC = 3
    const val KERNEL = 4
    const val MEMORY = 5
    const val SELINUX = 6
    const val TEE = 7
    const val PACKAGE = 8
    const val TIMING = 9
    const val LOCAL = 10
    const val EXTRA = 11

    val NAMES = listOf(
        "属性/构建信息", "挂载视图", "进程/命名空间", "内核接口与反调试",
        "二进制/内存映射", "SELinux/AVC", "Keystore/TEE", "包管理/可见性",
        "时序/侧信道", "本地服务/终端", "附：未归类",
    )
    val IDS = listOf(PROP, MOUNT, PROC, KERNEL, MEMORY, SELINUX, TEE, PACKAGE, TIMING, LOCAL, EXTRA)
}

/** 设备类型：原文档「用语说明」首次规范化整理的四类术语。 */
enum class ChunqiuDevice(val label: String, val desc: String) {
    REAL_UNLOCK("真解锁", "ABL 解锁标志真实置位，状态如实反映在底层属性与 KeyMint 凭据中"),
    FAKE_RELOCK("假回锁", "启动链早期植入 payload 改写内存中的解锁状态，对外呈现 locked & green"),
    NO_UNLOCK("免解", "ABL 保持锁定，靠用户空间提权漏洞取得 root，通常不持久"),
    SELF_SIGNED("自签", "启动链信任的签名密钥可被第三方复现，可自行签名篡改镜像"),
}

/** 一条检测项词条。probe 是本地只读自查使用的信号 key（逗号分隔，可为空=需检测器复验）。 */
data class ChunqiuEntry(
    val id: String,
    val title: String,
    val category: Int,
    val detect: String,
    val fix: String,
    val related: String = "",
    val probe: String = "",
    val device: String = "",
)

/** 文档「最小完美隐藏环境构建指南」与「模块正确配置」的离线索引。 */
object ChunqiuGuide {
    const val DOC_URL = "https://mingzun09.github.io/Chunqiu-Detector-Problem-solution/#/language/answer_zh"
    const val DOC_REPO = "https://github.com/mingzun09/Chunqiu-Detector-Problem-solution"
    const val VERSION = "4.6.6（79） · 更新 2026-12-12"

    /** 最小完美隐藏环境：按设备类型给出层组合（文档序章）。 */
    fun minimalStack(d: ChunqiuDevice): List<String> = when (d) {
        ChunqiuDevice.REAL_UNLOCK -> listOf("密钥模块", "Zygisk 实现模块", "应用隐藏模块")
        ChunqiuDevice.FAKE_RELOCK, ChunqiuDevice.NO_UNLOCK, ChunqiuDevice.SELF_SIGNED ->
            listOf("Zygisk 实现模块", "应用隐藏模块")
    }

    const val AP_NOTE = "APatch / FolkPatch 用户需额外加载 NoHello.kpm 防侧信道；" +
        "新版管理器可能内置 SELinux hook（需手动开启），旧版可加载 SELinux_Hook.kpm。"

    /** 文档「相关模块推荐」，仅列名词与公开来源，不内置任何模块本体。 */
    val MODULES = listOf(
        Triple("密钥模块", "TEESimulator-RS / OhMyKeymint / Tricky-addon-Enhanced", "不推荐原版 TrickyStore（最后更新 2025-11-30，功能落后）"),
        Triple("Zygisk 实现模块", "Zygisk-Next", "最广泛使用的独立 Zygisk 实现"),
        Triple("应用隐藏模块", "HMA-OSS", "Zygisk 模块版 / Xposed 模块版双版本"),
        Triple("KernelPatch 隐藏", "NoHello.kpm / SELinux_Hook.kpm", "AP / FP 防侧信道与 SELinux hook"),
        Triple("元模块", "Hybrid-Mount / NoMount", "一台设备同时只能装一个元模块；NoMount 为 VFS 路径重定向框架"),
    )

    /** 模块正确配置（文档序章），只作为可复制清单，不自动执行。 */
    val CONFIG = listOf(
        "密钥模块：把目标应用写进包名列表（如 /data/adb/tricky_store/target.txt，或用 WebUI 配置）",
        "密钥模块：正确配置安全补丁日期，或直接删除 /data/adb/tricky_store/security_patch.txt（最省事）",
        "密钥模块：正确配置 boot hash（正常情况下会自动设置）",
        "Zygisk 实现模块：开启「使用 Zygisk 连接器」与「使用匿名内存」",
        "Zygisk 实现模块：「仅还原挂载」可能与 root 管理器「内核卸载模块」冲突，二选一",
        "应用隐藏模块（HMA-OSS）：黑名单工作模式 = 开启模式的应用看不到黑名单模板内应用",
        "应用隐藏模块：白名单工作模式 = 开启模式的应用只看得到白名单模板内应用",
    )

    /** 通用排查方法（文档「说明与反馈」）。 */
    val TROUBLESHOOT = listOf(
        "记录现状：ls /data/adb/modules、Xposed 模块列表、Zygisk 排除策略、伪装类属性",
        "最小集复测：只留 root 管理器 + 必需的 Zygisk 提供者，重启后扫描",
        "二分定位：每次只启用一个模块 → 重启 → 复扫，逐步收敛触发项",
        "挂载类条目优先动：元模块、Zygisk 排除策略（仅还原挂载）、SusFS / PathMask 类隐藏",
        "密钥 / TEE 类：改 keybox.xml、target.txt、安全补丁同步后必须重启再复测",
        "侧信道 / 不稳定项：同环境多次扫描结果可能不一致，先排除偶发再定位",
    )

    /** 附录 A：风险 / 黑名单包名（85 个，文档注明随版本变化，4.7.1 已扩充）。 */
    val RISK_PACKAGES = listOf(
        "cn.android.x", "cn.aodlyric.xiaowine", "cn.geektang.privacyspace", "cn.kwaiching.hook",
        "cn.myflv.monitor.noactive", "cn.myflv.noactive", "com.apocalua.run", "com.byyoung.setting",
        "com.coderstory.toolkit", "com.cshlolss.vipkill", "com.ddm.qute", "com.demo.serendipity",
        "com.didjdk.adbhelper", "com.dna.tools", "com.example.ourom", "com.fankes.enforcehighrefreshrate",
        "com.fankes.tsbattery", "com.fkzhang.wechatxposed", "com.fuck.android.rimet",
        "com.github.tianma8023.xposed.smscode", "com.hchen.appretention", "com.hchen.switchfreeform",
        "com.houvven.impad", "com.kooritea.fcmfix", "com.lerist.fakelocation", "com.luckyzyx.luckytool",
        "com.modify.installer", "com.nnnen.plusne", "com.omarea.vtools", "com.padi.hook.hookqq",
        "com.qq.qcxm", "com.rifsxd.ksunext", "com.rkg.IAMRKG", "com.sevtinge.hyperceiler",
        "com.shatyuka.zhiliao", "com.silverlab.app.deviceidchanger.free", "com.sukisu.ultra",
        "com.suqi8.oshin", "com.syyf.quickpay", "com.tencent.JYNB", "com.tencent.jingshi",
        "com.termux", "com.tsng.hidemyapplist", "com.tsng.pzyhrx.hma", "com.twifucker.hachidori",
        "com.wei.vip", "com.wn.app.np", "com.xayah.databackup.foss", "com.yuanwofei.cardemulator.pro",
        "com.yxer.packageinstalles", "com.zhufucdev.motion_emulator", "dialog.box", "dknb.con",
        "dknb.coo8", "github.tornaco.android.thanos", "have.fun", "io.github.Retmon403.oppotheme",
        "io.github.a13e300.ksuwebui", "io.github.qauxv", "io.github.vvb2060.magisk", "kk.dk.anqu",
        "lin.xposed", "me.bingyue.IceCore", "me.gm.cleaner", "me.plusne", "me.simpleHook",
        "me.teble.xposed.autodaily", "miko.client", "moe.fuqiuluo.portal", "name.monwf.customiuizer",
        "nep.timeline.freezer", "nep.timeline.re_telegram", "one.yufz.hmspush", "org.lsposed.lspatch",
        "org.lsposed.lspd", "org.lsposed.manager", "ru.maximoff.apktool", "top.bienvenido.saas.i18n",
        "top.hookvip.pro", "top.sacz.timtool", "tornaco.apps.shortx.ext", "vn.kwaiching.tao",
        "xzr.hkf", "xzr.konabess", "zako.zako.zako",
    )

    /** 4.7.1 实测新增进风险表的包名（由检测器说明页包名清单整理，非文档附录 A 原文）。 */
    val RISK_PACKAGES_EXTRA = listOf(
        "me.weishu.kernelsu", "moe.shizuku.privileged.api", "org.frknkrc44.hma_oss",
    )

    /** 附录 B：可疑 / 外挂类文件与目录（节选高频项，只读比对用）。 */
    val SUSPICIOUS_PATHS = listOf(
        "/data/local/stryker", "/data/system/appretention", "/data/local/tmp/luckys",
        "/data/local/tmp/input_devices", "/data/local/tmp/hyperceiler", "/data/local/tmp/simplehook",
        "/data/local/tmp/disabledallgoogleservices", "/data/local/mio", "/data/dna",
        "/data/local/tmp/cleaner_starter", "/data/local/tmp/byyang", "/data/local/tmp/mount_mask",
        "/data/local/tmp/mount_mark", "/data/local/tmp/scripttmp", "/data/local/luckys",
        "/data/local/tmp/horae_control.log", "/data/gpu_freq_table.conf",
        "/storage/emulated/0/download/advanced", "/storage/emulated/0/documents/advanced",
        "/data/system/noactive", "/data/system/freezer", "/storage/emulated/0/android/naki",
        "/data/swap_config.conf", "/data/local/tmp/resetprop",
    )

    /** 文档明确标注「待补充 / 无解决方案 / 误报 / 不提供解决方案 / 不稳定」的条目处理原则。 */
    val NO_AUTO_FIX = listOf(
        "ROM detected (a)：仅供开发者参考改进，无解决方案",
        "异常进程0000：依赖安全漏洞，更新安全补丁到 2026/01/01 仅显著降低检出，无法完全解决（Android 17 才彻底修），可忽略",
        "Looper fd图异常：部分老内核可能出现，修复方法暂时未知",
        "检测失败：不是命中，可重试或忽略",
        "Superkey 检测：暂无应对模块",
        "具有ROOT权限的进程：不推荐越狱模式，文档不提供解决方案",
        "zygote test (1) / TrickyStore Hook/2：侧信道不稳定，重测可能消失",
        "Mount Detector(2~6/8~11) / 不一致的挂载(1~6) / Mount Detector(14)：待补充",
        "Tampered Attestation Key(16/31)：纯误报居多，重测或无视",
        "设备为模拟器 / L1 不符：未 root 原厂机也会概率命中，先判断是否误报",
    )

    /** 配置牵制项：一组开关会互相触发，按更优先一条取舍，不要同时开。 */
    const val CONFLICTS = "Vold appdata 隔离 ↔ Vold隔离已开启；Miscellaneous Check(3) ↔ Vold隔离已开启；" +
        "「限制 zygote 权限」除 INET_GID 外全开 ↔ Zygote 存在异常(关 INET_GID)；" +
        "「仅还原挂载」↔ 管理器「内核卸载模块」；审计日志补丁类内核方案 ↔ 环境伪造；" +
        "HMA 黑名单 + 输入法预设 ↔ 实验性环境一致性判定；伪装安装来源 ↔ 隐藏应用列表生效2"

    const val SAFETY = "任何更换 keybox / RKP 密钥 / 改回锁状态 / 改安全补丁同步的操作" +
        "都会改变密钥与认证（attestation）状态，不一定可逆；操作前评估风险并备份相关目录。"

    const val DISCLAIMER = "仅供 Android 技术爱好者技术学习、环境研究与自查定位；" +
        "严禁用于绕过应用反作弊、规避风控机制、游戏作弊等违法违规场景。" +
        "文档方案基于社区实测整理，受 ROM / 内核 / 管理器 / 模块组合影响，存在误报与偶发命中，不保证完全生效。"
}

/** 词条正文：按文档十类顺序整理。 */
val CHUNQIU_ENTRIES: List<ChunqiuEntry> = listOf(
    // 一、属性、构建信息与文本配置
    ChunqiuEntry("bl_unlock", "Bootloader unlock / 解锁属性", 1,
        "读 ro.boot.flash.locked、ro.boot.verifiedbootstate、ro.boot.vbmeta.device_state 等（0 / orange / unlocked 表示已解锁）",
        "真解锁：用密钥模块把解锁状态对检测器隐藏，并把检测器加入包名列表（target 实时生效）；假回锁/免解/自签通常不命中",
        "启动状态异常；组合方案", "boot_locked,boot_vbstate"),
    ChunqiuEntry("boot_state", "启动状态异常", 1,
        "读 verified boot 状态与预期比对",
        "社区组合：密钥模块(-v307) + TS 插件 → 管理器关闭「卸载模块(内核级)」→ Zygisk 实现模块设「仅还原挂载」→ 冻结手机管家 → 属性隐藏脚本放入 /data/adb/service.d/",
        "Bootloader unlock", "boot_vbstate"),
    ChunqiuEntry("avb", "avb 校验异常 avb=2.0", 1,
        "读 ro.boot.vbmeta.avb_version 等并与预期比对",
        "排查改机型模块 / PIF 衍生包硬编码 avb_version=2.0：MT 管理器搜 /data/adb/modules 下 avb_version，改回 1.3 或注释；检查 /data/adb/service.d/hash.sh；resetprop 仅内存生效，重启失效",
        "挂载异常(X)", "avb_version"),
    ChunqiuEntry("usb_debug", "USB 调试已开启", 1,
        "native runFormalUsbDebuggingCheck；静态产物未见 adb_enabled 串，推测与 adbd / adbroot / adb_data_file 的 SELinux 规则族同源",
        "关闭 USB 调试（settings put global adb_enabled 0）；可写 /data/adb/service.d/ 开机自动关闭",
        "fdinfo mnt 采样异常(c) 判据不同", "adb_enabled"),
    ChunqiuEntry("third_kernel", "第三方内核", 1,
        "内核版本信息命中预设特征名单",
        "伪装内核信息；用 SUSFS 伪装内核名称", "第三方rom/自编译内核", "uname_release"),
    ChunqiuEntry("dirty_kernel", "第三方rom/自编译内核", 1,
        "内核版本号后缀带 -Dirty 等自编译特征 / 第三方 ROM 标记",
        "伪装内核信息；用 SUSFS 伪装内核名称", "第三方内核", "uname_release"),
    ChunqiuEntry("tampered_kernel", "Tampered kernel / 伪装内核", 1,
        "读内核 uname（版本字符串、构建时间）与预设名单 / 基线比对，含伪装后一致性判定",
        "SUSFS 等内核级方案隐藏内核名称，伪装阶段选 post-fs-data；或还原未修改 boot.img。开发者原话：原厂系统 + LKM 模式出现即为误报",
        "检测到内核版本欺骗", "uname_release,proc_version"),
    ChunqiuEntry("kernel_spoof", "检测到内核版本欺骗：%1\$s", 1,
        "uname(2)、uname -r 子进程、/proc/version 三路 release 字符串不一致",
        "尝试 SUSFS 伪装内核版本或其他手段", "Tampered kernel", "uname_release,proc_version"),
    ChunqiuEntry("prop_modified", "Property Modified（数字=属性修改处数）", 1,
        "扫描 /dev/__properties__/ 下属性文件权限/属主/大小与 SELinux context，以及属性区未被使用的空洞（prop_area 重叠/空洞）",
        "用仓库提供的 shamiko_Plus.sh 放入 /data/adb/service.d/ 并赋执行权限后重启；注意用 resetprop -n 早期写属性、不要持久化，否则反而产生新空洞",
        "Found property；[hook]Resetprop modified", "prop_area"),
    ChunqiuEntry("found_property", "Found property", 1,
        "检查 persist.logd.size / .crash / .system / .main 是否被设为非空（日志缓冲区设置）",
        "执行文档提供的脚本尝试解决", "Property Modified", "logd_props"),
    ChunqiuEntry("rom_detected", "ROM detected", 1,
        "系统 / 机型特征命中第三方 ROM 名单", "可自行尝试伪装；用 SUSFS 伪装内核名称", "ROM detected (a)", "rom_marker"),
    ChunqiuEntry("rom_a", "ROM detected (a)", 1,
        "vendor_sepolicy.cil / vendor_file_contexts 含 hal_lineage、hal_aospa、.lineage、.aospa",
        "常见于自定义/移植系统，仅供开发者参考改进，文档标注无解决方案", "ROM detected", ""),
    ChunqiuEntry("vold", "Vold 隔离已开启", 1,
        "读 persist.sys.vold_app_data_isolation_enabled（HMA / 应用隐藏模块的 Vold appdata 隔离会写此属性）",
        "关闭 HMA/HMA-OSS 的「终端 Vold app data 隔离」；若重启后仍为 0，su shell 执行 resetprop -p --delete persist.sys.vold_app_data_isolation_enabled 后重启",
        "与 Miscellaneous Check(3) 互相牵制", "vold_isolation"),
    ChunqiuEntry("misc_a", "Miscellaneous Check（a）", 1,
        "检查 dex2oat 相关标志（如 dalvik.vm.dex2oat-flags），LSP / Xposed 类模块常修改",
        "检测到 dex2oat，通常更换/更新 LSP 模块", "", "dex2oat"),
    ChunqiuEntry("misc_2", "Miscellaneous Check(2)", 1,
        "设备 / 机型篡改检测（改机型模块常见触发）", "自行排查改机型模块", "", "model_spoof"),
    ChunqiuEntry("misc_3", "Miscellaneous Check(3)", 1,
        "改机 / 隔离相关检测（如 Vold appdata 隔离的影响）",
        "文档标注方案可能过时：开启 HMA 的 Vold appdata 隔离可能解本项，但会触发「Vold 隔离已开启」，按更优先一条取舍",
        "与 Vold 隔离已开启 互相牵制", "vold_isolation"),
    ChunqiuEntry("gms_blocked", "GMS 被屏蔽", 1,
        "检查 /my_product/etc/permissions/oplus_google_cn_gms_features.xml、/system/bin/gmsc，及 persist.sys.pihooks.disable.gms / pixelprops.gms / spoof.gms",
        "检查是否用应用隐藏模块隐藏了系统组件（Google 服务套件），或排查 ROM 侧 GMS 问题", "", "gms_block"),
    ChunqiuEntry("check_failed", "检测失败", 1,
        "该条检测本身未成功完成（环境限制 / 超时等），不是「命中」", "可重试或忽略", "", ""),
    ChunqiuEntry("lineage", "LineageOS detection", 1,
        "正在运行 LineageOS 系统，会检测到很多有关属性特征", "可尝试用 susfs（如果有）隐藏伪装检测到的特征数据", "", "rom_marker"),
    ChunqiuEntry("resetprop_hook", "[hook]Resetprop modified", 1,
        "属性被 resetprop 类工具动态改写", "文档标注：未知", "Property Modified", "prop_area"),
    ChunqiuEntry("rom_2", "第三方ROM（2）", 1, "第三方 ROM 特征（第二组）", "暂时未知", "", ""),
    ChunqiuEntry("env_spoof", "Environment spoofing（148 · 4.6.5 新增）", 1,
        "交叉比对 ro.build.*、ro.product.* 与安全补丁日期、Bootloader 状态、第一/第二阶段属性快照，识别 PIF 等模块对系统指纹的动态篡改",
        "避免全量覆盖底层只读属性的旧版 PIF 配置，仅对 GMS / Vending 按需注入；检查 resetprop 痕迹，确保 ro.boot.vbmeta.digest 与构建指纹逻辑自洽",
        "", "fingerprint"),

    // 二、挂载视图与文件系统一致性
    ChunqiuEntry("mount_gap", "挂载间隙", 2,
        "检查挂载组 ID / peer-group 表连续性：组 ID 跳跃（1,2,3,6,7…）或 peer-group 表不一致即命中",
        "Magisk 系用 Magisk Alpha；Kernel 系/APatch 系换元模块（如 Hybrid-Mount）或更新 root 管理器；少数 ROM 原生存在此现象可忽略",
        "挂载异常(X)、Magic Mount、Mount loophole 同属挂载类", "mountinfo"),
    ChunqiuEntry("mountinfo", "mountinfo", 2,
        "进程早期拍一次 mountinfo 快照，与运行期视图对照，不一致即命中（Mountinfo view drift）",
        "小米开机后系统高占用时常见；刚开机命中多半是快照期误差，等 20 秒~5 分钟再测", "", "mountinfo"),
    ChunqiuEntry("abnormal_mount", "异常挂载", 2,
        "/proc/self/exe 指向路径与 mountinfo 中预期值矛盾", "排查挂载类模块，尝试更换元模块", "", "mountinfo"),
    ChunqiuEntry("mount_drift", "挂载视图不一致", 2,
        "与上条原理相近，但校对 appzygote 不一致", "排查挂载类模块，尝试更换元模块", "", "mountinfo"),
    ChunqiuEntry("mount_1", "Mount Detectde(1)", 2, "/system 存在挂载行为", "排查修改 /system 的模块", "", "mountinfo"),
    ChunqiuEntry("mount_7", "Mount Detector(7)", 2, "检测到挂载行为",
        "推荐 NoMount 元模块，或按检测提示对系统修改的模块尝试关闭", "", "mountinfo"),
    ChunqiuEntry("mount_x", "挂载异常(X)", 2,
        "挂载表扫描（peer-group table inconsistency / suspicious mount entry / overlay 检测），命中后展开给出 /dev/block/... 或模块名",
        "KSU·LKM：按展开的 /dev/block 路径用 PathMask 隐藏后热重载；GKI+SUSFS 写入隐藏路径；出现 overlay 换元模块；确定某模块导致则卸载",
        "与 /data/local/tmp 元数据族、Mount loophole、Magic Mount、挂载间隙 同族", "mountinfo"),
    ChunqiuEntry("tmp_meta", "/data/local/tmp 元数据异常族（Futile hide / 1 / 2 / 04 / 2222）", 2,
        "对该目录元数据（时间戳 / inode / 属主 / 权限）的 5 条独立文案判定",
        "su -c rm -rf /data/local/tmp → 重启 → 按 Suspicious Surroundings (a)/(b)/(c) 逐项修复；Futile hide 1 也可先重启再测",
        "与 Suspicious Surroundings、/data/local/tmp denied 同族", "tmp_meta"),
    ChunqiuEntry("inconsistent_mount", "Inconsistent mount / 不一致的挂载（debug_ramdisk）", 2,
        "把 /proc/self/exe 解析出的挂载与 statfs 文件系统类型比对；另有 /debug_ramdisk 变体",
        "su -c umount /debug_ramdisk；部分设备存在暂未修复误报（3.4 已修复一部分）", "", "mountinfo"),
    ChunqiuEntry("magic_mount", "Magic Mount", 2, "检查 magic mount（模块对系统的挂载改写）痕迹",
        "排除针对系统修改的模块；Zygisk 实现模块「仅还原挂载」/ 更换元模块（Hybrid-Mount）", "Mount loophole", "mountinfo"),
    ChunqiuEntry("mount_loophole", "Mount loophole", 2, "检查系统修改类模块的 magic mount 是否对系统分区生效",
        "Zygisk 实现模块排除策略 > 仅还原挂载并配置排除列表 / 开启默认卸载模块；或更换元模块", "Magic Mount", "mountinfo"),
    ChunqiuEntry("tmp_denied", "/data/local/tmp denied", 2, "检查 /data/local/tmp 是否可访问（权限 / 是否存在）",
        "删除该目录后重启，再按新出现的条目处理", "与元数据异常族同族", "tmp_meta"),
    ChunqiuEntry("mt2", "MT管理器（MT2文件夹）/异常文件", 2,
        "检查 /storage/emulated/0/MT2/、boot.img、.xml 等文件",
        "在 MT 管理器设置里自定义 MT2 路径（记得删除旧文件夹）", "", "mt2"),
    ChunqiuEntry("abnormal_file", "异常文件", 2,
        "在 /dev、/data、/data/local/tmp、/storage/emulated/0 等位置匹配高危文件名与外挂特征（清单见附录 B）",
        "命中后条目会直接给出实际路径，按提示重命名/删除；文档列有 /data/local/stryker、/data/local/tmp/luckys 等示例路径",
        "MT管理器（MT2文件夹）", "sus_paths"),
    ChunqiuEntry("ss_a", "Suspicious Surroundings (a)", 2, "对 /data/local/tmp 做元数据检查：目录属组是否为 shell",
        "统一改回 shell：su -c chown shell:shell /data/local/tmp", "元数据异常族", "tmp_meta"),
    ChunqiuEntry("ss_b", "Suspicious Surroundings（b）", 2,
        "检查 /data/local/tmp 的 inode 是否偏高（社区实测阈值 > 10000，删除/重建会增大）",
        "恢复出厂设置 / 内核级隐藏把 inode 伪装 < 1000 / Inode-Hijacker 脚本；若 Scrcpy 不可用执行 su -c restorecon -RF /data/local/tmp",
        "元数据异常族", "tmp_meta"),
    ChunqiuEntry("ss_c", "Suspicious Surroundings（c）", 2, "检查 /data/local/tmp 权限是否为默认 771",
        "权限改回默认：su -c chmod 771 /data/local/tmp", "元数据异常族", "tmp_meta"),
    ChunqiuEntry("looper_fd", "Looper fd图异常", 2,
        "读本进程 fd 目标（/proc/self/fd + readlink），把 fd 图与预期对比", "部分老内核可能出现，修复方法暂时未知", "", ""),
    ChunqiuEntry("fdinfo_c", "fdinfo mnt 采样异常（c）", 2,
        "读 /proc/*/fdinfo 的 mnt_id 抽样统计，与挂载视图交叉验证；USB 调试残留或临时挂载易触发",
        "大概率为 USB 调试痕迹，小概率误报；可用脚本调试痕迹消除尝试解决", "与 USB 调试已开启 判据不同", "fdinfo"),
    ChunqiuEntry("appopt", "/dev/cpuset/AppOpt", 2,
        "线程 / 调度模块挂载的特征签名（与 /data/swap_config.conf 等同表），目录存在即报", "卸载对应线程模块", "", "appopt"),
    ChunqiuEntry("sysbin", "/system/bin/fastboot 和 /system/bin/adb", 2,
        "对系统可执行文件做异常存在性检查（/system/bin/adb 已确认在特征表内），常见于小米官改包",
        "刷回官方包；或用 PathMask 隐藏这两个文件", "", "sysbin"),
    ChunqiuEntry("detect_unfinished", "检测未完成（151 · 4.6.5 新增）", 2,
        "启动 33 个 ResourceProbeActivity 相关探测未完成", "文档标注待补充", "", ""),

    // 三、进程、命名空间与权限状态
    ChunqiuEntry("ns_1", "进程 / 命名空间视图异常", 3,
        "对照进程 mount namespace、fd 与权限状态的运行期视图",
        "最小集复测 + 二分定位；优先处理挂载类模块", "挂载类条目", ""),

    // 四、内核接口直调与反调试 / 反注入行为
    ChunqiuEntry("supercall", "内核接口直调 / supercall 探测", 4,
        "对内核接口直调与反调试 / 反注入行为做一致性判定",
        "使用内核级方案（SuSFS / KPM）收敛；按文档通用排查方法定位", "NoHello.kpm", "supercall"),
    ChunqiuEntry("kpm", "KPM / 侧信道防护（AP · FP）", 4,
        "APatch / FolkPatch 侧信道检测",
        "加载 NoHello.kpm 防侧信道；新版管理器可能内置 SELinux hook（手动开启），旧版可加载 SELinux_Hook.kpm；春秋新 Superkey 检测暂无应对模块",
        "", ""),

    // 五、二进制与内存映射完整性
    ChunqiuEntry("maps", "二进制与内存映射完整性", 5,
        "检查进程 maps / 二进制段完整性、注入痕迹",
        "排查 Zygisk / LSP 注入模块，按最小集复测收敛", "", "maps"),

    // 六、SELinux 策略、AVC 与审计通道
    ChunqiuEntry("sepolicy", "SELinux 策略 / AVC / 审计通道", 6,
        "检查 sepolicy 规则族（含 adbd / adbroot / adb_data_file 相关）及 AVC 审计",
        "排查 ZN-AuditPatch 一类审计收敛模块；USB 调试相关规则族与「USB 调试已开启」同源",
        "", "sepolicy"),
    ChunqiuEntry("permissive", "SELinux permissive / 免解设备特征", 6,
        "免解设备常伴随 SELinux 被置为 permissive",
        "免解类 root 通常不持久、需每次启动重新利用；按设备类型选择最小隐藏组合", "", "selinux_state"),

    // 七、Keystore / KeyMint / TEE
    ChunqiuEntry("keymint", "Keystore / KeyMint / TEE 凭据", 7,
        "在 keystore2 内检查 KeyMint attestation 路径、硬件级锁定证明与密钥状态",
        "用密钥模块（TEESimulator-RS / OhMyKeymint）拦截 / 替换 attestation 路径；按「模块正确配置」设置 target.txt、security_patch.txt、boot hash；改完必须重启复测",
        "", "tee_state"),
    ChunqiuEntry("keybox", "keybox / RKP 密钥变更风险", 7,
        "密钥模块用 keybox 生成设备已锁定的虚假证明；更换 keybox / RKP 密钥会改变认证状态",
        "操作前评估风险并备份相关目录；本 App 不内置、不分发 keybox", "", "tee_state"),

    // 八、包管理、应用可见性与安装痕迹
    ChunqiuEntry("applist", "包管理 / 应用可见性 / 安装痕迹", 8,
        "在目标进程或系统进程拦截包查询链路的检测对位自查",
        "用 HMA-OSS 配置黑名单/白名单模板；检查是否隐藏了系统组件（GMS）", "GMS 被屏蔽", "applist"),
    ChunqiuEntry("hma_guide", "HMA 黑白名单术语", 8,
        "以「包可见性」为操作对象的隐藏模块配置",
        "黑名单工作模式：开启该模式的应用不可见黑名单模板内应用；白名单工作模式：只看得到白名单模板内应用", "", ""),

    // 九、时序、页驻留与差分侧信道
    ChunqiuEntry("side_channel", "时序 / 页驻留 / 差分侧信道", 9,
        "同环境多次扫描结果可能不一致，属侧信道 / 不稳定检测",
        "先排除偶发再定位；AP / FP 加载 NoHello.kpm 防侧信道", "", ""),

    // 十、本地服务与终端形态
    ChunqiuEntry("local_service", "本地服务与终端形态", 10,
        "检查本地服务、service.d 自启脚本与终端形态痕迹",
        "检查 /data/adb/service.d/ 下 hash.sh 等自启脚本；排查硬编码属性注入", "avb 校验异常", "service_d"),

    // 附：未归入上述判据的词条
    ChunqiuEntry("superkey", "Superkey 检测", 11,
        "春秋检测最新新增的 Superkey 检测", "文档明确：暂无应对模块，若出现将第一时间更新", "", ""),

    // ===== v47：按 4.7.1 实测截图与文档全文补齐 =====
    // 八、风险应用双通道（文档 4.6.2 实测补充）
    ChunqiuEntry("risk_apps", "风险应用 / Risk apps‘软件包名’", 8,
        "两条通道同时比对风险表：pm list packages 解析已安装包名；/sdcard/Android/data/<包名> 枚举外部数据目录名（普通应用无权限，靠 Unicode 零宽字符 U+200B/200C/200D/FEFF 绕过读取，目录名会被归一化，塞零宽字符绕不过）",
        "有效组合：应用隐藏模块黑名单模式 + 零宽读取修复方案 FuseFixer（https://github.com/5ec1cff/FuseFixer），部分机型开启作用域可能卡开机，安全模式关掉即可；只想让春秋这一项通过：对春秋检测开「限制 zygote 权限」除 INET_GID 外全开；也可用应用隐藏模块把可疑应用对检测器隐藏。教程 https://www.coolapk1s.com/feed/74811869",
        "隐藏应用列表生效2；实验性环境一致性判定；附录 A", "risk_pm,risk_dir"),
    ChunqiuEntry("risk_dual_channel", "风险应用双通道不可单压（4.6.2 补充）", 8,
        "pm hide <包名> 后从风险列表消失只证明包管理器通道生效；删 /sdcard/Android/data/<包名> 只压掉目录通道，pm list packages 仍可命中",
        "两条通道都要覆盖：FuseFixer 修目录读取 + HMA-OSS 黑名单模式覆盖 pm 通道；不要只做一边", "风险应用", "risk_pm,risk_dir"),
    ChunqiuEntry("hidden_applist2", "隐藏应用列表生效2", 8,
        "隐藏应用列表（HMA）生效后被检出",
        "更新 hma / hma_oss 至最新版；关闭对春秋检测的「伪装安装来源」；社区另给 fgetpriority 模块与 HMA 更新频道；教程 https://www.coolapk1s.com/feed/74811646",
        "风险应用；找到了Fgetpriority", "hma_state"),
    ChunqiuEntry("found_fgetpriority", "找到了Fgetpriority", 8,
        "两个隔离服务进程 :fgp_probe（Messenger 回传 5 状态码 + 3 字符串）与 :fgetpriority_probe（裸 Binder onTransact 传 Parcel）跨进程调用 fgetpriority 取 nice 值与进程组状态，识别异常调度 / 调试器注入导致的优先级偏移",
        "更换为 HMA UID Fake", "隐藏应用列表生效2", ""),
    ChunqiuEntry("env_consistency_ime", "实验性环境一致性判定（输入法预设）", 8,
        "社区反馈：应用隐藏模块黑名单模式 + 勾选设置预设中的「输入法」选项时出现",
        "对检测器开启黑名单模式时不要勾「输入法」预设；先排除偶发再定位", "风险应用", ""),
    ChunqiuEntry("found_root_manager", "发现 ROOT 管理器", 8,
        "native 方法 runRootManagerIntentChecks —— 用 Intent / 包可见性（<queries>）探测 root 管理器是否安装或能否响应（APatch magica.LAUNCH、KSU magica.LAUNCH、ksu:// 等）",
        "用应用隐藏模块把 root 管理器对检测器隐藏（见模块正确配置）", "Found ksu/免解设备；SU binary detected", "applist"),
    ChunqiuEntry("hma_maybe", "HMA或许存在 / 检测运行环境可疑（容器·多开）", 8,
        "检查 HMA 相关服务 / 包特征而检测器自身看不到对应应用；另校验 /proc/self/cgroup 是否匹配 ^0::/uid_\\d+/pid_\\d+$ 或 ^0::/apps/uid_\\d+/pid_\\d+$，结合 parallel / clone 探针",
        "HMA或许存在：分支项目重新构建模块刷入或官方 Scene 更新到最新；容器/多开：卸载重装春秋检测，不要对春秋检测用应用双开",
        "检测到 Scene 端口占用", ""),
    ChunqiuEntry("su_binary", "SU binary detected", 8,
        "在常见路径下检测 su / 类似二进制；iQoo/Vivo 的 /apex/com.android.virt/bin/su 会被命中",
        "移走该文件或去掉执行位；通用原则：不要给春秋检测 root 权限", "发现 ROOT 管理器", "su_binary"),

    // 三、进程类：异常进程 cgroup + PPID
    ChunqiuEntry("abnormal_process", "异常进程0000（pid）", 3,
        "审计日志泄露 + cgroup 内进程组扫描 / PPID 聚类：先枚举 cgroup 进程归属，再按 PPid 聚成父子组，同组出现 uid / 父进程 / cgroup 层级与预期不符时对每个异常 tgid 逐条生成「异常进程 %1\$s」；命中常为有 root 权限的守护进程（lspd、Tricky-Store）",
        "用 su -c ps -ef | grep <pid> 反查；更新安全补丁到 2026/01/01 可显著降低检出率但无法完全解决（Android 17 正式发布才彻底修），不想升系统可忽略且有误报；只改进程名或只隐藏单个 cgroup 目录消不掉整组，复验同时看 Tgid / PPid / cgroup 归属是否自洽；双开应用不应视为可行方法",
        "具有ROOT权限的进程；环境伪造；Current-app-root-domain-trace", "abnormal_proc"),
    ChunqiuEntry("zygote_anomaly", "Zygote 存在异常（GID 3009）", 3,
        "读取本进程（应用 zygote 子进程）的 GID 列表，检查 GID 3009（AID_READPROC）是否存在，探针 readproc_gid_3009=present/missing，缺失即命中（致因尚不能确认）",
        "在 HMA-OSS 模块中对春秋检测关闭「限制 zygote 权限」里的 INET_GID；注意该开关按黑名单移除勾选的补充 GID（可选项 1015/1023/1032/1077/1078/1079/3003/9997，不含 3009）",
        "与 风险应用 的「限制 zygote 权限」方向相反，别同时套", "zygote_gid"),
    ChunqiuEntry("zygote_test1", "zygote test (1) / App Zygote 分叉顺序异常", 3,
        "app_zygote 内的 fork 顺序探针：用 /dev/socket/logdw 打开日志 socket 取 identity / cookie，按 prepare/parent/child、父子存活与 fd 关闭顺序判断是否存在 Zygisk 早于 app-zygote 注入的残留；属侧信道类不稳定",
        "打开 Zygisk 实现模块的「链接器功能」与「匿名内存功能」；排除列表策略设为「仅还原挂载」；不稳定时直接重测",
        "zygote数值过大（软重启残留）", ""),
    ChunqiuEntry("obb_anomaly", "OBB 目录存在异常", 3,
        "用 statx / newfstatat / openat_chain 多种只读方式读取应用自身 OBB 路径并比对，探针 self_obb_path_visible、inconsistent_read_only_views，视图不一致即命中（说明有模块在拦截 / 隐藏该路径）",
        "暂按误报理解；可在应用隐藏模块中对春秋检测开启「限制 zygote 权限」（除 INET_GID 外全开）", "", ""),
    ChunqiuEntry("root_process_avc", "具有ROOT权限的进程 / 环境伪造", 3,
        "logcat 的 avc: denied 出现 su / magisk / proc_modules 域；环境伪造另由审计日志补丁类内核方案或属性伪装类模块（pihooks / pixelprops / spoof）触发",
        "KSU 热重启后会出现，再重启一次尝试解决；越狱模式文档不提供解决方案；环境伪造：卸载审计日志补丁类内核方案，用 getprop | grep -iE \"pihooks|pixelprops|spoof\" 排查属性伪装残留",
        "异常进程0000；Current-app-root-domain-trace", ""),
    ChunqiuEntry("proc_avc_leak", "Current-app-root-domain-trace", 3,
        "以 untrusted_app 遍历 /proc 的 PID 逐个读 attr/current、cmdline、comm（正常应全被 SELinux 拒绝），再翻 auditd / logcat 的 AVC denied，出现 tcontext=u:r:ksu:s0 一类即命中（探针 proc_pid_avc_context_leak）",
        "KSU·LKM：刷对应版本 PathMask 并开「隔离防护（procguard）」，或刷审计日志补丁类内核方案（可能导致其它检测项泄露）；KSU·GKI：管理器设置打开「AVC 日志欺骗」；临时办法：禁用传统 su 支持，过一遍检测后再打开",
        "环境伪造（方案互相牵制）", ""),

    // 七、TEE / 密钥模块：Tricky Store Hook
    ChunqiuEntry("tricky_hook", "TrickyStore Hook/2", 7,
        "对比 Keystore 返回的证书链 / 密钥属性与真机 TEE 特征差异（含侧信道方式，不稳定）",
        "侧信道不稳定，重新打开或许消失；更换密钥模块（TEESimulator-RS / OhMyKeymint）。序章明确不推荐原版 TrickyStore（最后更新 2025-11-30，部分功能严重落后）；配置后重启复测",
        "Tee伪造3；Tee伪造(2-c)；TEE 伪造(2)；找到了 TEESimulator", "tee_state"),
    ChunqiuEntry("tee_fake3", "Tee伪造3 / Tee伪造(2-c) / TEE 伪造(2)", 7,
        "TEE 损坏设备上用 Tricky-Store 或 TEESimulator/RS 模拟 TEE 行为被侦测；TEE 伪造(2) 通过 Keystore2 反射创建同时具备 SIGN + ATTEST_KEY 用途的密钥，能正常签名但有无 challenge 两组子证书签发都返回 -49 即命中",
        "等待模块更新修复，或搭配 OhMyKeymint 模块；更换 / 更新密钥模块并按「模块正确配置」完成 target 列表、安全补丁日期、boot hash 后重启复测",
        "TrickyStore Hook/2", "tee_state"),
    ChunqiuEntry("found_teesim", "找到了 TEESimulator", 7,
        "AES 解密时序差", "更换更好的 TEE 模拟模块或等待模块更新", "TrickyStore Hook/2", ""),
    ChunqiuEntry("tampered_key", "Tampered Attestation Key(X)（含 16 / 31）", 7,
        "对密钥证明证书链做 20+ 类标签一致性校验：叶证书 KeyUsage 与扩展 KeyPurpose 矛盾、签名算法与签发钥算法不一致、安全补丁标签与系统属性不一致、无 challenge 却带 APPLICATION_ID、USER_ID 出现在 teeEnforced、厂商占位 tag 仍成功签发等",
        "16 / 31 纯误报居多（假回锁、未 root 也概率命中）→ 重测或直接无视；魔改版密钥模块 / 一键隐藏模块 / 改机模块也会导致，换回原版或卸载；小米红米 2026-03 前后系统构建时间与安全补丁时间本就不一致，不管是否 root 都会报(26) → 无视",
        "", "tee_state"),
    ChunqiuEntry("l1_mismatch", "L1 不符（Widevine）", 7,
        "Widevine MediaDrm 报告 securityLevel = L1、openSession() 抛 NotProvisionedException、getProvisionRequest().getData() 返回长度 0 时命中；报告 L3 时直接略过；界面无展开详情",
        "先判断是否误报：能播放 Netflix / Disney+ / Prime 的 HD / 1080p+ 说明 L1 本体正常，大概率误报（已知小米含未解锁原厂机稳定命中）可忽略；只能 SD 再排查伪装 L1 的模块（target 列表、keybox.xml、安全补丁同步、PIF / 属性伪装）逐项关闭后重启复测；假回锁 / 免解 / 完全无 root 也会概率命中可直接忽略",
        "", ""),

    // 九、时序侧信道与 zygote 数值异常
    ChunqiuEntry("zygote_count", "zygote数值过大（软重启残留）", 9,
        "文档无该词条；检测器 4.7.1 说明为「可能是软重启导致」，归入侧信道 / 不稳定检测与热重启残留类",
        "完整重启一次（不是软重启 / 热重启），开机后等 20 秒~5 分钟系统占用回落再测；Zygisk 实现模块开「链接器功能」+「匿名内存功能」、排除策略设「仅还原挂载」；若变成 Zygote 存在异常则在 HMA-OSS 对春秋关闭「限制 zygote 权限」的 INET_GID（与风险应用词条方向相反）",
        "zygote test (1)；具有ROOT权限的进程", ""),
    ChunqiuEntry("ap_auth_key", "发现APatch 的鉴权密钥（侧信道）", 9,
        "以系统调用参数页被额外读取为判据：No-read control 期望 0→0 kB、Read control 期望 0→4 kB、Target call 出现 0→4 kB unexpected read 说明内核补丁额外处理；社区实测不稳定、概率出现",
        "KernelSU 系：更新管理器并重新修补（LKM）/ 重新集成（GKI / Non-GKI）；APatch 系：嵌入 / 加载 NoHello.kpm 并把检测器加入排除列表；KPatch-Next：更新驱动到 0.13.5-2；可尝试降级管理器",
        "", ""),

    // 六、SELinux 审计通道
    ChunqiuEntry("root_proc_avc", "ROOT进程 / 伪装成特权应用的root进程", 6,
        "通过 AVC 审计日志（logcat -b events 的 auditd 记录）与 /proc/*/attr/current 交叉，找出以 root 相关 context 运行的进程；Android 安全更新 2025/09/01 已修复（文档注明不准确但结果是这样）",
        "可使用内核级隐藏功能（SusFS 等）或审计日志补丁类内核方案（注意会触发环境伪造）", "环境伪造", ""),

    // 十、本地服务
    ChunqiuEntry("scene_port", "检测到Scene端口占用", 10,
        "检查 Scene 使用的本地端口 / 服务是否在监听",
        "参考 Scene-Port-Hider-by-eBPF 项目并尝试解决；官方版 Scene 更新到最新即可", "HMA或许存在", ""),
)
