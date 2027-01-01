# v69 · 更新双通道安装 / 背景自适应 / 主页固定卡 / 文字密度

## 一、更新功能：内置下载安装 + 浏览器跳转安装

旧版点「发现新版本」只弹 changelog 对话框，按钮跳浏览器，下载过程不可见、不能装。

- 新增 `AuroraUpdateViewModel`（MVVM 的 ViewModel 层）：OkHttp 在 IO 线程下载到
  `cacheDir/updates/`，`StateFlow<UiState>` 暴露 IDLE / DOWNLOADING / READY / FAILED
  与百分比进度；`callTimeout` 单独放大到 180s（更新检查客户端超时很短）
- 下载完成用 `FileProvider`（`${packageName}.fileprovider` + `cache-path`）生成
  content Uri，`ACTION_VIEW` + `application/vnd.android.package-archive` 拉起系统安装器；
  READY 后再点「安装」可重新拉起，不重复下载
- 卡片两个明确入口：**内置下载安装**（带进度条、失败提示、重试）与
  **浏览器跳转安装**（保留原外部通道）
- 新增 `REQUEST_INSTALL_PACKAGES` 权限声明
- 顺手修更新误报：卡片再核一次 `versionCode > currentManagerVersionCode` 且
  `downloadUrl` 非空，覆盖安装后残留缓存不会再弹「发现新版本」

## 二、UI 自动适配自定义背景（所有相关界面）

旧版卡片、scrim、玻璃 tint、文字色只按系统深浅主题算，换自定义壁纸后
卡片仍是固定浅灰白块，贴不进画面。

新增 `AuroraWallpaperAdapt`（全局 `StateFlow<Adaptation>`）：
- `AuroraStaticBackdrop` 解码完成后在 IO 采样 16x16 共 256 像素，
  得平均亮度与主色，一次计算全 App 共用，不重复解码
- `cardAlpha` 随背景亮度与 backdrop 档位自适应（背景越亮越通透）
- `scrimAlpha` 自定义图下压低，让画面本身露出来
- `blendTint` 把背景主色混入玻璃 18%，卡片与壁纸不再「两张皮」
- `ink` / `subInk` 按背景明暗切浅字/深字；`AuroraV2Surface` 再叠一层
  极淡文字护底保证对比
- 接入面：根底 `AuroraV2Backdrop`、全部 `AuroraV2Surface` 卡片壳、
  `auroraLiquidGlassTint` / `auroraLiquidGlassColor`（全局玻璃）、
  `MainActivity.opaquePage` 二级页背板 —— 含首页、功能页、设置页与所有二级页

## 三、画圈两张卡放到主页

用户指定「快捷功能」「设备与安全信息」放主页：
- `AuroraNavArch.PINNED_HOME_CARDS` 由架构自动分配，从 `status` / `extras`
  分区摘出，挂到主页末尾（`AuroraPinnedCards`），**不新增标题、不减少功能**
- root 态没有 FEATURE 目的地，固定卡仍留原分区，布局与 v68 一致
- `AuroraSectionBody(skipPinned=...)` 让功能页不重复渲染这两张卡

## 四、文字密度

新增 `AuroraDensity` + `AuroraNoteText`：**默认只收说明文字**（>52 字取首句 +
「展开 / 收起」），任何功能按钮、入口、数值都不收。已接入更新卡 changelog、
功能页头部说明、内置无线调试卡两段最长说明；页头与分区 hint 保持原样。
另把更新卡片从「整屏链接对话框」换成紧凑的进度 + 双按钮布局。

## 五、继续完善 / bug 修复

- `AuroraMainViewModel` 在 init 里 collect `AuroraRootState.state`：
  root/Shizuku 能力变化时用最近参数自动重算蓝图，不再依赖 UI 再调一次 refresh
- 清理 `AuroraNavArch` 已无调用点的 v67 兼容转发方法
- `FeaturePager` 与首页共用 `AuroraSectionBody`，避免两处装配漂移

## 六、边界

- 内置下载装的是**同证书** Release APK，可覆盖安装；若系统安装器仍报签名冲突，
  用浏览器通道或先卸载同包名管理器（见 SIGNATURE_AND_UPDATE.md）
- 背景适配为渲染参数（亮度阈值 0.48、主色混入 18%），不是逐像素色彩管理；
  真机观感仍需用户确认
- 未改动导航栏结构、分区折叠策略（保持全部展开）、root 态布局
