# v76 · 分区搬到功能页 / 设置项恢复 root 门控 / 功能页 UI

## 1. 00 授权路径 / 02 工具中心 / 03 内核与直达 搬到「功能」页
`AuroraNavArch` 的自动分配改为：只读态（有 FEATURE 目的地）把
`authorize / tools / kernel` 三个 slot 交给功能页，主页只保留
硬件 / 核心状态 / 资源与说明，解决「一直下滑」。
功能页不再渲染索引卡，改为按同一份 slot 表装配**真实功能卡**：
新增 `AuroraSectionContent`（分区装配唯一事实来源），主页与功能页共用；
`HomeActions` 抽为 `rememberHomeActions` 单一构造点。
内核态无 FEATURE 目的地，主页仍显示全部功能，不受影响。

## 2. 设置项按原来的 root 门控改回
`SettingsMiuix.kt` / `SettingsMaterial.kt` 回退到 v74（v65 原版）形态：
App Profile 模板、传统 SU 命令支持、卸载模块（内核级）、隐藏 SELinux
修改、SU 日志、ADB Root、Shell SU 仅 ADB、软重启、默认卸载模块、
Web 调试、自动越狱、卸载管理器、模块检查更新等恢复 `KsuIsValid`
包裹，即 root（内核态）下显示；撤销 v75 的无条件展开。

## 3. 功能页 UI
- 顶部按 statusBars inset 起排，「功能」标题不再与状态栏时间重叠
- 去掉冗长副标题与「前往 ›」索引卡、左侧竖条；标题下只留分区数
- 真实 Deck 卡片填满页面，底部大片空白消失；间距按 AuroraShellV2 令牌统一

保留：v75 的背景层清空、v74 阴影删除、三项导航栏、双轨调度与耗电架构。
