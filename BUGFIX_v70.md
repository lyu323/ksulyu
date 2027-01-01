# v70 · 全部功能回主页 / 白边清除 / 背景真适配

用户反馈三处（截图 115）：
1. 画圈的「驱动与授信状态」「核心状态」「资源与说明 / 仓库与更新」还在「功能」页，没搬到主页；
2. 白色边框全都在；
3. 卡片没有自动适配自定义背景图。

## 一、画圈没搬主页的真因与修法

v68/v69 的自动分配规则是 `HOME_SLOTS={authorize,hardware}`，其余分区一律归 FEATURE；
v69 只把「快捷功能 / 设备与安全信息」两张卡摘到主页，kernel / status / extras
三个分区（也就是截图里画圈的全部内容）仍留在功能页。这是分配规则本身的问题，
不是渲染漏卡。

**v70 改规则**：
- `Policy.homeSlots(all) = all` —— **所有功能分区都在主页**，一张不留在功能页
- `Policy.featureSlots(all)` 在有 FEATURE 目的地时返回同一份分区，但只作为**索引条目**
- `FeaturePager` 重做：不再调用 `AuroraSectionBody`、不渲染任何功能卡，
  改为按 Blueprint 自动生成「编号 + 标题 + 提示 + 前往」索引；
  点击 → `AuroraMainViewModel.requestSlot(slot)` → 回主页 → `LazyListState.animateScrollToItem`
  → `consumeSlot()`，状态驱动、不在 UI 层直接持有别人的列表状态
- 三栏导航「主页 / 功能 / 设置」保留，功能页从「第二堆卡」变成「主页分区快捷索引」；
  索引由架构自动生成，仍符合「自动分配哪个栏对应哪些功能」
- v69 的 pinnedCards 搬运逻辑退役（全部卡本就在主页），避免重复渲染

补偿：主页重新变长后可走功能页索引直达分区，不必一路下滑；每分区仍是独立
LazyColumn item 的懒装配（v65 保留），不会一次性组合全页。

## 二、白边清除

白色描边的来源收敛到三处：`AuroraV2Surface.border(1.dp, s.rim)`（所有卡片壳）、
`AuroraBadge` / `AuroraIconTile` 的小 border、Deck 的 `style.line` 细线；
页头 `AuroraV2Header` 还是不透明 `s.cardTop/cardBottom` 白块。

- 新增 `AuroraWallpaperAdapt.rimColor(base, dark)`：自定义壁纸下用**背景主色同系**
  的低 alpha（0.20）描边，宽度 1dp → 0.6dp；无自定义图也把 alpha 再降一档
- 卡片、徽章、图标块、Deck 细线、页头分隔线全部改走 `rimColor`
- 页头背景改 `surfaceColors` + 与卡片同源的 `cardAlpha`，不再是白色实块
- Deck 标题 / 提示文字改 `ink` / `subInk` 自适应色，深壁纸不再白字糊在图上

## 三、背景真适配（不只是「混 18%」）

v69 的 `blendTint` 只把背景主色混进玻璃 18%，卡片基底仍是 82% 纯白，
根底 scrim 又盖了一层主题色雾 —— 肉眼看就是「白卡没变、背景没适配」。

- 新增 `surfaceColors(baseTop, baseBottom)`：自定义图下卡面**以背景主色为 72% 基底**，
  按亮度轻微提亮/压暗，只保留 28% 原主题色；`cardAlpha` 继续按亮度控制通透度
- 根底 scrim 在自定义图下直接用 `adapt.tint`（背景主色本身），不再叠主题色雾；
  scrim alpha 压到 0.12~0.44 区间
- `AuroraWallpaperAdapt.sample` 加结果去重：首页与二级页都会调用
  `AuroraStaticBackdrop`，亮度差 <0.01 且主色相同则不写 StateFlow，避免无谓重组
- 适配状态现在真实驱动：根底 / 全部卡片壳 / 页头 / Deck / 徽章 / 图标块 /
  二级页背板 / 功能页索引卡，覆盖所有相关界面，不只是首页

## 四、架构与继续完善

- `AuroraMainViewModel` 新增 `targetSlot` / `requestSlot` / `consumeSlot`，
  重算蓝图与能力变化时保留跳转请求与诊断文本，不丢事件
- 索引跳转纯 MVVM 状态驱动：FeaturePager 只发意图，HomePagerMiuix 观察并执行滚动
- 文字密度：`AuroraNoteText` 继续用于索引卡说明、功能页头部、更新卡 changelog；
  功能按钮与入口一个不收
- 架构报告链（NavArch.report / WallpaperAdapt.report / 设计页 / 完整诊断）对齐 v70

## 五、边界

- 内置下载安装、双轨调度、电源态、导航栏目的地表、root 态布局均保持不变
- 卡面融色与描边同系为渲染参数（主色 72%、描边 alpha 0.20、宽 0.6dp），
  真机观感与文字对比仍需用户确认
- 索引跳转依赖 pager 第 0 页为 HOME（由 Destination.HOME.pageIndex=0 单点保证）
