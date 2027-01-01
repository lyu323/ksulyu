# v60 检查与修复清单 · 新底层调度与双 UI 架构

## 一、新底层系统架构：`AuroraRuntime` 扩到十层

v59 是七层单一运行时容器，v60 新增调度层、UI 风格层、UI 架构层，并把
缓存命中计数改成原子累加。十层：能力 / 门控 / 生命周期 / 帧调度 / 缓存 /
调度 / 内核 / 诊断 / UI 风格 / UI 架构。`AuroraSystem` 仍为纯委托兼容门面。

`Runtime.Scheduling` 只做解析与索引，策略本体在 `AuroraPerfScheduler`；
`Diagnostics.systemReport` 现在会内联流畅度、性能调度、UI 风格与双架构四份报告，
复制一份完整诊断即自包含。

## 二、性能调度架构：`AuroraPerfScheduler`（root / 无 root 双轨）

| | root 轨道 | 无 root 只读轨道 |
|---|---|---|
| 通道 | ksud / 内核 supercall / Rust 引擎 sysfs | Shizuku binder / secure settings / 本地只读信号 |
| 写动作 | 允许，需二次确认 | **禁止** |
| 并发 | 2 | 1 |
| IO 预算 | 8ms | 4ms |
| 基准间隔 | 1000ms | 3000ms |
| 默认档 | 均衡 | 只读 |

四档：流畅（间隔 ×0.5 / 预算 ×1.5）、均衡、省电（×2 / ×0.75）、只读（×3 / ×0.5）。
**轨道由能力硬门控，档位只改采样频率与预算，不能把无 root 提权成 root**；
`resolve()` 返回不可变 `Plan`，`shouldSample` / `withinBudget` 为纯函数。
真实接入点：HubCard 状态行显示档位、设计页「调度」分页、完整诊断报告。

## 三、新 UI 界面风格与双 UI 架构：`AuroraUiScheme`

两套**真正不同**的视觉风格，由能力选择，不再是同一玻璃底改两行字：

- **深空极光**（root 后）：高对比双层强调色渐变、22/18/13dp 紧凑圆角、9dp 间距、面板浓度 0.08
- **晨雾纸感**（无 root）：低饱和单色雾面、26/20/15dp 大圆角、12dp 留白、面板浓度 0.055

`AuroraSection` 现在接收 `Style`，圆角 / 间距 / 色板 / 标签渐变全部按风格取值；
两套 `Architecture` 各自定义默认页、标题、分层清单、交互边界与调度口径：

| | 内核态 UI 架构 | 只读态 UI 架构 |
|---|---|---|
| 默认页 | 隐藏 | 调试 |
| 标题 | 环境工具 | 工具中心 |
| 注册过滤 | `!noRootOnly` | `!rootOnly` |
| 交互 | 一键隐藏 / 内核矩阵 / Profile / KPM | 授权引导 / 只读自查 / 配置清单 |
| 调度 | 内核 root 轨道 · 均衡档 | 无 root 只读轨道 · 只读档 |

设计页升级为 **系统架构 · v60** 六分页（运行时 / UI 架构 / 流畅度 / 调度 /
风格 / 观测），新增「复制调度报告」「复制 UI 风格」等入口。

## 四、查到并修的真 bug

| # | 问题 | 修复 |
|---|---|---|
| 1 | `AuroraHubCard` 的 `selectedLabel` 初始值写死「隐藏」，无 root 时该页不可见，首帧必然走一次回退解析并回写 | 默认页由 `AuroraUiScheme.architecture(root).defaultPage` 决定，无 root 直接落在「调试」 |
| 2 | `Runtime.Cache` 的 `@Volatile Int` 上 `hits++` / `misses++` 非原子，多线程同时探测会丢命中计数；`map[key]=created` 也会覆盖并发写入 | 改 `AtomicInteger` + `putIfAbsent`，返回最终值 |
| 3 | `plan()`（模块侧）最小栈仍 case 硬编码，与新增四型设备数据表可能漂移 | 抽 `tiers.tsv`，plan 与 `tiers` 共用 |
| 4 | 模块 `check()` 的 `vold 隔离属性` / `vbmeta 状态` 在属性为空时输出空值（`getprop` 失败也返回 0，`||` 兜底不触发） | 两处 `grep -v '^$' \|\| echo 未知` |
| 5 | 架构层数文案在 Runtime / Design / System 之间写「七层 / 八层」不一致 | 统一为十层并列出分层清单 |

全包做了 Compose 符号 ↔ import 一致性、括号平衡、块体函数末行与委托扫描，
无缺失项（v57 漏 `setValue`、v58 `ifEmpty`、v59 缺 `return` 都曾让发布链失败）。

## 五、配套词条模块 v1.13.0

新增 `tiers.tsv`（四型设备 × 最小栈 / 密钥 / KPM / 复测要求）与 `tiers` 子命令；
`plan` 最小栈改读数据表；修 `check` 两处空值；WebUI 补 3 个入口；
门禁加 5 条断言；usage / case 扩到 22 个，全量回归通过。

## 六、未改动的已知边界（非 bug）

- GKI 内核镜像不内置进 APK：按机型/KMI 编译，刷入属高风险不可逆操作；
  APK 内仍是 18 份匹配证书 `.ko`（9 KMI × 2 架构）。
- 本仓库 ksud 无 `Kpm` / `temporary-root` 变体，两张卡真机默认"不支持/只读"。
- 调度间隔 / IO 预算 / 帧预算是**策略约束**，不是真机逐帧测量；
  未做长时间续航、帧率对比与逐页滑动手感验证。
- 文档方案仅供技术学习与自查定位，本地自查 ≠ 检测器结果。
