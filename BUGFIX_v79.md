# v79 · 界面风格切换导航栏修复 / 内置模板删除 / 工具中心与卡片精简

## 1. 切「精简界面」等风格后冒出「超级用户 / 模块」+ 标题错位（真因）
`AuroraFrames.kt` 的 `frameTabs()` 硬编码 4 项（主页/超级用户/模块/设置），
5 套新框架（原生 / 经典 / 玻璃 / 影院 / 精简）共用；而 `MainActivity` 在
`AuroraUiStyle.isNewFrame` 为真时走这些框架，绕开了已经接好双轨策略的
四个底栏 / 侧栏组件。于是无 root 切任一界面风格都回到 4 项栏。
同时框架标题用 `tabs.getOrElse(selectedPage)` 把**真实 pageIndex 当标签下标**：
功能页 pageIndex=1 → 取到「超级用户」，出现「标题超级用户、内容功能页」。

修复：
- `frameTabs()` 改由 `AuroraNavArch.current().destinations` 生成（root 4 项 / 只读 3 项）。
- 5 套框架统一算 `position = nav.positionOf(selectedPage)`，高亮用 position、
  点击用 `nav.pageAt(i)` 传真实 pageIndex、标题按 position 取值。
- 设置页框架标题留空，避免与页内「设置」大标题上下重复。
- `MainActivity` 的 badges 由 `navPolicy.destinations.badgeIndex` 生成，与标签同序。

## 2. 内置模块模板
`AuroraBuiltinModulesCard` 删除 3 条 module.prop 模板复制行（诊断增强 / 极光主题 /
策略示例）、模板数据与长副标题，只留「打开模块仓库」。

## 3. 工具中心右滑问题
`AuroraSection` 的标签从 `LazyRow` 横滑（最后一项被裁掉一半、必须右滑）
改为每行 4 个等宽自动换行网格，全部标签完整可见。

## 4. 密密麻麻的文字
- `AuroraWirelessAdbCard`：删 3 段长说明，保留状态行 / 操作按钮 / 按需展开的配对步骤。
- `AuroraShizukuCard`：删副标题，「温度通道」行简化为「通道 · N 节点」。
- `FeaturePager` 头部去掉分区计数行；只读态分区 hint 缩短；Deck hint 字号 9→10sp。

## 5. 其他检查
括号配对全绿；`AuroraDesign` 的 LazyRow / itemsIndexed imports 仍被「设计」页分页使用；
MVC、双轨调度、电源态、导航栏目的地表、v77/v78 修复全部保留。
