# v83 · 官网 / 上游版本与源码核对，及补齐结果

核对日期：2027-01-03；来源为官方 GitHub Releases/Commits 与 kernelsu.org 文档。

## 一、有没有新版本
- **官方 tiann/KernelSU 最新稳定版仍是 v3.3.2**（2026-12-12，APK `KernelSU_v3.3.2_32767-release.apk`）。
  本项目自 v3.3.2 起即基于该版本，**没有更新的官方稳定版可升**。
- 官网 kernelsu.org 的「如何构建 KernelSU」已标注「仅供存档参考，不再维护更新」；
  v3.0 后放弃 GKI 镜像模式官方支持，推荐 `Ylarod/ddk` 构建 LKM —— 与本项目内置
  18 份 LKM（9 KMI × 2 架构）的路线一致。
- KernelSU-Next 的 v3.4.0 属第三方 Next 分支，不是 `tiann/KernelSU` 官方版本，不并入。
- 本仓库 Release 最新为 v3.3.2-aurora.83；更新检查仍指向本仓库 Release。

## 二、有没有新源码
`compare/v3.3.2...main`：**main 领先 25 个提交**（manager / ksud / kernel / ci / docs），
并非新版本发布，属于 v3.3.2 之后的开发分支改动。逐条核对后的落地状态：

| 上游提交 | 内容 | 落地 |
|---|---|---|
| 64b69190 | ksud, manager, ci: android17-6.18 LKM 按 KMI generation 构建 | **已补齐** BootKernelVersion.kt |
| 0bd0e288 | Restrict pager navigation when unavailable | 本仓库已由 AuroraNavArch 双轨门控，等价覆盖 |
| ce95174b | WebUI 包查询包含 hasCode=false | 需重构 SuperUserRepository / ViewModel / KsuPm，风险高，未合并 |
| 747fc27a / 06932810 | Miuix 升级 0.9.5-rc07 / rc08 | 会牵动全部 Miuix UI 组件，未合并 |
| 0c92351d / bdba5bb5 / 11cfc232 | WebUI 桥接与回调载荷修复 | 依赖上游 WebUI 重构链，未合并 |
| 其余 16 条 | kernel / ksud / ci / docs | 需 DDK 与真机验证，管理器 APK 单独合并无意义 |

### 已补齐的源码：BootKernelVersion KMI generation
上游 `64b69190` 的 `manager/.../core/tasks/BootKernelVersion.kt` 增量已等价落地：
- `kmiRegex` 增加可选 `-(generation)` 捕获组
- 新增 `kmiGenerations`（`android17-6.18 → [5, 6]`）与 `formatKmi()`
- `parseKmi()` 改用 `formatKmi()` 产出 `<kmi>-kg<generation>`

这与本项目 `assets/lkm` 内置矩阵里的 `android17-6.18-kg5` / `-kg6` 两份资产精确对齐，
`ExtractImage` / `Payload` / `KsuCli` 三处调用方读到的 KMI 现在能命中对应 LKM。

## 三、功能区 UI 重新设计
新增 `AuroraFeatureDeck.kt`（`AuroraFeatureHeader` / `AuroraFeatureDeck` / `AuroraUpstreamSync`），
功能页不再沿用主页 v62 的「标题 + 提示行 + 细线 + 平铺」：
- 极淡染色分区面板 + 左侧强调色条 + 几何色点，右上角只显示卡片数
- 无描边、无阴影、无折叠、无编号文字、无长提示；卡片全部直接渲染
- 页头显示 `上游 v3.3.2 · main +25 · N 分区`，与 `AuroraUpstreamSync` 单一数据源
- `AuroraUpstreamSync.report()` 已接入设计页「复制完整诊断」

## 四、如实边界
上游 25 个开发分支提交**未全量合并**；Miuix 升级、WebUI 重构、内核/ksud 侧改动需要
DDK 与真机验证，且本仓库 UI 已深度改版，强行合并会破坏现有架构。本次补齐的是
可直接落地且与内置 LKM 矩阵对齐的部分，以及官网/上游版本状态的核对结论。
