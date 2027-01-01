# KSUYU Aurora 新架构（v3.3.2-aurora.44）

目标：解决冷/热启动卡顿、滑动与动画掉帧、性能跟不上的老问题。核心思路是
**把热路径从 Kotlin 组合层下沉到 Rust 引擎层，并把启动开销全部推到首帧之后**。

## 分层

```
┌──────────────────────────────────────────────┐
│ UI 层（Kotlin / Compose / Miuix，保留）        │
│  首页 / 设置 / 12 套启动动画 / 桌面挂件         │
│  · 只订阅「一帧一个不可变快照」                 │
│  · 动画相位在 graphicsLayer / draw 阶段读取      │
├──────────────────────────────────────────────┤
│ 架构层（ui/core，新增）                        │
│  AuroraCore      JNI 门面 + AuroraSnapshot      │
│  AuroraStartup   分级启动 / 首帧后延迟队列      │
│  AuroraFrameClock 单调时钟 / draw 阶段相位      │
├──────────────────────────────────────────────┤
│ 引擎层（Rust，新增， userspace/aurora-core）    │
│  aurora_snapshot      一次扫完 sysfs → 键值串   │
│  aurora_clock_nanos   单调时钟（OnceLock）       │
│  aurora_startup_mark  启动打点（固定数组）       │
│  零依赖 / panic=abort / 无线程 / 无堆缓存       │
├──────────────────────────────────────────────┤
│ JNI 桥（C++，扩展 manager/app/src/main/cpp）    │
│  libaurora_core.a 链进既有 libkernelsu.so        │
│  CMake 检测不到静态库时自动降级，不破坏任何构建  │
└──────────────────────────────────────────────┘
```

## 为什么这样改

**冷/热启动**：旧 `KernelSUApplication.onCreate` 同步跑 HiddenApiBypass、
`SuperUserViewModel.loadAppList()`（扫全部应用包）、建 webroot、构造 OkHttpClient；
这些都在首帧之前。新版 onCreate 只做 TMPDIR、一次 Rust 打点、注册
`Choreographer.postFrameCallback`，其余全部 `deferAfterFirstFrame` 排到首帧后；
OkHttpClient 改 `by lazy`。热启动时进程已存活，延迟队列为空，接近零成本。

**动画掉帧**：`animateFloatAsState` 的 `by` 解包会让每个字符/每行每帧重组。新版
把 `State<Float>` 直接传进 `graphicsLayer { ... .value }`，并新增
`AuroraFrameClock`（Rust 单调时钟）供 draw 阶段取相位，零重组；逐字延迟 42→38ms。

**采样抖动**：旧路径多个 ViewModel 各自起 su / 多次 JNI / 多次 StateFlow，主线程被
拖。新引擎一次 `aurora_snapshot` 在 Rust 里扫完 CPU/GPU/thermal/电池/内存/负载，
Kotlin 在 IO 线程一次 JNI 取回不可变 `AuroraSnapshot`，一帧推送；读不到的项为 null，
绝不臆造数值。

**构建链**：`.github/workflows/aurora-rustcore.yml` 按 ABI（arm64-v8a / x86_64 /
riscv64）交叉编译 staticlib；`aurora-build.yml` 的 build-manager 下载到
`manager/app/rust-prebuilt/<abi>/`，CMake 链入。riscv64 沿用仓库既有的
nightly + `-Z build-std=std,panic_abort` 方案。

## 诚实边界

- Android UI 层仍是 Kotlin/Compose：Rust 重写的是**核心引擎与热路径**，不是把整个
  管理器换成 Rust（Android 应用框架、Compose 运行时、系统 API 都要求 JVM 侧）。
- Rust 静态库只做只读 sysfs 采样与时钟，不写系统分区、不改 SELinux/温控、不联网、
  不开线程、不装二进制；无 root 时被 SELinux 挡住的节点仍返回空，Shizuku/adb
  通道由既有 Kotlin 层补充。
- 帧率与启动收益目前是构建期与代码路径验证，**未做真机逐帧/冷启动计时对比**；
  诊断可用 `AuroraStartup.report()` 查看 onCreate→首帧→重型就绪的耗时。


