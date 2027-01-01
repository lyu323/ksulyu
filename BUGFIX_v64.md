# v64 检查与修复清单 · 无 root 导航栏缺失 + 性能与功能完善

## 一、核心真因：无 root 时导航栏整条链都没了

用户要求「root 权限有导航栏、没有 root 权限也有导航栏」。逐文件核对后发现
v63 及之前**无 root 状态下根本没有任何导航栏，且无法切页**，三处叠加：

| 位置 | 问题 |
|---|---|
| `BottomBarMiuix.kt:54` | `val fullFeatured = Natives.isFullFeatured(); if (!fullFeatured) return` —— 无 root 直接不渲染底栏 |
| `BottomBarMaterial.kt` | 同样的 `if (!fullFeatured) return` |
| `MainActivity.kt:410/415` | `glassRailState` / `materialRailState` 只在 `isFullFeatured` 时创建；无 root 时 rail 分支只渲染 `pagerContent`，侧栏也不渲染 |
| `MainActivity.kt:436` | `userScrollEnabled = isFullFeatured` —— 无 root 连 pager 手势都被禁 |

结果：无 root 时底栏无、侧栏无、手势无，**四个页面只能靠首页内部入口跳转**。
之前把 `isFullFeatured` 当"要不要画导航栏"的开关，是个架构性错误：
它只该决定"能不能读内核数据 / 能不能显示角标"，不该决定"有没有导航"。

## 二、新架构 `AuroraNavArch`（双轨导航栏契约）

两条轨道**都提供 4 个目的地、都要求导航栏可见、都允许手势切页**，
区别只在数据侧：

| | 内核态导航 | 只读态导航 |
|---|---|---|
| 目的地 | 4（全开） | 4（全开） |
| 角标 | 读 allowlist / 模块状态 | 关（不跑任何角标 IO） |
| 昂贵页面加载 | 允许 | 跳过应用列表 / 模块列表 fetch |
| rail 状态 | 创建 | 创建 |

`Policy` 是真实执行契约，接入点：
`MainActivity`（railStateEnabled / pagerGestureEnabled / badgeEnabled）、
四个导航栏 Composable（barVisible / badgeState）、
`SuperUserPager` / `ModulePager`（heavyPageLoads）、
`AuroraCoreV2.Blueprint` / 完整诊断 / 设计页 / 首页页头（策略报告与状态行）。
能力来源统一用 `Natives.isFullFeatured()`，不依赖可能尚未刷新的 StateFlow。

## 三、性能优化（本轮实测代码路径）

1. **只读态跳过最贵的一次 IO**：无 root 点进「超级用户」不再扫全量应用列表，
   「模块」页不再 `fetchModuleList()` / `refreshOnResume()`；
   `refreshEnvironmentState()` 与偏好初始化保留（轻量，只读安全）。
2. **角标计数缓存**：`moduleUiState.modules.count { enabled }` 与
   `updateInfo.count { downloadUrl 非空 }` 改 `remember(uiState) + derivedStateOf`，
   不再每次重组扫两遍列表。
3. **策略对象缓存**：`navPolicy` 用 `remember(isFullFeatured)`，避免每次重组构造。
4. **沿用 v63 调度契约**：只读轨道 9000ms 采样、监控角标同源显示，
   不与导航栏策略冲突。

## 四、修的真 bug / 完善项

| # | 问题 | 修复 |
|---|---|---|
| 1 | `BottomBarMiuix` / `BottomBarMaterial` 无 root 直接 return | 改由 `navPolicy.barVisible` 门控，两轨恒 true |
| 2 | railState 绑死 `isFullFeatured`，无 root 无侧栏 | 改绑 `navPolicy.railStateEnabled` |
| 3 | `userScrollEnabled` 绑死 `isFullFeatured`，无 root 无法滑动切页 | 改绑 `navPolicy.pagerGestureEnabled` |
| 4 | 导航栏出现后，无 root 切页会触发昂贵加载 | `heavyPageLoads` 门控两个重 Pager |
| 5 | 只读态仍可能拿到角标状态 | 四个导航栏统一收敛 `badgeState` |
| 6 | 架构层数文案十二/十三不一致 | 统一十三层并列出分层清单 |

全包做了 Compose 符号 ↔ import、括号平衡扫描；
本轮仍**先推源码用 Build Manager 预检编译、通过后才打标签**。

## 五、未改动的已知边界

- `GlassTopAppBar` 类型仍保留（与 Miuix 滚动行为 / 重启菜单耦合）。
- 只读态「超级用户 / 模块」页显示空列表属**性能策略**，不是把功能删了：
  一旦内核态可用，同一套页面立即恢复完整加载。
- `AuroraUiStyle.isNewFrame` 的 5 套独立 MainFrame 自带导航，不受本策略影响
  （它们本来就不依赖 `isFullFeatured`）；本轮修的是经典 / 玻璃 / Material 链。
- GKI 内核镜像不内置进 APK；ksud 无 `Kpm` / `temporary-root` 变体。
- 调度间隔 / 预算为执行契约，不是真机帧率测量；未做长时间续航验证。
- 词条模块仍为 v1.13.0，本轮未改动。
