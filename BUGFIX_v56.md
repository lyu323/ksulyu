# v56 检查与修复清单 · 新架构 UI

## 一、UI 架构重做（本轮主项）

此前 `AuroraHubCard` 是 root / 非 root **两套并列实现**：各写一份状态行 + 可读底板 +
`LazyRow` 标签 + `when` 映射，约 90 行重复；设计常量（22/18/13/9/7/12/4dp、三色）
散落在每张卡里。v56 拆成三层：

| 层 | 文件 | 职责 |
|---|---|---|
| 设计系统 | `AuroraDesign.kt` / `AuroraTokens` | 圆角、间距、字号、色板、标签渐变集中一处 |
| 统一壳 | `AuroraSection` | 状态行 + 横滑标签 + **单页挂载**，选择态由调用方按标签持有 |
| 声明式注册表 | `AuroraHubSpec` | 10 个页面一处登记，按能力 `filter` 出 root 6 页 / 非 root 9 页 |
| 单一状态源 | `AuroraHubCard` | 只负责取能力、算状态文案、持有 `selectedLabel` |

新增「设计」页 `AuroraArchitectureCard`：把新架构本身做成可见、可复制的自检卡
（令牌数值、外壳/注册/选择/文字/性能口径、架构摘要一键复制），root 与无 root 都能进。

## 二、顺带修掉的真 bug

| # | 问题 | 修复 |
|---|---|---|
| 1 | `var tab by remember { mutableIntStateOf(0) }` **分别写在 if 的两个分支里**：`cap.root` 变化时 Compose 销毁旧分支的 remember，选择态被重置 | 选择态提到函数顶层单一持有 |
| 2 | 下标 `tab` 在两套长度不同的标签列表间共用：非 root 第 6 页「路线」→ 获得 root 后 `coerceIn` 到末页，静默串到别的卡 | 改为按**标签名**持有；找不到时回退首个，能力切换不串页 |
| 3 | `AuroraWirelessAdb.secureSettingsGranted(context)` 直接写在组合里，每次重组都做一次跨进程查询 | `remember(cap.shizuku, cap.root)` 缓存，能力变化才重取 |
| 4 | `when (current)` 把入口映射硬编码在两处，新增页面要改三处 | 注册表 `content` lambda 直接挂载，只登记一次 |

报告 / 配置清单 / 词条库 / 通道释义 / 排查路线 / AppProfile / KPM 等全部既有功能保留，
未改导航、ViewModel、`Natives`、`jni.cc`、`cli.rs`，未引入任何新依赖或写动作。

## 三、配套词条模块 v1.9.0

`appendix()` 函数体内嵌着一份完整的 `channels()` 定义和一个参数 case，末尾又有一份独立
定义与全局分发（前几轮插入新函数时定位错了位置）。POSIX sh 允许在函数被调用时再定义函数，
`appendix` 的 `$1` 又恰好是 a/b/c，所以 19 个子命令回归全绿、**表面完全无症状**，
但结构极脆弱。现拆为 `appendix()` 干净参数 case + 顶层单份 `channels()`；
门禁新增函数不重复 / 不嵌套 / channels 单定义 / appendix 段纯净等 5 条断言，
修复后 19 子命令全量回归退出码全 0、输出行数与修复前一致。

## 四、未改动的已知边界（非 bug）

- 本仓库 ksud 无 `Kpm` / `temporary-root` 变体，内核侧需 `CONFIG_KPM=y`，
  两张卡在真机默认显示"不支持/只读"，属硬边界。
- 文档方案仅供技术学习、环境研究与自查定位；通道释义由社区实测整理，文档未给缩写表；
  本地自查 ≠ 检测器结果。