## v45 增量：引擎接管主通道

v44 把引擎层做出来后，UI 监控仍走 `AuroraDeviceMonitor` 的 Kotlin 重路径
（数十次 sysfs 直读、每 3 次一次 `shellBatch()` 起 su/Shizuku、`synchronized(this)`
覆盖整段采样）。v45 让它真正接管：

```
首页 1s 循环 / 挂件 / 看门狗 / 通知动作
        ↓ 同一秒内复用
AuroraCore.snapshotCached(minIntervalMs)   ← Rust 侧 Mutex<Option<(ts, String)>>
        ↓ 单次 JNI，引擎内扫 sysfs（含 skin_temp / cores / gpu_node）
readSnapshotRust(r)                        ← 只补 BatteryAPI 电量 + ActivityManager 内存
        ↓
HardwareSnapshot → StateFlow 一帧推送 → 硬件卡 / 挂件
```

- **完全跳过** `shellBatch()`、`refreshThermalZones()`、Kotlin 逐节点读取；
  `synchronized(this)` 内只剩一次 JNI 与少量补充，锁竞争与后台广播 goAsync 压力消失
- 引擎不可用时自动回落 `readSnapshotLegacy()`，原功能不退化
- `refreshNow()` 用 `snapshotCached(0)` 强制重算引擎缓存
- 启动延迟队列改**逐帧一项**，消除首帧后连续长帧
- 可观测：硬件卡显示「引擎 v1 (x.x ms) · 采样通道」，复制诊断报告附启动耗时分段
- Rust 帧扩为完整快照：`skin_temp`、`cores`（各核 MHz）、`gpu_node`（命中节点），
  展开区功能不因换引擎而丢失


## v46：隐藏环境改为词条驱动架构

旧的隐藏环境卡是「固定分层体检 + 固定模块栈」；v46 按公开检测项文档改成
**词条库 → 只读信号 → 四态评估 → 按设备类型的最小栈 → 用户确认式刷入**：

```
AuroraChunqiuCatalog   离线词条 / 十类 / 四型设备 / 配置与排查索引
        ↓
AuroraChunqiuEngine    28 组只读信号（IO 线程）→ 命中/疑似/本地未见/需复验
        ↓
AuroraChunqiuHideCard  五面板收起式 UI（横滑 chip、按类分页）
        ↓ 用户点按
AuroraHideInstall.run  GitHub 官方 Release → ksud module install → 完整重启
```

诊断与刷入彻底分离：诊断层零写入、零联网；写操作只发生在用户点「一键隐藏」
之后，且全部走上游既有 `flashModule()`。无 root 时 UI 与能力双双降级为只读检查。

## v49 增量架构

- UI 层：新增 `AuroraAppProfileCard` / `AuroraKpmCard` 两张默认收起的玻璃卡，
  走 `AuroraGlassCard` + `auroraReadablePanel()` + `AuroraTextPrefs`，静态渐变、
  横滑 chip、状态分页，不引入新依赖、不改导航框架。
- 探测层：两个 `private object`（`AuroraTemporaryRoot` / `AuroraKpmCli`）统一
  `getRootShell().newJob().add(...).to(out, err).exec()`，只在 `Dispatchers.IO` 调用；
  命令统一单引号转义，模块 ID 做安全字符校验。
- 门控：任何写动作需「选中 → 确认」，且必须先探测 ksud 子命令可用；
  不新增 JNI、不改 `jni.cc` / `cli.rs` / `Natives`，保持同证书可覆盖安装。

## v50 首页分页架构

- `AuroraHubCard` 统一 root / 非 root 两条分支为同一模式：状态行 + `LazyRow` 标签 +
  `when(current)` 单页渲染。Compose 在切换标签时只重组一张卡，首页不再同时挂载
  4 张玻璃卡，减少首屏测量与滑动重组。
- 新增 `AuroraRouteCard` 复用 v49 的玻璃卡 / 文字偏好 / 静态渐变 / 状态分页模式，
  不引入新依赖、不新增 JNI 与 ksud 子命令、不改导航框架与签名。

## v51 稳定性与一致性

