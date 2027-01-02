# v81 · 功能区整合 / 状态卡改名 / 重复入口清理与 bug 检查

## 1. 画红色的「打开模块仓库」搬到功能区
主页 extras 分区不再挂 `AuroraBuiltinModulesCard`，Material 平铺首页同样移除；
新入口与三项仓库直达一起进入「功能」页整合卡。原卡函数（已无调用）删除，不留死代码。

## 2. 画绿色的「主题设置」主页删除
`AuroraExtrasCard` 里 `aurora_extras_palette` 行删除。设置页的
`settings_theme`（Miuix 与 Material 两套都在）**未改动**，功能不丢。

## 3. 画紫色的三项全部整合进功能区
主页「更多功能」删掉：检查仓库更新 / 打开最新 Release / 官方上游 Release。
新增 `AuroraFeatureResourcesCard`：一张紧凑卡列出这三项 + 打开模块仓库，
无大标题、无副标题，挂在「功能」页 kernel 分区（内核与直达）。

## 4. 诊断台改「状态」+ 功能区诊断台删除
- `AuroraCoreV2.assemble`：headline 统一 `状态`，chrome `AURORA / 状态`（原 root/只读两套名）。
- 功能页 kernel 分区删 `AuroraDriverStatusCard(blueprint)`；主页页头 `AuroraV2Header`
  仍是 `AuroraDriverStatusCard(blueprint)` 综合卡，两处不再重复。
- 综合卡复制报告标题、注释与 `auroraV2ShellReport` 文案同步改名。

## 5. 检查中抓到并修掉的真 bug（本轮自己引入的，推送前拦下）
**root 态功能入口全丢**：整合卡若只挂「功能」页，由于 root 态 `ROOT_DESTINATIONS`
不含 FEATURE，而主页三/四项已删，检查仓库更新 / 最新 Release / 上游 Release /
模块仓库四个入口在 root 态会彻底消失。
修复：`if (!blueprint.nav.hasFeature) AuroraFeatureResourcesCard(...)` 挂回主页
（Miuix 与 Material 平铺首页都做），只读态仍严格按用户要求只在「功能」页。

另修：`AuroraDriverStatusCard` 中 `cap.kernelRoot || cap.root && cap.kernelRoot`
等价于 `cap.kernelRoot` 的冗余布尔式；Material 平铺首页一行错位缩进；
清理 3 个无调用 import 与过时注释。

## 6. 核验
括号 / import 使用 / 字符串引用扫描全绿；导航目的地表、分区 slot 装配、
MVC、双轨调度、电源态、v77～v80 修复全部保留未动。
