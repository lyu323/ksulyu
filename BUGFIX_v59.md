# v59 检查与修复清单 · 全部架构重设计

## 一、新的底层系统架构：`AuroraRuntime`（七层单一运行时容器）

v57/v58 是六个平铺 object（能力 / 门控 / 启动 / 采样 / 内核 / 诊断），彼此靠
约定协作。v59 收敛为**一个 Runtime**，内含七层，`AuroraSystem` 退化为兼容门面
（只委托，不持有状态）：

| 层 | 实现 | 关键变化 |
|---|---|---|
| 能力层 | `Runtime.Capability` | 不可变快照 L0~L3，唯一真值定义 |
| 门控层 | `Runtime.Gate` | 写动作判定 / 状态文案 / 状态色 |
| 生命周期层 | `Runtime.Lifecycle` | 单次引导 **失败可重试**（见 bug 1） |
| 帧调度层 | `Runtime.Frames` | 有界帧观测（32 条）+ 统计，真实接入诊断路径 |
| 缓存层 | `Runtime.Cache` | **键控只读值对象，命中真正短路探测** + 命中统计 |
| 内核层 | `Runtime.Kernel` + `AuroraKernelArch` | 指纹键与矩阵索引 |
| 诊断层 | `Runtime.Diagnostics` | 一份报告聚合七层 + UI + 流畅度 + 词条 |

## 二、系统 UI 架构：`AuroraRenderPolicy`

把"页面怎么被选中、怎么被挂载"从 `AuroraSection` 抽成可测试的纯策略层：
令牌 → 注册 → 壳 → 选择 → 内容 → 文字 → 流畅度 七层清单，
`resolveLabel` / `shouldMount` / `needsReResolve` 纯函数，`report()` 可复制自检。
设计页升级为 **系统架构 · v59** 四个分页：运行时 / UI 架构 / 流畅度 / 观测。

## 三、App 流畅度架构：`AuroraFrameArch`

帧预算 16.67ms / 启动 300ms / IO 8ms；5 条重组抑制、5 条 IO 合并、
5 条渲染策略、4 段启动路径全部数据化。与 Runtime.Frames 配合：
「复制架构摘要」与「复制完整诊断」两条真实路径记录耗时，观测页与流畅度报告可见
均值 / 超预算次数——**不是只写在文档里的策略**。

## 四、查到并修的真 bug

| # | 问题 | 修复 |
|---|---|---|
| 1 | `AuroraSystem.bootstrap()` 把 `bootstrapped=true` 放在 `refresh()` **之前**，调用一旦抛异常就永远不再重试 | `Runtime.Lifecycle` try/catch，失败复位标志、记录原因、累计尝试次数 |
| 2 | v58 的 `Sampling` 缓存**只用于展示**：`recommended()` / `fullReport()` 每次仍跑 `AuroraLkmLocal.detect()` | 新增唯一入口 `detectCached()` 走 `Runtime.Cache.getOrPut`，命中复用 Detect 值对象；命中/未命中可观测 |
| 3 | `Diagnostics.fullReport` 里 `systemReport()` 已拼内核矩阵，又调 `AuroraKernelArch.fullReport()` 拼一次再用 `substringAfter` 丢弃，且内部再 detect 一次 | 抽出 `localReport(context)` 只生成本机段；完整内核诊断与系统诊断共用 `detectCached` |
| 4 | `AuroraSection` 用 `firstOrNull{...} ?: first()` 解析选择态，**不回写调用方**，能力切换后 `selectedLabel` 与实际渲染页长期不一致 | `AuroraRenderPolicy.resolveLabel` + `LaunchedEffect` 同步，`shouldMount` 单页挂载 |
| 5 | 新架构页初版又出现两个内容完全相同的 Composable（`AuroraArchChip` / `AuroraArchAction`） | 合并为委托调用 |

另做了全包 Compose 符号 ↔ import 一致性扫描与括号平衡检查，无缺失项
（v57 漏 `remember`、v58 `ifEmpty` 类型推断都曾让发布链失败，这轮提前拦住）。

## 五、配套词条模块 v1.12.0

**真 bug**：`plan()` 的「配置牵制项」硬编码 7 组、「通用排查方法」硬编码 6 步，
而 `conflicts.tsv` 已 9 组、`route.tsv` 已 7 步——查配置清单看到的是过期子集，
与 `conflicts` / `route` 子命令自相矛盾。现两段直接读 tsv，单一数据源。
新增 `arch` 四层架构自检；门禁加 4 条断言；usage / case 扩到 21 个，回归通过。

## 六、未改动的已知边界（非 bug）

- GKI 内核镜像不内置进 APK：按机型/KMI 编译，刷入属高风险不可逆操作；
  APK 内仍是 18 份匹配证书 `.ko`（9 KMI × 2 架构）。
- 本仓库 ksud 无 `Kpm` / `temporary-root` 变体，两张卡真机默认"不支持/只读"。
- `AuroraRootState.watchAuthorization()` 在 4 秒内每 500ms 重探一次，属上游
  授权弹窗异步设计，本轮未改动，仅在流畅度报告中标注为"启动单次"之后的既有路径。
- 帧预算与观测为策略约束与点采样，**不代表真机逐帧测量 / 长时间续航验证**；
  文档方案仅供技术学习与自查定位，本地自查 ≠ 检测器结果。

## 七、发布链编译修复（本轮实测）

首次 v59 发布链 `:app:compileReleaseKotlin` 报两处：
- `AuroraDesign.kt:211` `MutableIntState` 无法作为 `var` 委托 → 缺
  `androidx.compose.runtime.setValue` import（`getValue` 已有）
- `AuroraRenderPolicy.kt:32 Missing return statement` → `resolveLabel` 是块体函数，
  末行 `resolved to (...)` 是裸表达式，需显式 `return`

两处已修，并额外做了「块体函数末行」「by remember 的 getValue/setValue」全包扫描；
临时诊断工作流与日志已从仓库清理，不作为交付内容。