- 状态分页渲染统一为「分支独占渲染 + 特性列条件挂载」，消除空 Column 与重复页脚；
  所有卡仍保持默认收起、静态渐变、文字跟随 AuroraTextPrefs、绘制调用恒定。
- 写动作语义与探测目标解耦并显式标注：探测 `ksud temporary-root` 与提交
  `setAppProfile` 不再互相暗示，避免用户误以为获得了内核级临时租约。
- 发布文档与代码版本解耦：下载入口改 `releases/latest`，APK 文件名不再硬编码进 README，
  避免每次发版产生失效直链。

## v52 通道一致性

- AppProfile 的探测与写动作统一到 `ksud temporary-root` 一条通道，避免"探测 A、
  执行 B"的语义错配；时长参数从 UI 选项透传到 `mode`，不再落空。
- 面板内所有异步动作在点击瞬间捕获索引/命令快照，协程内只读快照，消除 chip 连点竞态。

## v53 状态映射与版本解耦

- 分页标签到卡片的映射全部显式化，未配置的标签不渲染内容而非落到默认卡，
  避免新增标签时产生静默的错位渲染。
- 跨仓库同源数据不再在 UI 文案里写死配套模块版本号，只描述数据口径
  （「实测映射」），消除每次发版都要同步文案的耦合。

## v54 数据单源与状态口径

- 跨卡片复用的静态数据收敛到独立 object，UI 只做引用与展示，避免同一份释义
  在多张卡里各写一遍造成漂移。
- 列表标题、复制按钮等文案随过滤状态切换：局部（按分类）与全局（搜索）两种口径
  不再混用，避免用户误判结果范围。

## v55 报告自包含

- 复制给用户的文本报告不再依赖其它卡片才能读懂：静态口径（词条数）、动态口径
  （本地信号组数）与通道释义全部内联，且统一从单一数据源取。
- 用户可见文案不再携带内部版本号，避免每次发版需要全仓扫一遍版本字符串。

## v56 UI 架构分层

```
AuroraHubCard        单一状态源（能力 → 状态文案 → selectedLabel）
  └─ AuroraSection   统一壳（状态行 + 横滑标签 + 单页挂载）
       └─ AuroraHubSpec.pages[i].content   ← 唯一挂载的卡片
  └─ AuroraTokens    设计值（圆角 / 间距 / 字号 / 色板 / 渐变）
```

- 页面注册表置于顶层对象，不随重组重建；能力变化只做小列表过滤。
- 选择态按标签名而非下标：两套可见页面集合不同也不会串页、不重置。
- 设计值集中后，各卡只需引用令牌；主题感知文字仍统一走 `AuroraTextPrefs`。
- 单页挂载保证滑动时只有一张卡参与组合，静态渐变不逐帧重绘。

## v57 底层系统架构

```
UI 层       AuroraHubCard → AuroraSection → AuroraHubSpec.pages[i].content
设计系统     AuroraTokens（圆角 / 间距 / 字号 / 色板）
─────────────────────────────────────────────
底层         AuroraSystem
  能力层      Capability（不可变快照 L0~L3 + 通道）
  门控层      Gate（写动作判定 / 状态文案 / 状态色）
  启动层      bootstrap()（双检锁单次刷新与授权监听）
  采样层      Sampling（纯判定，不持有状态）
  诊断层      Diagnostics（系统报告 / 完整只读诊断聚合）
─────────────────────────────────────────────
执行          AuroraChunqiuEngine（IO 线程只读探测）/ 既有 ksud 通道
```

- 底层不持有 Context、不执行 shell、不联网；UI 只取快照并展示。
- 启动引导单次门控消除 HubCard 与 HideCard 各自的刷新与授权注册。
- 诊断聚合只在用户主动点击时触发一次 IO 探测，不参与重组与首帧路径。
- 跨进程查询结果用 remember 按能力键缓存，不随每次重组重取。

## v58 内核架构

