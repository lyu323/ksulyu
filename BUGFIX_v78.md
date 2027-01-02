# v78 · 叠加 MVC 架构

## 新增
`manager/app/src/main/java/me/weishu/kernelsu/ui/mvc/`
- `AuroraMvcModel.kt`：状态 + 业务规则 + 持久化门面，StateFlow 观察者通知
- `AuroraMvcController.kt`：Action 解析、模型调用、结果返回、state 交还 View
- `AuroraMvcView.kt`：`rememberAuroraMvcController()`，View 层绑定入口
- `MVC_ARCHITECTURE.md`：三层职责、协作流程、MVC ≠ 经典三层架构说明

## 真实接入
- `AuroraV2Header`：详情展开改由 `mvc.detailExpanded` 驱动，点击上报
  `ToggleDetail`，View 不再自持 `mutableStateOf` 业务状态。
- `SettingPagerMiuix` / `SettingPagerMaterial`：背景下拉选中态改读
  `mvc.styleIndex`；选择动作经 `SelectStyle` 由 Controller 落 Model；
  「自定义图片」仍由 View 打开相册，选完由 Controller 落库；
  「恢复默认背景」同步刷新 Model 状态。

## 检查
- 不引入新依赖（仅用现有 kotlinx.coroutines / Compose / lifecycle）。
- Model 层不引用任何 UI 组件；Controller 层不引用 Compose。
- 既有 v77 修复（主题实时生效、证书与编号删除、自定义图片进弹窗）全部保留。
