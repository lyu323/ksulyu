# v68 · 无 root 导航栏「主页 / 功能 / 设置」+ MVVM

## 一、导航栏与目的地自动分配

用户要求：无 root 的导航栏是「主页 / 功能 / 设置」，且哪个栏对应哪些功能由架构自动分配。

v67 是无 root 只有「主页 / 设置」两项，首页仍扛着全部 5~6 个分区。
v68 引入 `AuroraNavArch.Destination` 作为**唯一事实来源**：

| Destination | pageIndex | 标签 | 角标 |
|---|---|---|---|
| HOME | 0 | 主页 | 无 |
| FEATURE | 1（只读态） | 功能 | 无 |
| SUPERUSER | 1（内核态） | 超级用户 | 有 |
| MODULE | 2（内核态） | 模块 | 有 |
| SETTINGS | 3 | 设置 | 无 |

`Policy.destinations`：
- 内核态 = HOME / SUPERUSER / MODULE / SETTINGS（4 项，与 v67 一致）
- 只读态 = HOME / FEATURE / SETTINGS（3 项）

**自动分配规则**（`Policy.homeSlots` / `featureSlots`）：
`HOME_SLOTS = {authorize, hardware}` 留在主页，其余分区一律归 FEATURE；
内核态没有 FEATURE 目的地，首页拿全部，root 后的既有布局不变。

真实接入点：
- 四个导航栏组件（Miuix/Material × 底栏/侧栏）从 `destinations` 取标签资源、
  两套图标索引、角标 ordinal 与真实 pageIndex，不再硬编码 `entries[idx]`
- `MainActivity` 的 pager 用 `destinationForPage()` 分派：page 1 在只读态
  渲染 `FeaturePager`，内核态仍是 `SuperUserPager`；page 2 在只读态不渲染模块页
- `AuroraMainViewModel` 把分配结果下发给首页与功能页

## 二、MVVM 架构

新增 `AuroraMainViewModel`（Model / ViewModel / View 三层明确）：

- **Model**：AuroraCoreV2 五阶段管线、AuroraNavArch、AuroraPowerArch、
  AuroraWallpaperArch、AuroraDeckArch、AuroraBootArch、AuroraRuntime
- **ViewModel**：`AuroraMainViewModel` 用 `StateFlow<UiState>` 暴露 blueprint、
  导航策略、homeSlots / featureSlots、壁纸/电源/启动/分区状态；
  `refresh(dark, compact, adbSecure)` 与 `buildDiagnostics()` 都在 `viewModelScope`
  + `Dispatchers.IO` 完成装配与报告生成
- **View**：`HomePagerMiuix` 与 `FeaturePager` 只 `collectAsStateWithLifecycle`
  并调用 ViewModel 方法，不再在 Composable 内 assemble 蓝图、读偏好或算归属

`AuroraSectionBody` 从首页抽出为共享装配函数，两页按分配结果复用同一份
`when(slot)`，不复制、不随版本漂移。原有 `HomeViewModel` 继续负责业务态
（版本检查、系统信息、动作），与新的架构 ViewModel 各司其职。

## 三、继续优化

- 首页与功能页共享同一个 ViewModel 实例（Activity 作用域），不重复探测能力、
  不重复装配蓝图、不重复清 v66 折叠偏好
- 只读态 pager 第 2 页不再常驻模块页组合；`beyondViewportPageCount` 维持电源态门控
- 功能页用同一套 `AuroraV2Deck` / 懒装配 / 壁纸层，视觉与首页一致
- 新增 `strings_aurora_nav.xml`（`aurora_nav_feature`），标签走资源而非硬编码中文
- 架构报告链（Blueprint / Runtime / 设计页 / 完整诊断）接入 v68 目的地与分配说明

## 四、边界

- 无 root 仍关闭横滑手势：page 2 是模块页且不在目的地表中，点击导航切换即可
- root 后布局与功能可见性与 v67 完全一致，只新增只读态的「功能」目的地
- 分配规则是架构约定，不是对用户偏好的自动学习；未做真机逐帧与续航测量