```
UI 层       AuroraHubCard → AuroraSection → AuroraHubSpec.pages[i].content
内核页       AuroraKernelCard（模式 / 矩阵 / 授信 / 本机）
─────────────────────────────────────────────
内核层       AuroraKernelArch
  双路径      Mode.GKI（替换 boot 镜像）/ Mode.LKM（加载 .ko）
  KMI 矩阵    KMI_TABLE 单点生成 9 × 2 = 18 份资产
  授信链      管理器证书 → EXPECTED_HASH → 内核授信 → supercall
  命令面      adb push / ksud insmod / insmod / rmmod（只复制不执行）
─────────────────────────────────────────────
底层         AuroraSystem（能力 / 门控 / 启动 / 采样 / 诊断）
执行         AuroraLkmLocal（assets 只读、导出公共存储）/ ksud 通道
```

- 内核层与底层都不持有 Context、不执行 shell、不联网；UI 只取报告并展示。
- GKI 内核镜像不内置进 APK：按机型/KMI 编译，刷入属高风险不可逆操作。
- 内核指纹缓存避免重复 assets 枚举；完整诊断只在用户主动点击时触发一次 IO。

## v59 全部架构总览

```
UI 层        AuroraHubCard → AuroraSection → AuroraHubSpec.pages[i].content
系统 UI 架构  AuroraRenderPolicy（令牌/注册/壳/选择/内容/文字/流畅度）
设计系统      AuroraTokens
流畅度架构    AuroraFrameArch（帧预算 / 重组抑制 / IO 合并 / 渲染策略）
──────────────────────────────────────────────
底层系统      AuroraRuntime（七层单一运行时容器）
  能力        Capability（L0~L3）
  门控        Gate
  生命周期    Lifecycle（单次引导，失败可重试）
  帧调度      Frames（有界观测 + 统计）
  缓存        Cache（键控值对象，命中短路探测）
  内核        Kernel + AuroraKernelArch（双模式 / 9 KMI / 18 资产）
  诊断        Diagnostics（一次聚合）
──────────────────────────────────────────────
执行          AuroraChunqiuEngine / AuroraLkmLocal / ksud 通道
兼容门面      AuroraSystem（仅委托，无状态）
```

- 单向依赖：UI → 策略 → Runtime → 执行；门面不参与运行时决策。
- 缓存键 `kernel|uname -r|arch|资产数`，所有内核探测共用一份 Detect。
- 帧预算是策略约束；观测只在用户主动复制诊断时产生，不参与首帧与重组。

## v60 双轨调度与双 UI 架构总览

```
UI 风格      AuroraUiScheme.Style 深空极光(root) / 晨雾纸感(无 root)
UI 架构      AuroraUiScheme.Architecture 内核态 / 只读态（默认页/标题/分层/交互）
设计系统      AuroraTokens（兼容）+ AuroraSection(style)
流畅度        AuroraFrameArch（帧预算 / 重组抑制 / IO 合并）
──────────────────────────────────────────────
底层系统      AuroraRuntime（十层单一运行时容器）
  能力/门控/生命周期/帧调度/缓存/调度/内核/诊断/UI风格/UI架构
性能调度      AuroraPerfScheduler
  root 轨道    ksud / supercall / Rust 引擎 · 可写 · 并发2 · 8ms · 1s
  无 root 轨道 Shizuku / secure settings · 禁写 · 并发1 · 4ms · 3s
  档位        流畅 / 均衡 / 省电 / 只读（只改间隔与预算，不越轨）
──────────────────────────────────────────────
执行          AuroraChunqiuEngine / AuroraLkmLocal / ksud 通道
兼容门面      AuroraSystem（仅委托，无状态）
```

- 单向依赖：UI 风格/架构 → 策略 → Runtime → 执行。
- root 与无 root 不是同一套 UI 换配色，而是两套默认页、两套分层、两条调度轨道。
- 调度预算是策略约束；观测只在用户主动复制诊断时产生，不参与首帧与重组。

## v61 视觉层接管渲染链

