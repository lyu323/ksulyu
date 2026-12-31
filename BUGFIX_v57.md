# v57 检查与修复清单 · 底层系统架构

## 一、新的底层系统架构（本轮主项）

v56 收敛的是 **UI 层**（设计系统 / 统一壳 / 声明式注册表），但能力判定与启动链
仍散在 Composable 里。v57 新增 `AuroraSystem.kt` 作为**底层四层单一入口**：

| 层 | 实现 | 职责 |
|---|---|---|
| 能力层 | `AuroraSystem.Capability` | 不可变快照（L0 只读 ~ L3 内核 root），含通道描述 |
| 门控层 | `AuroraSystem.Gate` | 统一"能否执行写动作"、状态文案、状态色判定 |
| 启动层 | `AuroraSystem.bootstrap()` | 双检锁单次刷新能力 + 注册授权监听 |
| 采样层 | `AuroraSystem.Sampling` | 纯判定：设备类型 / 能力变化才重算，不持有状态 |
| 诊断层 | `AuroraSystem.Diagnostics` | 同步系统报告 + suspend 完整诊断（能力→词条→通道→架构一次聚合） |

`AuroraSystem.LAYERS` 把分层清单也做成数据，设计页直接遍历展示，不再硬编码说明文本。
底层不持有 Context、不执行 shell、不联网、不引入新依赖；UI 层只取快照并展示。

接入点：`AuroraHubCard` 的状态文案/门控/启动全部改走 `AuroraSystem`；
「设计」页扩展成「系统架构 · v57」，新增能力等级、门控结论、启动状态、六层清单，
并把「复制架构摘要」升级为两个入口：架构摘要、**复制完整系统诊断**（IO 线程做一次
只读词条评估后与系统报告合并，只在用户主动点击时执行）。

## 二、顺带修掉的真 bug

| # | 问题 | 修复 |
|---|---|---|
| 1 | `AuroraChunqiuHideCard` 同时有 `LaunchedEffect(Unit){ refresh(); ... }` 和 `LaunchedEffect(device, cap.root){ refresh() }`：Compose 首次进入组合时**两个 effect 都会启动**，一次完整只读探测（35 组信号、含 shell）被跑两遍 | 去掉 Unit effect 里的 `refresh()`，只保留第二个；首次组合它必定执行一次 |
| 2 | `AuroraRootState.refresh()` 在 HubCard 与 HideCard 各调一次，`watchAuthorization()` 也重复注册 | 收敛到 `bootstrap()` 双检锁，全进程单次 |
| 3 | 状态文案（root / Shizuku / adb 组合）在 HubCard 手写一个 `when`，HideCard 又判一次 `cap.root`，口径可能漂移 | 统一走 `AuroraSystem.Gate.statusText()` / `reason()` |
| 4 | `AuroraHubSpec.summary()` 写死「（v56）」且架构行没提底层层 | 去掉版本标记，补 `AuroraSystem` 底层四层 |

既有功能全部保留：词条库 80 条、35 组只读信号、通道释义、排查路线、配置清单、
AppProfile / KPM 命令面、隐藏环境与一键刷入。未改导航、ViewModel、`Natives`、
`jni.cc`、`cli.rs`，未引入新依赖或写动作。

## 三、配套词条模块 v1.10.0

新增 `system` 结构自检子命令（一键汇总版本 / 158 词条 / 附录 A/B/C / 15 通道释义 /
6 实测映射 / 6 配方 / 9 牵制 / 7 路线 / 函数与分发登记数）；修其初版引用未定义的
`$MODPROP` 导致版本行输出空（改用 `$MODDIR/module.prop`）；门禁加 2 条断言，
usage 声明与 case 分发同步扩到 20 个，集合一致性断言继续生效；20 子命令全量回归通过。

## 四、未改动的已知边界（非 bug）

- 本仓库 ksud 无 `Kpm` / `temporary-root` 变体，内核侧需 `CONFIG_KPM=y`，
  两张卡在真机默认显示"不支持/只读"，属硬边界。
- 文档方案仅供技术学习、环境研究与自查定位；通道释义由社区实测整理，文档未给缩写表；
  本地自查 ≠ 检测器结果。

## 五、发布链编译修复（本轮实测）

首次 v57 发布链 `:app:compileReleaseKotlin` 报
`AuroraDesign.kt:195 Unresolved reference 'remember'`：设计页新增的
`remember(cap.shizuku, cap.root)` 缓存没补 `androidx.compose.runtime.remember` 的 import
（只加了 `rememberCoroutineScope`）。已补齐，并对 aurora 包全量做了一遍
「常用 Compose 符号 ↔ import」一致性扫描，无其他缺失项。
临时诊断工作流与日志已从仓库清理，不作为交付内容。
