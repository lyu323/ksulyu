# MVC 架构（在现有 Aurora 架构基础上叠加）

## 定位
MVC 是**表现层模式**，解决 UI 与交互的解耦；它不等同于经典三层架构
（表示层 / 业务逻辑层 / 数据访问层）。本项目已有的 `AuroraCoreV2`
（Sense → Gate → Schedule → Render → Act）、双轨导航、电源态调度属于
底层管线与业务层，MVVM 的 `ViewModel / UiState` 负责页面状态托管，
本次新增的 MVC 层负责**外观设置与页头详情这类交互流的职责切分**，两者并存不冲突。
MVC 的 Model 在这里是门面，背后调用 `AuroraBackgroundPrefs` 持久化门面（DAO）。

## 三层职责
- **Model** — `ui/mvc/AuroraMvcModel.kt`
  纯 Kotlin + `StateFlow`，不引用 Compose UI、Activity、View、Controller。
  持有外观状态（背景样式 / 强调色 / 详情展开 / revision），封装业务规则
  （索引边界校验）、持久化读写，状态变化通过观察者模式通知。
- **View** — 各 Compose 页面（`AuroraV2Header`、`SettingPagerMiuix`、
  `SettingPagerMaterial`）
  只读 `controller.state` 渲染；点击、下拉选择等输入一律包装成
  `AuroraMvcAction` 转发，不写偏好、不校验、不自持业务状态。
- **Controller** — `ui/mvc/AuroraMvcController.kt`
  解析 action → 调用 Model 方法更新数据 → 把只读 `StateFlow` 交还 View，
  并返回 `AuroraMvcResult` 供后续视图决策。不含界面绘制，不含业务规则本身。
- **View 绑定入口** — `ui/mvc/AuroraMvcView.kt` 的 `rememberAuroraMvcController()`。

## 协作流程（真实接入点）
1. 用户在「自定义背景」弹窗点「薄荷晨曦」→ View 上报 `SelectStyle(1)`。
2. Controller 解析，调用 `model.selectStyle(1)`。
3. Model 校验索引、写 `AuroraBackgroundPrefs.style`、递增 revision 并通知。
4. View 观察 `state` 重组：下拉选中态、整页底色 / 卡片色 / 强调色同步刷新。
5. 选「自定义图片」→ View 打开系统相册，选完上报 `SelectStyle(STYLE_IMAGE)`，
   `AuroraV2Backdrop` 据同一份偏好铺清晰原图。
6. 点页头「详情 / 收起」→ `ToggleDetail` → Controller → `model.toggleDetail()`
   → View 依据 `detailExpanded` 重绘展开区。

## 与原有功能的关系
- 保留 v65～v77 全部既有能力：三项导航、分区自动分配、设置项 root 门控、
  背景层清空、主题实时生效、下载安装双通道、双轨调度与耗电门控。
- MVC 新增的是**职责分层与交互入口**，未删除或改写既有业务链路；
  `SettingsViewModel` 仍负责设置页其余状态的 MVVM 托管。