```
真实渲染       AuroraV2Backdrop（整页不透明底）
               └ AuroraV2Surface（全部卡片壳）
接管入口       AuroraBackdrop / AuroraGlassCard 开头分支（ENABLED 一处回退）
──────────────────────────────────────────────
视觉层         AuroraRuntime.Visual + AuroraUiV2（四套配色 × 两套结构）
能力轨道       root → 网格控制台 / 无 root → 同心弧纸面
明度           isInDarkTheme() 决定深/浅，保证 fg() 文字可读
──────────────────────────────────────────────
底层系统       AuroraRuntime 十一层（含调度层 / UI 风格层 / UI 架构层 / 视觉层）
性能调度       AuroraPerfScheduler 双轨四档（v60，本轮不变）
```

- v60 的 Style 是**策略数据**，v61 的 V2 是**渲染组件**；两者不冲突，
  Style 继续作用于 AuroraSection 与设计令牌。
- 几何层一次静态 Canvas 绘制，不 blur 壁纸、不逐帧重绘。

## v62 管线内核与分区式 UI 框架

```
主渲染链     HomePagerMiuix
             ├ TopBar（不透明新 chrome，无 progressiveBlur / backdrop）
             ├ AuroraBackdrop → AuroraV2Backdrop（不透明整页底）
             └ AuroraV2Layout
                ├ AuroraV2Header（能力 / 轨道 / 档位 / 调度契约）
                └ AuroraV2Deck ×5（编号 / 细线 / 实色面板）
                   └ 原功能卡（全部保留）
──────────────────────────────────────────────
管线内核     AuroraCoreV2：Sense → Gate → Schedule → Render → Act
             Blueprint → chrome / 样式 / 分区顺序 / Directive
调度契约     AuroraSchedulerV2 双轨四档
             └ intervalFor() → AuroraDeviceMonitor.acquire() 的 delay
──────────────────────────────────────────────
兼容容器     AuroraRuntime 十二层（含 Pipeline / Visual / 调度 / UI 架构层）
```

- v61 视觉层只改「底 + 卡片壳」，v62 直接改**主渲染链与页面骨架**。
- root 后与无 root 的分区蓝图、chrome、专属授权块均不同，不是同一套改文案。
- 调度契约与 Blueprint 都是真实执行输入，不是报告文本。

## v63 slot 装配契约

```
Blueprint.sections  每个 Section 带 slot
   ↓ HomeMiuix 按 when(slot) 装卡片（不按 index）
   ├ authorize → AuroraShizukuCard（无 root 专属 00）
   ├ hardware  → 警告卡 + AuroraHardwareMonitorCard
   ├ tools     → AuroraHubCard
   ├ kernel    → Upstream / LkmLocal / DriverStatus
   ├ status    → StatusCard / QuickActions
   └ extras    → 信息 / 签名 / 内置模块 / 支持链接（compact 时整块去掉）
口径统一    AuroraSchedulerV2.intervalFor() → delay / 页头 / intervalLabel() 角标
```

- 分区标题、提示、编号、内容全部由同一 `Section` 驱动，两套蓝图不再错位。
- 顶栏短标题、页头 headline、去重 statusLine 三处文案分层，不重复。

## v64 双轨导航栏契约

```
能力判定       Natives.isFullFeatured()（唯一来源，不依赖 StateFlow）
   ↓
AuroraNavArch.forRoot → Policy
   ├ barVisible / railStateEnabled / destinationCount → 四个导航栏组件
   ├ badgeEnabled → MainActivity + 四组件 badgeState 收敛
   ├ pagerGestureEnabled → userScrollEnabled
   └ heavyPageLoads → SuperUserPager / ModulePager 加载门控
   ↓
Blueprint.nav → 页头状态行 / 完整诊断 / 设计页（十三层报告）
```

- 关键区分：`isFullFeatured` 只决定**能否读内核数据与显示角标**，
  不再决定**有没有导航栏**。
- 只读轨道角标关闭、跳过昂贵加载是性能策略；内核态可用后同套页面自动恢复。

## v65 密度与电源态架构

```
首页渲染    LazyColumn
            ├ item(header) 页头（默认 2 行，可展开）
            ├ items(sections, key=slot) 每分区独立组合 / 回收
            └ item(footer) 底部留白
──────────────────────────────────────────────
电源态      系统信号 → AuroraPowerArch.Mode
            ├ intervalMillis() → 调度 delay（×1 / ×1.5 / ×4）
            ├ allowWidgetPush() → 挂件推送
            ├ allowHeavyProbe() → shellBatch / thermalZones 重扫
            └ beyondPageCount() → beyondViewportPageCount
──────────────────────────────────────────────
兼容容器    AuroraRuntime 十四层（含电源层 / 导航层 / 管线层）
```

- 关键区分：`isFullFeatured` 决定轨道，`PowerArch.Mode` 决定降频，
  两者相乘才是真实采样间隔。
- 页头与监控角标都读最终间隔，口径不打架。

## v66 壁纸 / 分区 / 启动三层

```
壁纸    AuroraBackgroundPrefs.imageUri → AuroraImageCache（解码一次）
        AuroraV2Backdrop（唯一绘制）→ scrimAlpha() → 几何层 → cardAlpha() 卡片壳
        AuroraFrostVeil(wallpaperLayer=false)：首页不重复 blur 壁纸
──────────────────────────────────────────────
分区    AuroraDeckArch.expanded(slots) → 默认前 2 个
        HomeMiuix.items(key=slot) → AuroraV2Deck(collapsed, onToggle)
        收起 = 不组合内部卡片；展开集合持久化
──────────────────────────────────────────────
启动    MainActivity.SideEffect(contentReady) → AuroraSplashOverlay(ready)
        AuroraBootArch.shouldDismiss / styleTargetMs / maxSplashMs / fadeMs / reducedMotion
        12 套样式 draw 阶段读 State（只重绘不重组），退出由首帧就绪门控
──────────────────────────────────────────────
容器    AuroraRuntime 十七层（含壁纸层 / 分区层 / 启动层）
```

- 关键区分：`isFullFeatured` 决定轨道，`PowerArch.Mode` 决定降频，
  `DeckArch` 决定组合量，`BootArch` 决定首帧退出时机。

## v68 MVVM 与目的地分配

```
Model       AuroraCoreV2 / NavArch / PowerArch / WallpaperArch / DeckArch / BootArch
ViewModel   AuroraMainViewModel : StateFlow<UiState>
            ├ refresh(dark, compact, adbSecure) → IO 装配 Blueprint
            ├ homeSlots / featureSlots        → 自动分配结果
            └ buildDiagnostics()              → IO 生成完整报告
View        HomePagerMiuix ┐
            FeaturePager   ┘ 只 collect + 调方法，共用 AuroraSectionBody
──────────────────────────────────────────────
Destination HOME / FEATURE / SUPERUSER / MODULE / SETTINGS
            pageIndex · labelRes · 图标索引 · badgeIndex
            → 四个导航栏组件 · pager 分派 · 分区归属
```

## v69 背景适配与更新安装（MVVM 补完）

```
Model       AuroraWallpaperAdapt (StateFlow<Adaptation> 亮度/主色)
            ← AuroraStaticBackdrop 解码后 IO 采样一次
ViewModel   AuroraUpdateViewModel : StateFlow<下载进度/阶段>
            AuroraMainViewModel   : 能力变化自动重算 Blueprint
View        AuroraV2Backdrop / AuroraV2Surface / auroraLiquidGlassTint /
            opaquePage / AuroraNoteText  ← 读同一份适配结论
──────────────────────────────────────────────
更新       内置下载安装 : OkHttp(IO) → cache/updates → FileProvider → 系统安装器
           浏览器安装   : ACTION_VIEW(downloadUrl)
分配       PINNED_HOME_CARDS → 主页固定卡；其余分区按 v68 规则
```

## v70 分配终版与视觉适配

```
分配   homeSlots(all) = all           → 主页承载全部功能分区
       featureSlots(all) = all(只读)  → 功能页只生成索引，不渲染卡片
       点击索引 → requestSlot → animateToPage(0) → animateScrollToItem → consumeSlot
视觉   sample(壁纸) → Adaptation(luminance, tint)（IO，去重）
       ├ surfaceColors  → 卡面 / 页头（背景主色 72% 基底）
       ├ rimColor       → 所有描边（同系低 alpha，0.6dp，无白边）
       ├ cardAlpha/scrim→ 通透度与根底
       └ ink/subInk     → 文字对比
```
