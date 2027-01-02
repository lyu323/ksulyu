# Aurora modifications / 修改说明

This file records the manager changes made by the Aurora fork so that modified versions are identifiable under GPL-3.0. Upstream copyright, license texts, notices and source headers remain unchanged unless a file listed below was modified.

本文件记录 Aurora 改版对上游管理器的修改，便于识别修改版本并满足 GPL-3.0 的修改标注与对应源码要求。上游版权、许可证和声明继续保留。

## Baseline / 基线

- Upstream: https://github.com/tiann/KernelSU
- Release tag: `v3.3.2`
- Component: `manager/` Android application, plus build/release documentation and CI packaging configuration. Kernel and `ksud` source interfaces remain unchanged.
- The Android application ID remains `me.weishu.kernelsu`; Aurora release packages are signed with the maintainer's Aurora certificate rather than the upstream KernelSU release certificate. The CI builds signature-matched LKM assets for that certificate.
- The bundled `ksud` and its LKM/`ksuinit` assets are built from the corresponding source in this repository during the full release workflow.

## Changed files / 修改文件

### Added / 新增

- `manager/app/src/main/java/me/weishu/kernelsu/ui/component/aurora/AuroraGlass.kt`
  - Aurora background, glass card, status badge, icon tile and section title components.
- `manager/app/src/main/java/me/weishu/kernelsu/ui/screen/home/AuroraHomeSections.kt`
  - Redesigned home status/information cards and diagnostic toolbox.
  - Copy/share diagnostic report and open upstream releases.
- `manager/app/src/main/res/drawable/ic_launcher_aurora_background.xml`
  - Aurora launcher background.
- `.github/workflows/aurora-build.yml`
  - Build the manager certificate, signature-matched GKI LKM assets, `ksuinit`, complete per-ABI `ksud`, and the manager APK.
  - Keep the DER certificate within the kernel's 1024-byte limit and verify the final APK signing certificate against the LKM parameters.
  - Repack/zipalign/resign the final APK with all three ABIs and publish the APK, matched LKM/`ksud`/`ksuinit` assets, checksums and source archive on version tags.
- `AURORA_README.zh-CN.md`, `AURORA_CHANGES.md`, `DISTRIBUTION.md`
  - User instructions, change record and source-distribution notes.

### Modified / 修改

- `manager/app/src/main/java/me/weishu/kernelsu/ui/screen/home/HomeMiuix.kt`
  - Add Aurora backdrop and use the redesigned status, system information and toolbox sections.
- `manager/app/src/main/res/values/strings.xml`
  - English strings for Aurora UI and diagnostic actions.
- `manager/app/src/main/res/values-zh-rCN/strings.xml`
  - Simplified Chinese strings for Aurora UI and diagnostic actions.
- `manager/app/src/main/res/drawable/ic_launcher_foreground.xml`
  - Redesigned launcher foreground mark.
- `manager/app/src/main/res/mipmap-anydpi/ic_launcher.xml`
  - Use the Aurora launcher background.
- `manager/app/build.gradle.kts`
  - Display application name changed to `KernelSU Aurora`; application ID remains `me.weishu.kernelsu`.
- `manager/build.gradle.kts`
  - Make Git version metadata optional so source archives without `.git` remain buildable.
- `manager/app/src/main/java/me/weishu/kernelsu/data/repository/SettingsRepositoryImpl.kt`
  - Use Aurora cyan as the default seed color for fresh installations; existing saved color choices and the dynamic-color option remain available.
- `manager/app/src/main/java/me/weishu/kernelsu/ui/theme/Colors.kt`
  - Replace the cyan preset with the Aurora accent color.
- `manager/gradle.properties`
  - Limit Gradle/JVM parallelism and memory use for constrained build environments.
- `.github/workflows/release.yml`
  - Skip the upstream manager release chain for tags containing `-aurora`, preventing official-certificate LKM assets from being mixed into an Aurora release.

## Installability fix / 安装性修复（2026-12-21）

vivo/OriginOS 安装 `debug-preview-20261220` 的 debug 预览 APK 时报
「应用未安装：软件包似乎无效」「应用程序安装异常 (-15)」。根因是 AGP 给 debug 变体注入
`android:testOnly="true"`，PackageManager 返回 `INSTALL_FAILED_TEST_ONLY (-15)`；
同时仓库首页 README 使用上游 KernelSU 文档，缺少本仓库 Release 与 APK 直链，
且只有 Pre-release 时 `/releases/latest` 无资产。

新增 / 修改：

- `scripts/make_installable.py`：解析二进制 AXML，把 `android:testOnly` 的
  `TYPE_INT_BOOLEAN` 值改为 false（长度不变，保留 ZIP 条目偏移与对齐），
  重算 CRC、移除旧签名文件并重写 APK；提供 `--check` 只读检查。
- `.github/workflows/aurora-installable.yml`：下载来源预览 APK → 修补清单 → zipalign →
  重签（优先使用签名 Secrets，否则独立临时证书）→ 校验 → 发布普通 Release 并同步上传
  到来源 Release；不重新编译内核、ksud 或 DEX。
- `README.md`（新建）、`docs/README.md`、`AURORA_README.zh-CN.md`、`DISTRIBUTION.md`：
  补本仓库 Release 入口、固定下载直链、校验值、`-15` 原因与解决办法、预发布链接规则。


## Icon and update-check fixes / 图标与更新检查修复（2026-12-21 第二轮）

- `manager/app/src/main/res/drawable/ic_launcher_foreground.xml`、
  `ic_launcher_aurora_background.xml`、`ic_launcher_monochrome.xml`：
  全新「Aurora Core / 极光晶核」自适应图标 —— 深蓝到靛紫渐变、两枚错位叠放的
  薄荷青/亮青圆角晶体、环绕极光弧带、重叠高光与星点；单色主题图标同步重绘。
  `mipmap-anydpi/ic_launcher.xml` 的 background/foreground/monochrome 引用不变。
- `manager/app/src/main/java/me/weishu/kernelsu/ui/util/Downloader.kt`：
  「发现新版本：32767」误报修复。原逻辑从上游 `tiann/KernelSU` 最新 Release 的
  `KernelSU_v3.3.2_32767-release.apk` 解析出官方 versionCode 32767，大于 Aurora 的
  30000 即提示升级，且点击会下载官方证书 APK。改为检查本仓库 `lyu323/ksulyu`
  Release；资产名不匹配版本正则时不提示升级，杜绝跨签名误升级。
- 交付 APK 以二进制补丁方式同步：只替换 4 个图标 AXML 与 `classes9.dex` 内
  1 处等长 URL 常量（重算 dex checksum / SHA-1），DEX 字节码、`libksud.so`、
  `resources.arsc`、清单与权限逐条保持不变，再 zipalign + 重签并完整校验。
- `AURORA_GAP.md`：新增「与上游 v3.3.2 的差异 / 已纳入 / 尚未纳入」完整清单。

## Source correspondence / 源码对应

The exact source for a distributed APK is identified by the Git tag and commit from which it was built. For tag builds, the workflow publishes `git archive HEAD` as the source ZIP. Users may also obtain the corresponding source from the public repository at that tag.

Local `local.properties`, signing keys, passwords, build caches and generated APKs are not part of the source configuration and must not be committed.

## Not an official release / 非官方声明

Aurora is an independent modification. Do not represent it as an official KernelSU release or imply endorsement by the upstream maintainers. Kernel and device compatibility remain determined by the user's kernel, `ksud`, Android version and device environment.


## v3.3.2-aurora.9 · 四项体验修复

1. **更新误报**：`checkNewVersion()` 现在禁用 HTTP 缓存、并与本机
   `getManagerVersion()` 的 versionCode 比对；覆盖升级后 `HomeViewModel` 会丢弃
   旧缓存结果并重置节流，`hasUpdate` 同时校验 Release 标签与当前版本名。
   已是最新版时不再出现「发现新版本」。
2. **设置 / 超级用户 / 模块 UI**：三个 Miuix 页面接入 `AuroraBackdrop`，
   `MiuixKernelSUTheme` 把卡片 surface 改为半透明白玻璃，四个页面视觉统一。
3. **Material 主题配色**：`MaterialKernelSUTheme` 覆盖 surface / surfaceContainer
   为 Aurora 极光底色与半透明玻璃卡片，Scaffold 容器透明并铺统一极光背景，
   切换 Material 后不再是灰白割裂感。
4. **新启动动画 + 自定义背景**：`AuroraSplashOverlay` 用双环旋转、光点脉冲与
   品牌字浮现的 1.25 秒动画；设置页新增「自定义背景」分组，支持 4 套极光预设
   与系统图片选择器选定自定义图片（持久 URI 权限 + 暗化遮罩），全 App 即时生效。


## v3.3.2-aurora.10 · 主题、功能与视觉打磨

- **更多主题**：自定义背景从 4 套扩到 8 套极光色板（新增樱粉晨光 / 琥珀日落 /
  极夜深蓝 / 青柠薄雾，均含浅色/深色两套配色），保留自定义图片不变；
  新增 4 色强调色（薄荷 / 青蓝 / 紫罗兰 / 樱粉），主题主色与玻璃描边同步变化。
- **更多功能**：首页新增「更多功能」卡——检查仓库更新、一键复制签名证书、
  打开最新 Release、官方上游 Release、主题设置、App Profile 模板、SU 日志、关于；
  设置页新增「外观与体验」分组：玻璃通透度（通透 / 标准 / 柔光）、强调色、
  启动动画样式、极光流动开关。
- **界面更透明精致**：`AuroraGlassCard` 按通透度档位调整渐隐底色与高光描边，
  Miuix / Material 两套主题的 surface 透明度、primary 统一跟随偏好；
  背景光斑支持 24 秒缓慢漂移动效（可关）。
- **启动动画更炫酷**：`AuroraSplashOverlay` 重写为 3 套样式——极光旋环（三层
  扫光环 + 24 粒子 + 旋转光线）、星轨粒子（48 条射线 + 流动光点）、脉冲波纹
  （三层扩散波 + 12 刻度环），带中心发光核、品牌字浮现与渐变进度条，约 1.65 秒淡出缩放退出。


## v3.3.2-aurora.11 · 启动顺序修复与功能扩展

- **修复「先弹官方启动界面、再进自定义动画」**：`Theme.KernelSU.Starting` 的
  `windowSplashScreenAnimatedIcon` 改为透明矢量、`windowSplashScreenAnimationDuration=0`、
  背景改为与动画首帧相同的纯色（浅色 `#F3F8FC` / 深色 `#06131B`），并移除
  `windowSplashScreenIconBackgroundColor`；`MainActivity` 在 Compose 首帧后立即
  `remove()` 系统 SplashScreen。现在第一眼就是 Aurora 动画，不再出现官方黑白 logo。
- **更多功能**：设置页新增「外观方案」一键套用 4 套组合（极光默认 / 樱粉柔光 /
  极夜通透 / 琥珀标准），改过单项自动显示「自定义」；新增「预览启动动画」，
  首页「更多功能」卡也有直达入口，可随时重播。
- **UI 优化**：玻璃卡新增底部冷光高光线（跟随强调色）。
- **模块页优化**：Miuix / Material 模块列表顶部新增「模块概览」玻璃统计卡，
  实时显示总数 / 已启用 / 可更新 / 待删除四个数值。


## v3.3.2-aurora.12 · 极光回归、四种界面风格与启动动画扩展

- **图一（Material 首页）极光回归**：`AuroraPageBackdrop` 新增三条贝塞尔「极光缎带」并随
  24 秒相位缓慢起伏，光斑透明度从 0.48 提到 0.66（深色 0.55）；`MaterialKernelSUTheme`
  给 `surfaceBright` 也换成半透明极光色，管理器/内核/设备等实白卡片现在会透出渐变底色。
- **图二（执行 / 刷入页）不再过度透明**：新增 `AuroraFrostedBackdrop`——实色底 +
  36dp 高斯模糊的极光光斑 + 竖向渐变蒙层 + 强调色斜向渐变；执行、刷入两个覆盖页整屏
  铺设，下方模块页的开关与按钮不再穿透。
- **四种界面风格**：新增 `AuroraUiStyle`（MIUI / Material / 原生界面 / 经典界面）。
  原生界面走 Material 家族但用系统标准 Material3 配色、不绘制极光底；经典界面走
  Miuix 家族但用实色背景与实色卡片、不套极光主色；玻璃卡在两种新风格下自动改实色
  + 细描边。设置页「界面风格」下拉由 2 项扩为 4 项。
- **启动动画扩到 6 套且纯图形**：在极光旋环 / 星轨粒子 / 脉冲波纹之外，新增星云漩涡
  （4 条对数螺旋臂）、霓虹波浪网格（透视网格 + 起伏波 + 交点光点）、轨道星环
  （3 层椭圆轨道 + 环绕星体）；移除 "KernelSU" / "A U R O R A" /
  "INITIALIZING AURORA CORE" 全部文字，只保留图形与渐变进度条。
- **应用名**：`defaultManagerName` 改为 `KSUYU`，启动器标签与首页大标题同步生效。


## v3.3.2-aurora.13 · 两套独立框架与 3D 蝴蝶启动动画

- **修复「四种风格只有两套 UI」**：之前 MIUI/经典都跑 Miuix 框架、Material/原生都跑
  Material 框架，仅配色不同。现在 `AuroraFrames.kt` 提供两套全新框架，在
  `MainScreen` 里独立分发，并关闭横向滑动、改由框架导航切页：
  - **原生界面 NativeFrame**：实色 AppBar（KSUYU + NATIVE FRAME 状态点）+ 顶部等宽
    四标签栏（带渐变指示条与徽章）+ 直角细边框内容分区 + 顶部彩色分隔线 + 底部状态条；
    系统标准 Material3 配色、不绘制极光背景。不套底部悬浮玻璃栏、不套
    Miuix/Material Scaffold。
  - **经典界面 ClassicFrame**：左侧 74dp 竖排方形导航（菱形徽标、选中强调色竖条、
    自绘几何图标）+ 双线标题带 + 双层边框实色卡片（8dp 小圆角）+ 窄状态条；
    同时脱离 Miuix 玻璃宿主（`GlassModalFocusHost` / `layerBackdrop`），
    主题层用实色 Miuix 背景与实色卡片。
  - 两个框架的图标全部 Canvas 自绘（房子 / 盾 / 四格 / 齿轮环），不依赖图标库或主题，
    与 MIUI（底部玻璃栏 + 26dp 玻璃卡 + 极光）、Material（底部分段栏 + 大圆角卡）
    在导航结构、容器形状、边框、切页交互上都不相同。
- **3D 蝴蝶启动动画**：新增第 7 套 `SPLASH_BUTTERFLY`。伪 3D 拍翅（`scaleX` 透视 +
  侧视细影 + 倾斜旋转 + 由远及近缩放）的双对渐变翅膀蝴蝶，沿二次贝塞尔轨迹从左下
  缓缓飞向右上「飞向自由」，带 26 点星尘尾迹、径向光晕、翅脉描边与斑点；
  约 0.8 秒后「KSUYU 重新定义自己」以渐变发光文字从右侧带缩放淡入飞入，
  下方配 "FLY TO FREEDOM"。可在设置 → 启动动画选择；本次大版本首次启动会自动
  播放一次（不改用户已保存的偏好），设置页与首页「预览启动动画」仍可随时重播。


## v3.3.2-aurora.14 · 修复新框架可用性、全屏壁纸与重做蝴蝶动画

- **修复「所有功能用不了 / 切不了主题和风格」**：aurora.13 里经典界面走了被削减的宿主
  （`LocalPageBackdrop provides null`、缺 `GlassModalFocusHost` / `layerBackdrop`），
  而 `GlassDropdownPreference`、玻璃弹窗、菜单都依赖这套宿主，导致界面风格、主题、
  启动动画、玻璃通透度、强调色等下拉点不开，开关与跳转也异常。本轮让原生 / 经典框架
  **只换外壳**，内层宿主与 MIUI 风格完全一致（同一 `pageBackdrop`、焦点托管、菜单宿主），
  设置项与主题切换恢复正常。
- **修复「壁纸没有覆盖全部 / 看不见」**：之前壁纸只在每个 pager 页内部由
  `AuroraBackdrop` 绘制，被框架的实色侧栏、顶栏、状态条切成"中间一条"，且被实色卡片盖住。
  现在 `AuroraFrames` 在框架根层统一 `AuroraPageBackdrop` 铺满整屏（含侧栏与顶栏），
  外壳改半透明磨砂渐变 + 高光描边，内容框也是渐变磨砂；`AuroraBackdrop` 在新框架下
  不再重复绘制；经典界面 `MiuixTheme` 的 background/surface 改为半透明，
  卡片能透出壁纸但文字仍清晰。壁纸现在覆盖全部区域且看得见。
- **重做 3D 蝴蝶启动界面**：专属背景（两条起伏极光带 + 46 点漂浮光尘 + 起点"光茧"
  同心环 + 终点"自由光门"光束与旋环 + 地平线微光）；蝴蝶改用三次贝塞尔飞行轨迹 +
  34 点星尘尾迹 + 14 点鳞粉撒落 + 径向光晕 + 侧视合翅细影；四片渐变翅膀加翅脉、
  眼斑、翅缘光点、渐变身体与发光触角；「KSUYU 重新定义自己」改为**逐字延迟飞入**
  （发光渐变 + 缩放位移），下方 `FLY TO FREEDOM` 带两侧细线淡入。
  本版首次启动再自动播放一次，设置 → 启动动画可常选、预览可重播。


## v3.3.2-aurora.15 · 全链路排查：弹窗宿主恢复 + 蝴蝶真正飞起来

**用户现象**：所有功能点了只变灰、没效果；不弹出「界面风格」那种四选一弹窗；
启动界面只有极光带 / 光尘 / 光茧 / 光门，蝴蝶不见了。

### ① 弹窗宿主（"点了变灰没效果"的主因）

从头到尾核对 `aurora.12`（弹窗正常）→ `aurora.14` 的每一个改动，定位到
`MainActivity` 的 `UiMode.Miuix` 分支在 aurora.14 里**丢掉了外层 `Scaffold`**。
`SettingPagerMiuix` 自身是 `Scaffold(popupHost = { })`（空宿主），所以
`GlassDropdownPreference` / `GlassTransformPopup` 以及确认、卸载、发送日志等
玻璃弹窗全部依赖外层 `Scaffold` 提供的全局 popupHost。去掉后点击有 press 变灰反馈，
但弹窗没有挂载点，界面风格、主题、启动动画、玻璃通透度、强调色等下拉都不弹出，
看着就像"所有功能用不了"。本轮恢复与 aurora.12 一致的完整宿主
（`Scaffold` + `LocalPageBackdrop` + `GlassModalFocusHost` + `GlassMenuHost` + `layerBackdrop`），
原生 / 经典框架仍然只换外壳。同时移除新框架下两个**无消费者**的 backdrop 捕获层
（`blurBackdrop`、给 BottomBar 用的 `layerBackdrop(backdrop)`），避免玻璃弹窗采样到空层。

### ② 一次性动画 key 写错（"改了没效果"的次因）

本版首次展示蝴蝶的逻辑 `getBoolean("..._intro_14")` 但 `putBoolean("..._intro_13")`，
key 不一致 → 每次冷启动都 `showOnce(SPLASH_BUTTERFLY)` 强制覆盖用户偏好，
选了「极光旋环」重启后还是蝴蝶。现改为同 key `aurora_butterfly_intro_15`，
且仅当用户没主动选蝴蝶时展示一次，之后完全跟随设置里的启动动画偏好。

### ③ 蝴蝶为什么不见了（两个真实绘制 bug）

- `withTransform` 里的 `rotate(tilt)` / `scale(sx, sy)` **默认 pivot 是 DrawScope.center
  （整块 Canvas 中心）**，不是局部原点。在 `translate(pos)` 之后叠加，会把蝴蝶整体推到
  屏幕右侧外（实测估算 x 约 1.3×屏宽），所以只剩背景里的光门圆环、看不到蝴蝶。
  现显式 `pivot = Offset.Zero`，缩放与倾斜围绕蝴蝶自身。
- `progress` 用 `animateFloatAsState(targetValue = 1f)` 且无 replayToken 参与，
  首次组合直接取 1f → 蝴蝶永远停在终点、根本不飞。现改为 `Animatable` +
  `LaunchedEffect(replayToken)` 从 0 飞到 1，预览/重播也能重新完整飞行。
- 顺带：蝴蝶半径放大 1.30×、拍翅频率提高、终点与光门略错开避免重叠混淆，
  飞入文字提前到 0.76 秒并加大字号。

### ④ 框架小修

两套框架内容区传 `6.dp` 底部余量，避免列表最后一项被底部状态条裁掉。


## v3.3.2-aurora.16 · 字重叠修复 + 蝴蝶设为默认并继续优化

**① 关于页 / 更多功能页字重叠**
截图里 About 页（图标 + KSUYU + 版本）与下层「更多功能」列表（模块仓库、SU 日志、
外观主题、Aurora 诊断增强…）以及「在 GitHub 查看源码 / Telegram / QQ 频道」三行互相透出，
三层文字叠在一起。根因有两处：

- `MiuixTheme.kt` 里经典界面把 `colorScheme.background` 改成了 alpha 0.30/0.36 的半透明
  全局背景（aurora.14 为"让壁纸透出"而改）。壁纸其实由框架根层 `AuroraPageBackdrop`
  与 `AuroraBackdrop` 自己绘制，不需要把主题背景变透明；透明后 NavDisplay 前后两页
  叠加时下层页面文字就穿了上来。现 background 改回实色、surface 提到 0.94。
- `NavDisplay` 转场/叠加时二级页面自身也是半透明玻璃。现给所有非 Main 的 entry
  （About / Sulog / ColorPalette / AppProfileTemplate / TemplateEditor / AppProfile /
  ModuleRepo / ModuleRepoDetail / Install / Flash / ExecuteModuleAction / ScriptRun）
  统一包一层**不透明页面背板** `opaquePage`，下层 Main 页文字不再透出；Main 页本身
  仍保留整屏 Aurora 壁纸，不受影响。
- `AboutMiuix` 的链接卡片在不开启动态模糊时改用实色容器，三行文案清晰不叠字。
- 顺带清掉了已无必要的"首启强制蝴蝶" intro 逻辑与 `AuroraSplashController` 引用。

**② 蝴蝶设为默认启动动画**
`AuroraBackgroundPrefs` 中 `KEY_SPLASH` 默认值由 `SPLASH_RINGS` 改为
`SPLASH_BUTTERFLY`（6），并做一次性迁移 `splash_default_butterfly_v16`：
已经存过旧偏好的覆盖安装用户也会切到蝴蝶，之后仍然完全跟随设置页的选择，
外观方案一键套用也照常能改。

**③ 蝴蝶动画继续优化**
- **破茧**：起飞前 26% 进度里，左下光茧同心环随进度消散，同时 18 片鳞光向外炸开。
- **抵达光门**：进度过 76% 后，右上自由光门爆出 16 道放射星芒，随抵达渐强。
- **蝶影**：蝴蝶下方新增柔和椭圆投影，增强 3D 贴光飞行感。
- **相伴小蝶**：主蝶飞过 16% 后，一只缩小到 0.62×、略滞后略偏下、拍翅相位错开
  1.8 弧度的小蝴蝶一起飞向自由。
- **翅膀发光轮廓**：四片翅膀先画 6dp 白色柔光描边，再填渐变，最后 1.6dp 亮边，
  浅色/深色背景都看得清轮廓。
- 拍翅下限由 0.20 提到 0.44，翅膀不再窄到瞬间"消失"；飞入文字下方新增
  96dp 渐变发光细线，与 `FLY TO FREEDOM` 一起淡入。


## v3.3.2-aurora.17 · 原生/经典自定义背景可见 + 蝴蝶标语完整飞出 + 更多动画与主题

**① 原生 / 经典界面看不到自定义背景**
截图里经典界面只剩左侧栏一小块人像，内容区一整片白。排查到四层叠加盖住了壁纸：
- `AuroraFrames.frameColors()` 内容框 `cardAlpha` 0.78/0.80、外壳 `barAlpha` 0.80/0.84；
- `AuroraGlassCard` 在 `!isAurora`（新框架）下走 `solid` 分支，容器是纯实色；
- `MiuixTheme` 经典分支 `background` 实色 + `surface` 0.94；
- `MaterialKernelSUTheme` 原生分支直接用系统标准实色 scheme。

本轮把内容框降到 0.30/0.32、外壳降到 0.52/0.56，玻璃卡 solid 容器改 0.72→0.62
渐变并加强描边，经典主题 `background` 改 `Transparent`、`surface` 0.52/0.62，
原生 scheme 的 `background`/`surface` 透明、`surfaceContainer*` 0.62~0.80。
框架根层 `FrameWallpaper` 仍统一铺满 `AuroraPageBackdrop`（含自定义图片与暗化遮罩），
柔化遮罩由 0.06 降到 0.025。二级页面 `opaquePage` 背板也改为
「本页铺一份壁纸 + 0.82/0.86 遮罩」，既保留壁纸又继续防字重叠。

**② 蝴蝶动画时间短 / 看不到字飞出来**
`SplashFlyInText` 的逐字动画总时长 = 760 + 600 + 60×11 = 2020ms，
而 `AuroraSplashOverlay` 只显示 1650ms，所以「重新定义自己」还没飞入就消失了
（截图只有 K S U Y U）。本轮显示时长 1650→2900ms、蝴蝶飞行 1500→2300ms、
文字起始 620ms、每字延迟 42ms、单字 460ms，最后字约 1542ms 完成；
副标题 / 发光细线 1150ms 起、1800ms 完成，全程可见。
字号 22→24sp、加 18f 强调色发光阴影、飞入位移 320→220，标语更醒目。

**③ 更多启动动画 / 主题 / 外观方案 / UI**
- 新启动动画 3 套（共 10 套）：晶格棱光（三层旋转六棱晶 + 18 道折射彩线）、
  流光潮汐（四条正弦波带 + 波峰光点）、极光绽放（12 片渐变光瓣 + 双层刻度环 + 星核）。
- 新主题色板 3 套（共 11 套）：玫瑰暮色 / 冰川青蓝 / 雾灰蓝，均配浅色+深色双套。
- 新外观方案 2 套（共 6 套）：玫瑰绽放、冰川潮汐；`PRESET_CUSTOM` 同步改为 6，
  `SettingsViewModel` 的 `index < PRESET_CUSTOM` 判定自动生效。
- 两个设置页（Miuix / Material）下拉、中英文 strings 全部同步；新框架 UI 的
  磨砂外壳、半透明卡片与高光描边一并优化。



## v3.3.2-aurora.18 · 自定义背景清晰化 + 玻璃效果主题 + 两套新 UI 界面

**① 为什么自定义背景还是看不清**
截图 32/33/34 里人像只在局部隐约可见，整体发白。根因不是壁纸没铺，而是
aurora.17 之后仍有**多层半透明白层叠加**：框架外壳 `barAlpha` 0.52/0.56 →
内容框 `cardAlpha` 0.30/0.32 → 主题 `surface` 0.52/0.62（原生界面
`surfaceContainer` 0.62~0.80）→ 玻璃卡 0.72/0.62 → `opaquePage` 遮罩 0.82/0.86。
累积不透明度约 0.9，自定义图片被冲成灰白。

本轮新增**「壁纸可见度」**维度（柔和 / 清晰（默认） / 极致），统一驱动：
`frameAlphaFactor()`（1.0 / 0.64 / 0.42）、`glassAlphaFactor()`
（1.15 / 0.85 / 0.62）、`themeAlphaFactor()`（1.40 / 1.0 / 0.72）、
`wallpaperVeil()`（0.060 / 0.020 / 0）。同时把基准值本身就调低：
玻璃卡默认 0.26→0.14（浅色）、Miuix 新框架 surface 0.30/0.36、
原生界面 surfaceContainer 0.34~0.56、二级页遮罩 0.58/0.66。
关键认识：`AuroraPageBackdrop` 的 `drawAurora` 首行就是实色底，
自定义图片也是不透明 Crop 铺满，所以二级页背板**本就完全挡住下层文字**，
遮罩只需保证本页文字可读，不必那么厚——既看清壁纸又不会回到字重叠。

**② 玻璃效果主题（新维度）**
`AuroraGlassCard` 新增 4 种材质：通透水晶（默认，白 0.26→0.14）、
柔雾磨砂（白 0.46→0.30）、液态流光（强调色→青渐变）、
棱镜彩玻（强调色→紫→青三段渐变）。全部乘 `glassAlphaFactor()`，
描边与上下高光线保留以保证文字对比。设置页新增「玻璃效果主题」下拉。

**③ 更多主题 / UI 界面**
- 新色板 4 套（共 15 套）：珊瑚暖橘 / 翡翠森林 / 星海靛蓝 / 月银灰，
  均配浅色+深色双套。
- 新外观方案 2 套（共 8 套）：珊瑚棱光、星海绽放；`PRESET_CUSTOM` 改为 8。
- 新界面风格 2 套（共 6 套）：
  **琉璃界面**（顶部悬浮胶囊标签栏 + 28dp 大圆角低遮盖玻璃内容区 + 底部高光线）、
  **影院界面**（上下暗化渐变、中段壁纸清晰 + 无边框宽幅内容 + 底部大胶囊四图标导航）。
  两者与原生（顶栏+等宽标签）、经典（左侧竖排）、MIUI/Material（底部栏）在
  导航结构、容器形状、切页交互上都不同。`AuroraUiStyle` 的 `isNewFrame` /
  `useMiuix` 同步扩展，`MainActivity` 改 `when(style)` 四框架分发，
  主题分支改按 `isNewFrame` 判定。
- 两个设置页、中英文 strings、SettingsUiState / ViewModel / Actions 全链路同步；
  顺手清理了 aurora.17 遗留的一行两表达式排版。



## v3.3.2-aurora.19 · 全界面液态玻璃 + 全新「精简界面」

**① 白色界面全部换成液态玻璃效果和主题**
截图 35/36 里设置页 9 张卡片仍是纯白实心块：Miuix `Card` 走
`CardDefaults.defaultColors()` 的默认底色，不受 aurora.18 的玻璃系数控制；
Material `SegmentedColumn` 用 `colorScheme.surfaceBright` 也是纯白系；
框架外壳 `frosted()` 的 `bar`/`card` 仍是固定白/深灰实色。

新增统一液态玻璃 API（全 App 共用）：
- `auroraLiquidGlassTint(dark)`：按玻璃效果主题返回带折射感的不透明基准色
  （水晶 / 柔雾磨砂 / 液态流光 / 棱镜彩玻 各一套深浅）。
- `auroraLiquidGlassColor()`：跟随玻璃主题 + `glassAlphaFactor()` 的半透明色。
- `Modifier.liquidGlass(shape, highlight)`：渐变底 + 白→强调色折射描边 +
  顶部高光薄层，**渐变**而非单色。

落地位置：Miuix 设置页 **9 张 Card 全部**显式传
`CardDefaults.defaultColors(color = Color.Transparent)` 并套 `.liquidGlass()`；
`MiuixTheme` 的 `surface` 与 `auroraGlass` 改液态玻璃色；
`MaterialKernelSUTheme` 的 `auroraSurface` / `nativeSurface`（含所有
`surfaceContainer*` 与 `surfaceBright`）改为 tint 后再叠半透明；
`frameColors()` 的 `bar`/`card` 与 `frosted()` 描边同步染色；
二级页 `opaquePage` 遮罩由纯白/深灰换成液态玻璃 tint 0.42/0.48。
从此切「玻璃效果主题」或「壁纸可见度」时，卡片、外壳、分段列、遮罩会一起变，
不再只有首页几张卡生效。

**② 新界面：精简界面（第 7 套风格）**
`AuroraUiStyle.COMPACT`，新增 `CompactMainFrame`：无外壳、无标签栏、无状态条、
无边框内容区；顶部仅一行 17sp 小标题 + 强调色圆点 + 1dp 渐变细线，
底部一条 44dp 纯图标胶囊（无文字 / 无角标 / 选中只显示 3dp 小圆点）。
壁纸在内容区完全清晰可见，导航结构比琉璃/影院/原生/经典都更轻。

内容层同步精简：
- 首页只保留 **核心状态卡 + 核心快捷操作**，隐藏信息卡、仓库卡、签名卡、
  更多功能、内置模块、SupportLinks 与两个分区标题。
- 设置页只保留 **检查更新 / 自定义背景 / 外观方案（含玻璃主题、壁纸可见度、
  启动动画）/ 界面风格**，隐藏 SU 兼容、内核 umount、SELinux、SU 日志、
  ADB Root、模板、卸载、发送日志等高级项。切回其它界面风格即全部恢复。

**③ 顺带**
清理 aurora.18 遗留的两处「一行两个 stringResource」排版；
中英文 strings、两个设置页下拉、MainActivity 框架分发、
`isNewFrame` / `useMiuix` 判定全部同步。



## v3.3.2-aurora.20 · 超级用户/模块白卡玻璃化 + 薄雾玻璃层

**① 白色卡片来源**
截图 37/38 的模块卡、超级用户卡、以及卡内「执行 / 卸载」白色小按钮，
走的是 Miuix `Card` 的默认 `colorScheme.surface` 与
`colorScheme.secondaryContainer.copy(alpha = 0.8f)`；aurora.19 的液态玻璃
只覆盖了设置页的 9 张卡，没覆盖这两个页面，所以还是一片白。

本轮：
- `SuperUserMiuix` 两张 `Card`、`ModuleMiuix` 模块卡全部改为
  `Modifier.liquidGlass()` + `CardDefaults.defaultColors(color = Color.Transparent)`；
- 模块卡内两处「执行 / WebUI」圆角按钮底改 `auroraGlassBrush()`，
  「卸载 / 撤销」`IconButton` 的 `backgroundColor` 改 `auroraGlassChipColor()`，
  去掉不再使用的 `secondaryContainer` 局部变量；
- `SuperUserMaterial` 展开项容器色改 `auroraLiquidGlassColor()`；
- `MaterialKernelSUTheme` 的 `surfaceBright` 由 `Color.White` 改
  `auroraLiquidGlassTint()`（带 0.24 最低遮盖），Material / 原生风格的
  `SegmentedListItem`、`TonalCard` 一并变成染色玻璃而不是纯白。

**② 图三过于透明 → 薄薄一层模糊感**
新增 `AuroraFrostVeil`：把同一份 `AuroraPageBackdrop`（含自定义图片）
再做一次 18dp 高斯模糊，以 0.20~0.48 的极低不透明度叠回去，
然后铺极淡竖向渐变蒙层。接在 `AuroraBackdrop()` 与
`FrameWallpaper()` 两处根层之后，全 App 所有页面（设置 / 首页 /
超级用户 / 模块 / 全部新框架）统一获得"像玻璃一样薄薄一层模糊"，
自定义壁纸仍清晰可辨但不再刺眼、文字不再压在图片硬细节上。

同时给玻璃底色设最低遮盖：`liquidGlassColors()` 与
`auroraLiquidGlassColor()` 的 alpha 分别下限 0.22 / 0.18，
`AuroraGlassCard` 水晶档 0.26→0.32（下沿 0.14→0.20）、
雾面档 0.46→0.50（下沿 0.30→0.34），玻璃效果主题四种材质
共同抬升一点点，配合薄雾层正好是"薄薄的一层"而不是全透明。



## v3.3.2-aurora.21 · 性能与跟手优化 + 官方全 KMI LKM

**① 卡顿根因（逐层核对）**
`AuroraPageBackdrop` 用 `rememberInfiniteTransition` 每帧驱动 `drawAurora`：
3 个 radialGradient 光斑 + 3 条二次贝塞尔缎带 + 3 个 linearGradient，
每帧新建 Path / Brush 对象；而一屏同时存在
4 个 pager 页 × (`AuroraBackdrop` 动态层 + `AuroraFrostVeil` 18dp 模糊副本)
+ `FrameWallpaper` 根层 + `opaquePage` 二级页背板，
等于 6~10 份每帧重绘的整屏 Canvas，列表滚动与切页自然掉帧。

本轮重构：
- 新增 `AuroraStaticBackdrop`：静态绘制、不注册无限动画；
- `AuroraPageBackdrop` 改为「静态内容 + `graphicsLayer` 层漂移」，
  动画值只在 layer 变换阶段读取（放大 1.10 留边，±3.2% 平移），
  **不重组、不重绘 Canvas**，帧由 GPU 合成器承载；
- `AuroraFrostVeil` 与 MainActivity 的 `opaquePage` 改静态背板，
  模糊副本不再每帧重算；
- 新增 `AuroraImageCache`：根层 / 薄雾副本 / 二级页共用一份
  自定义壁纸解码结果，切页不再重复 `BitmapFactory.decodeStream`；
- 启动动画把 `spin / cycle / pulse / reveal / flight` 从 `by` 组合阶段读取
  移到 Canvas 的 draw 阶段读取（只 invalidate 绘制，不重组整棵树），
  蝴蝶飞行由 `LinearEasing` 改 `FastOutSlowInEasing`、渐显同样改缓动，
  视觉更跟手；Pager 仍用上游 `PagerNavigationSpringSpec` 弹簧。

**② 不止一份 LKM：对齐官方全部 9 个 KMI**
官方 2026-12-13 的 #4079 把 `android17-6.18` 拆成 `kg5` / `kg6`
（大版本内 ABI 变更），本仓库此前停在 8 项旧矩阵。本轮：
- `build-lkm.yml` 矩阵 → 官方 9 项；
- `ddk-lkm.yml` 对齐官方 `ddk_release 20261202` 与
  `kmi=${kmi%-kg*}`（代际拆分 KMI 选镜像、镜像内源码目录仍是纯 KMI）；
- `aurora-build.yml` 资产计数 16 → 18，并逐个校验 9 KMI × 2 架构非空；
- `sync-production.yml` 改为 `gh release download --pattern '*_kernelsu.ko'`
  下载全部 18 份，写入 `apk-assets` 分支 `production/lkm/`，
  `SHA256SUMS.txt` 与 README 全量同步，raw 备用直链覆盖每一个 KMI；
- `ksud.yml` 的 `cp aarch64-android*-lkm/*_kernelsu.ko` 通配打包，
  18 份全部内嵌进 ksud，`boot-info supported-kmis` 与「选择 KMI」对话框
  由 ksud 自动给出完整 9 项，无需改管理器 Java 层。

**③ App 内入口**
首页新增「内核与 LKM 全量资产」玻璃卡：显示本机内核版本，
逐条列出 9 个 KMI 的 aarch64 直链（点击直达下载），
并提供完整 Release 资产页入口查看 x86_64 与 ksud/ksuinit。
精简界面仍按设计隐藏非核心卡片。



## v3.3.2-aurora.22 · 继续压掉滚动开销 + UI 精简与性能模式

**① 玻璃卡绘制从「5 个节点」压到「1 个节点」**
上一版解决了背景层每帧重绘，但列表里的玻璃卡仍是
`clip` + `background(Brush)` + `border(brush)` 三个 modifier，
外加两个高光 `Box`（各带一次 `background(Brush)`），
每次重组都新建 `Brush.linearGradient` / `horizontalGradient`。
本轮新增 `Modifier.auroraGlassSurface()`：用单个 `drawWithCache`
在 `onDrawBehind` 里一次画完渐变底、顶部提亮、折射描边与上下高光线，
Brush 只随尺寸与配色重建；前置 `clip(shape)` 负责圆角裁切。
`AuroraGlassCard` 与 `Modifier.liquidGlass()` 一起改造，
`auroraGlassBrush()` 与 `liquidGlassColors()` 改为按主题参数 `remember` 缓存。

**② 性能模式（设置页可开关）**
`AuroraBackgroundPrefs.perfMode`：开启后跳过
背景 `graphicsLayer` 漂移、`AuroraFrostVeil` 的 18dp 真实高斯模糊、
玻璃高光线，并把启动动画 2900ms→1200ms、蝴蝶飞行 2300→1000ms。
自定义壁纸按屏幕尺寸动态计算 `inSampleSize`（先读 bounds 再解码），
大图不再固定 2 倍采样，解码内存与首帧耗时明显下降。

**③ UI 精简与统一**
- 首页「内核与 LKM 全量资产」由 9 行平铺改为**默认折叠**，
  展开后是紧凑双列芯片，首屏长度大幅缩短；
- 列表玻璃卡默认圆角统一到 `AuroraGlassDefaults.CornerDp = 20dp`，
  与首页 26dp 大卡更协调；
- Miuix / Material 两套设置页、UiState、ViewModel、中英文文案全链路接入性能模式。



## v3.3.2-aurora.23 · 全风格通透玻璃，去掉白色卡片框

用户实机截图反馈：默认浅色下设置页是一块块**不透明白色圆角框**，
而自定义壁纸页的半透明玻璃卡明显更好看；要求 MIUI / Material / 原生
等所有界面风格都统一到后者，并继续优化白框。

**① 白框根因（逐层核对）**
- `MiuixTheme` 的 `auroraGlass = Color.White.copy(alpha = surfaceAlpha())`，
  `surfaceAlpha()` 浅色档 0.52 / 0.70 / 0.84 → 纯白实卡片；
- `MaterialTheme` 的 `auroraScheme.background = auroraSurface`（**不透明**
  浅蓝）直接铺满整屏，把根层壁纸盖住；
- `AuroraGlassCard` 浅色 `rimColors` 里有 `Color.White.copy(alpha = 0.98)`
  的亮白描边，`auroraGlassSurface` 还有 0.95 白色顶部高光线；
- `AuroraFrostVeil` 浅色用 `Color.White` 做柔化蒙层，整体继续泛白；
- `AuroraFrames` 外壳/内容框用 `c.border.copy(alpha = 0.85~0.9)`
  与 `Color.White.copy(alpha = 0.85)` 高光线勾边，形成明显"白框"。

**② 全风格统一到薄玻璃**
- 新增 `AuroraBackgroundPrefs.translucentGlass`（默认开），
  `surfaceAlpha()` 浅色压到 0.20 / 0.26 / 0.34，`containerAlpha()` 压到
  0.26 / 0.34 / 0.44，上限 0.72；`frameAlphaFactor()` 同步下调；
  该偏好是 Compose 可观察状态，关掉即回到原来的偏实卡片（可回退）。
- `MiuixTheme` 卡片底由纯白改 `auroraLiquidGlassTint()` 染色玻璃；
- `MaterialTheme` 的 `background` 改 `Color.Transparent`，`surface`、
  各 `surfaceContainer*`、`surfaceBright` 统一按 `containerAlpha()` 压透，
  原生风格分支同步下调，不再出现"一层容器白、另一层玻璃透"的割裂；
- `AuroraGlassCard` 容器全部用 `tint` 而非 `Color.White`，
  旧版 `topAlpha/bottomAlpha` 与四种玻璃效果档位全部重标定，
  亮白描边改中性 `0xFF5A6B78` 弱折射边（0.30）；
- `auroraGlassSurface` 顶部提亮 0.26→0.10、高光线 0.95→0.35、
  底部彩线 0.55→0.35；`liquidGlass()` 描边 0.92→0.30；
- `AuroraFrostVeil` 柔化改中性深蓝低 alpha，模糊副本 0.42→0.24，
  浅色不再整体发白；`auroraGlassChipColor()` 下限 0.28→0.18；
- `AuroraFrames` 浅色边框色改中性灰蓝，外壳/内容框 alpha
  0.85/0.9/0.8/0.75/0.7 → 0.30/0.32/0.28/0.26/0.24，
  胶囊白边 0.60→0.26、高光 0.85→0.32；
  `cardAlpha`/`barAlpha` 与 `FloatingBottomBar` 胶囊同步压透。

结果：**7 种界面风格（MIUIX / Material / 原生 / 经典 / 玻璃 / 影院 / 紧凑）
默认都像自定义壁纸页一样透出同一张背景**，只剩一层极淡折射描边，
没有实白卡片框；文字仍由深色 `on` 色 + 薄雾柔化层保证可读。



## v3.3.2-aurora.24 · 新启动界面「绝望深渊」

用户要求：做一套**炫酷、好看、绝望**的新启动界面，
并在下方以渐变形式加入「到底都绝望才会打开KSUYU」。

- 新增第 11 套 `SPLASH_DESPAIR`，并设为默认启动动画
  （一次性迁移 `splash_default_despair_v24`，老用户手动选过的偏好会被重置一次）；
  设置页 Miuix / Material 两套列表、中英文文案同步接入，
  仍可随时切回蝴蝶·飞向自由等原 10 套。
- 视觉：`drawDespairBackdrop` 深渊四段垂直渐变 + 底部暗红余烬 +
  30 条斜落灰烬雨（各自相位循环、带拖尾）+ 中心锯齿裂隙随进度张开 +
  极慢旋转大弧 + 四周暗角；`drawDespair` 9 段**破碎星环** +
  血月径向光 + 中心吞噬空洞 + 12 块下坠碎片 + 顶端将熄的一线冷光。
  主色 `0xFFE4506B` 暗红，与其余 10 套的薄荷/强调色区分，
  进度条同步换色。全部在 Canvas 的 draw 阶段读取动画状态，不重组。
- 标语 `DespairSplashText`：底部 128dp 处逐字浮现
  **「到底都绝望才会打开KSUYU」**，文字本身用
  暗红→紫→冷白→灰→暗红的 `Brush.linearGradient` 渐变刷 + 发光阴影，
  逐字上浮淡入；下方英文细线 `HOW DESPERATE MUST ONE BE`
  与一条渐变分隔线收束。性能模式下延迟与逐字间隔自动缩短。



## v3.3.2-aurora.25 · 绝望深渊特效精修

实机反馈「不够炫酷好看绝望、特效不够精致」，这轮在原第 11 套基础上重做画面层：

**① 修掉一个明显瑕疵**
旧版中心裂隙用 `Path.close()` 填充锯齿，实机是两枚实心三角「猫耳」。
改为细线锯齿主缝 + 5 条分叉裂纹 + 三层描边（暗红宽晕 / 亮红细线 / 紫偏移），
裂隙随进度张开，不再有实心块。

**② 精致特效（全部在 Canvas draw 阶段，不重组）**
- `despairBeat()` 濒死心跳：双搏动后拉平，取代匀速呼吸，驱动日冕胀缩、
  余烬亮度、刻痕与整屏极暗红闪；
- 日冕四层柔光 + RGB 色散残影（红/青 ±2.2px）+ **倾斜椭圆吸积盘**
  （`withTransform` 旋转 10 段弧，引力透镜感）；
- 破碎星环每段带一层青色错位残影，外圈刻痕随心跳提亮；
- 吞噬空洞三层递减薄边伪 bloom + 8 向**破碎镜面裂纹网** + 青色色散线；
- 下坠碎玻璃改为带旋转的 V 形碎片 + 拖尾 + 高光点（14 组），
  顶端冷光改成「坠落的光滴」；
- 背景：14 条边缘血丝曲线（单 Path 一次 stroke）、**心电基线**尖峰随 cycle 扫过、
  36 条三层景深灰烬雨、52 点噪点颗粒、短促红/青**故障切片**、底部深渊雾与加强暗角。

**③ 文字与节奏**
- 标语抽出 `DespairLine`，主行叠**极淡玻璃扫光**（无限动画只在 graphicsLayer 变换阶段读取）
  与翻转压扁的**水面倒影**；英文细线与渐变分隔线保留；
- 进度条换成 `drawDespairProgressBar`：余烬红→暗红→紫→冷白渐变 + 端点光点，
  不再出现上一版截图里那条薄荷青；
- 绝望专属展示时长 3400ms（其余样式仍 2900ms / 性能模式 1200ms），
  保证能看到一次完整心跳与全部逐字飞入。



## v3.3.2-aurora.26 · 首页实时硬件监控 + 流畅度与绝望特效再优化

**① 首页实时硬件监控（图二画圈处）**
新增 `AuroraDeviceMonitor.kt`（只读 sysfs）与 `AuroraHardwareMonitorCard`，
在两套首页的状态卡上方插入一块紧凑玻璃卡，2 行 × 4 列实时显示：
CPU 频率 / CPU 温度 / GPU 频率 / GPU 温度 / 电池温度 / 电池功率 / 整机温度 / 采样状态。

数据来源与口径：
- CPU 频率：`cpu0..7/cpufreq/scaling_cur_freq` 取最大，kHz→MHz（兜底 `policy0`）
- GPU 频率：`kgsl-3d0/gpuclk`、`devfreq/gpufreq|mali|gpu/cur_freq`，
  按 Hz / kHz / MHz 三种量级自动归一
- 温度：遍历 `/sys/class/thermal/thermal_zone*/type` 分类（cpu / gpu / skin /
  battery），`temp` 按毫度或 0.1°C 归一；电池温度优先 `power_supply/battery/temp`；
  整机温度取皮肤/外壳/主板传感器，兜底全部 zone 有效最大值、再兜底电池温度
- 电池功率：`current_now`(µA，mA 自动换算) × `voltage_now`(µV) → W，
  兜底 `power_now`(µW)；取绝对值，读不到显示「—」
- 采样 2s 一次、全程 `Dispatchers.IO`，单例 + 引用计数：只有首页在组合中才采样，
  切页/退后台立刻停；StateFlow 只重组这一张卡，不触碰整页列表

**② 流畅度（反馈「太卡顿、不跟手」）**
- `HorizontalPager` 的 `beyondViewportPageCount` 3→1：原先 4 页的背景层、
  薄雾模糊副本、LazyColumn 全部同时处于组合中争抢主线程；
  保留前后各 1 页预组合，切页仍顺滑但常驻负担减半
- 启动标语逐字动画从**组合阶段**移到 **graphicsLayer 绘制阶段**：
  旧写法 `val t by animateFloatAsState` 每帧解包 Float，13 字 × 主行/倒影
  = 26 次每帧重组；改为把 `State<Float>` 传进 `graphicsLayer { t.value }`，
  零重组、只失效 layer，帧由 GPU 合成器承载
- 逐字位移 22→14f、缩放 0.84→0.90、延迟 46→38ms、时长 480→420ms，
  文字更早稳定；倒影 0.42/0.14 → 0.34/0.10，不再糊成一团

**③ 绝望特效更精致**
- **引力涟漪**：3 圈随周期由内向外扩散并二次淡出
- **环绕星尘**：20 个微粒沿 -17° 倾斜椭圆轨道公转 + 独立闪烁相位
- 顶部两条渐隐星云冷雾带（上半屏不再纯黑）；边缘血丝随濒死心跳提亮
- 进度条端点加径向脉冲光晕与冷白高光核
- 沿用上一版的濒死心跳、日冕色散、吸积盘、破碎镜面、心电基线、故障切片



## v3.3.2-aurora.27 · 1s 硬件监控补全 + 动画时钟合并 + 更多实用功能

**① GPU 频率 / 电池功率不再显示「—」**
- GPU 频率：在原有节点上新增 MTK GED（`/sys/kernel/ged/hal/current_frequency` 等）、
  `mt_gpu`、`/proc/gpufreq/gpufreq_opp_freq`，并**通配扫描**
  `/sys/class/devfreq/*/cur_freq` 与 `/sys/class/kgsl/*/{gpuclk,devfreq/cur_freq}`；
  Hz / kHz / MHz 三种量级自动归一（iQOO Neo8 为天玑平台，GED/devfreq 命中率更高）
- 电池功率：通配扫描 `/sys/class/power_supply/*/` 下
  `current_now` × `voltage_now` 与 `power_now`，自动识别 µA/mA、µV/mV、µW/mW；
  再加**官方 BatteryManager** 兜底（`BATTERY_PROPERTY_CURRENT_NOW` +
  `ACTION_BATTERY_CHANGED` 的 `EXTRA_VOLTAGE`），绕过部分厂商的 sysfs 限制
- 采样间隔 **2s → 1s**，仍全程 IO 线程 + 引用计数

**② 流畅度**
- `isCurrentPage` 透传到首页监控卡：切到别的 pager 页立刻停采样，退到后台也不再空转
- 卡片文案改 `string-array` 资源 + `remember`，1s 重组不再执行 13 次 `stringResource`
- 启动标语从 **26 个独立动画时钟**（13 字 × 主行/倒影）合并为 **1 个 master State**，
  在 `graphicsLayer` 里按字序错峰插值并套 `FastOutSlowInEasing`；零重组，
  每帧动画回调从 26 降到 1
- 启动动画在性能模式下自动降密度：灰烬 36→14、噪点 52→18、
  环绕星尘 20→8、碎玻璃 14→6，低配机也能稳帧

**③ 打开特效更精致**
- **开场冲击波**：reveal 720ms 内两圈光环由中心一次性扩散淡出
- **事件视界亮弧**：黑洞边缘两段旋转极亮细弧
- 文字：呼吸辉光带 + 玻璃扫光 + 横向扫描线；
  翻转文字倒影换成**渐变镜面光带**（不再出现糊成一行的反字）

**④ 其他实用功能（监控卡点击展开）**
新增设备负载区：可用/总内存、1 分钟负载均值、电池电量、充电状态、已运行时长，
以及「复制硬件快照」按钮（纯文本，可直接贴进诊断报告）。
数据源：`ActivityManager.MemoryInfo`、`/proc/loadavg`、BatteryManager sticky 广播、
`SystemClock.elapsedRealtime()`，不申请任何新权限。


## v3.3.2-aurora.27 · 硬件监控补全、1s 采样、一键隐藏环境、动画再精修

### ① 频率/温度/功耗读不到的问题

真机截图显示只有 CPU 频率 900 MHz 出得来，其余全是「—」；有 root 时电池功耗与 GPU 频率仍缺。
这轮把 `AuroraDeviceMonitor.kt` 完整重做：

- **采样 2000ms → 1000ms**（文案同步 2s → 1s）；仍全程 `Dispatchers.IO`、单例引用计数，只有首页在组合中才采样。
- **补标准 Android 电池 API**（无需 root、无需权限）：`ACTION_BATTERY_CHANGED` 的 `EXTRA_TEMPERATURE`(0.1°C) 与 `EXTRA_VOLTAGE`(mV)，`BatteryManager.BATTERY_PROPERTY_CURRENT_NOW`(µA)。电池温度优先 sysfs、再 API、再 thermal zone；功率 `W = |µA × mV| / 1e9`，这就是"有 root 也不显示电池功耗"的兜底。
- **GPU 频率全路径**：在原有 5 条候选外，扫描整个 `/sys/class/devfreq/` 中包含 gpu/mali/kgsl/adreno 的 `cur_freq`，并补 `kgsl-3d0/gpuclk`、`/sys/kernel/gpu/gpu_freq`、Mali `clock` 等；单位按 Hz / kHz / MHz 三档自动归一（>1e7 除 1e6，>1e4 除 1000，其余视为 MHz）。
- **温度分类关键词扩展**：CPU 加 `tsens/mtkts/cpuss/cluster/ddr/npu/modem` 等，GPU 加 `mali/adreno/kgsl/g3d`，整机加 `skin/shell/board/case/pa_therm`；CPU 温度分类未命中时退到 soc/ap 类，整机温度兜底全部 zone 最大值。
- **root 批量读取兜底**：直读不到的节点，用一次 shell 命令批量 `cat` 全部 thermal/GPU/电源/CPU 路径（不是每节点各起一次 su），每 3 次采样才刷新一次并缓存复用，1s 主采样不受 su 启动开销影响。无 root 时 cat 仍受权限限制、返回空，不崩不卡。
- CPU 频率扩到 `cpu0..11` 与 `policy0..11`，kHz→MHz 归一；电池 sysfs 功率补 `power_now`、多 power_supply 目录与 µV/mV/V 单位归一。

### ② 一键隐藏环境（自己去 GitHub 和玩机社区找过）

调研了 KernelSU 模块库（ReSuSFS / PlayIntegrityFix）、酷安「KernelSU - 隐藏环境篇」与「新手小白保姆级 Root 隐藏环境搭建」、XDA/1ndev Wiki 的 Modern Android Root Hiding、susfs4ksu 与 SUSFS Auto Hide Settings 文档、ksud feature 与 App Profile Umount modules 文档、Bilibili 小米14 实机堆叠记录。

社区共识是**分层生态而非单个模块**：内核层 SuSFS（抹掉 mount/路径/inode 痕迹）→ Zygisk 环境（ReZygisk/NeoZygisk/ZygiskNext）→ 隐藏 Zygisk/root 环境（Shamiko/Zygisk Assistant/TreatWheel）→ 完整性（TrickyStore(OSS)+keybox+target.txt、PlayIntegrityFork/PIF、TEESimulator）→ 应用痕迹（HMA-OSS、LSPosed/Vector）→ 系统状态（USB 调试、开发者选项、挂载痕迹、BL 状态）→ 检测器验证（Momo / Duck / Applist Detector / SPIC）；KernelSU 原生还有 `ksud feature kernel_umount`、`selinux_hide` 与 App Profile 的 Umount modules。

据此新增 `AuroraHideEnv.kt` 与首页「一键隐藏环境」卡片：

- **分层体检**：5 层 19 个检测点，只读检查模块目录、配置文件、ksud feature、系统设置与 mountinfo，给出环境分 / 就绪数 / 每项详情与待办说明。
- **一键隐藏**：只自动尝试 `ksud feature set kernel_umount 1` / `set selinux_hide 1` / `feature save` 三项可回退的内核特性，逐项反馈结果并自动复检；**不擅自刷模块、不写第三方配置、不改系统设置、不关 USB 调试**。内核未工作时如实提示"仅能本地体检"。
- **配置脚本**：一键复制只读生成的 shell 清单（分层待办 + 建议安装顺序 + 验证方式），危险项全部注释掉由用户自己决定。
- **入口**：KernelSU 模块库、酷安隐藏环境篇、上游仓库、PlayIntegrityFix 仓库直达。

诚实边界：管理器无法凭空实现内核级隐藏，SuSFS/keybox/HMA 等必须由用户在匹配证书的内核与模块层完成；这不等于任何 App 都检测不到，社区方案也在持续更新。

### ③ 动画特效更精致 + 修标语截断

- **修掉「…打开K」截断**：v25 起标语被放进固定 320dp 容器，部分机型 13 字放不下被裁；改为整行宽度、字号 19→18sp、字距 0.8→0sp，逐字延迟 38→30ms、时长 420→360ms，全部文字约 1.2s 内稳定，远早于 3400ms 结束。
- 新增：文字上方随扫光呼吸的渐变光带、扫光加宽到 88dp、进度条接近完成时端点绽放 8 道星芒、日冕衍射冷暖双环（心跳时微错位）、中心空洞三层薄边随心跳偏移 + 两道引力透镜偏心弧、近景灰烬雨末端高光点。
- 沿用上一版的濒死心跳、吸积盘、破碎镜面、心电基线、故障切片、环绕星尘；逐字动画仍在 `graphicsLayer` 绘制阶段读取，零重组。


## v3.3.2-aurora.28 · Shizuku 授权 + 内置无线调试 + 动画/流畅度优化

发布方式：main 源码同步后打 `v3.3.2-aurora.28` 标签，由
`Aurora Manager Build` 正式链编译、重打包、校验证书并发布 Release。

### ① Shizuku 授权（用于获取温度）
- 新增 `AuroraShizuku.kt`：`rikka.shizuku.Shizuku` 封装 binder 状态、
  `checkSelfPermission()` / `requestPermission()`、服务版本与 uid，
  `exec()` 以 shell(uid 2000) 身份执行命令（13.1.5 的 `newProcess` 为 private，
  用反射调用官方同一入口，失败静默回退）。
- `AndroidManifest.xml` 增加 `moe.shizuku.manager.permission.API_V23`
  与 `rikka.shizuku.ShizukuProvider`（authority `${applicationId}.shizuku`）。
- 依赖 `dev.rikka.shizuku:api:13.1.5` 与 `provider:13.1.5`。

### ② 内置无线调试
`AuroraShizukuCard` 显示开发者选项 / 无线调试开关状态与端口，提供：
请求授权、打开 Shizuku、跳转无线调试设置、经 Shizuku 的
`settings put global adb_wifi_enabled 1` 一键尝试开启、
读取 `getprop service.adb.tls.port`、重新采样、展开 5 步配对引导。
授权用轻量轮询刷新状态，不注册静态 listener，避免泄漏。

### ③ 温度链路
`AuroraDeviceMonitor.shellBatch` 改为三级兜底：root shell → Shizuku shell → 普通 sh，
仍是一次命令批量 cat 全部节点、每 3 次采样刷新缓存，1s 主采样不受影响；
新增 `refreshNow()` 供「重新采样」立即清缓存。
无 KSU 内核但 Shizuku 已授权时，thermal/GPU/power_supply 节点由 shell 身份补齐。

### ④ 流畅度
启动动画批量绘制：36 条灰烬雨合并为 3 条 Path + 1 组 drawPoints，
52 点噪点合并为 3 组 drawPoints，20 个星尘合并为 4 组 drawPoints，
每帧绘制调用数显著下降；逐字动画继续在 graphicsLayer 绘制阶段读取。

### ⑤ 动画特效
新增濒死心跳余烬脉冲、血月衍射冷暖弧、从事件视界垂落的「泪痕」渐变细光；
沿用日冕色散、吸积盘、破碎镜面、心电基线、故障切片、引力涟漪、
端点星芒与渐变标语。

### 诚实边界
Shizuku 给的是 shell 权限（uid 2000），不是 root；配对码必须在 Shizuku App 内输入，
本 App 只能引导与跳转；非 root 启动的 Shizuku 服务每次重启后会停止。
部分 ROM（MIUI/ColorOS/Flyme）还需开启「USB 调试(安全设置)」或关闭权限监控。

## v3.3.2-aurora.29 · 免 root 个性化 + 温度链路真修 + 独立无线调试 + 新图标

发布方式：main 源码同步后打 `v3.3.2-aurora.29` 标签，由
`Aurora Manager Build` 正式链编译、重打包、校验证书并发布 Release。

### ① 免 root 的「外观与个性化」中心
新增 `AuroraPersonalize.kt`：首页一张默认折叠的卡片，把原本散落在设置页的
外观能力集中展示，全部读写同一份 SharedPreferences，不需要 root / Shizuku：

- 7 套界面风格（MIUIX 玻璃 / Material / 原生 / 经典 / 水晶玻璃 / 影院 / 紧凑）
- 16 套背景方案 + SAF 自定义壁纸（`takePersistableUriPermission` 后写入 `imageUri`）
- 12 套启动动画，点击 chip 即通过 `AuroraSplashController.showOnce()` 试播
- 4 套强调色、3 档玻璃质感、4 种玻璃材质、3 档背景可见度、8 套一键预设
- 性能模式 / 背景动效 / 通透玻璃开关

分组用 `LazyRow` 横滑，避免首页被十几个按钮撑成长列表。

### ② 修好「Shizuku 已授权但 CPU/GPU 温度仍显示 —」
根因：App 进程被 SELinux 挡住 `/sys/class/thermal`、`/sys/class/devfreq` 等目录的
`listFiles()`，`thermalZones` 与 `shellPaths()` 都为空，shell 兜底命令里根本没有
thermal 节点，自然读不到 CPU/GPU 温度与 GPU 频率。修复：

- `AuroraDeviceMonitor.shellBatch()` 改为**由 shell 用 glob 展开路径**，
  一次命令同时发现并读取 `thermal_zone*/type|temp`、CPU/GPU 频率、
  `power_supply/*` 等节点（`[ -f ]` 过滤 + `head -n 1` 减少输出）。
- 四级兜底 root shell → Shizuku → 本地 sh → App 直读，结果合并；
  `thermalZones` 随缓存用 `buildThermalZones()` 刷新（读 shell 发现的 type），
  `gpuFreq()` 也从 shell 发现结果扫描 devfreq/kgsl/GED 节点。
- 新增 `shellReadCount` / `shellChannel` 两个 StateFlow 供界面诊断。
- `AuroraShizuku.exec()` 改为遍历 `declaredMethods` 找 `newProcess`，
  兼容不同 Shizuku 13.x 签名，并保留 `lastError`；卡片新增
  「温度通道 · 读到 N 个节点 · 最近错误」诊断行。

### ③ 内置无线调试不再依赖 Shizuku
新增 `AuroraWirelessAdb.kt` 与独立卡片：

- 状态读 `Settings.Global`，端口用普通进程 `Runtime.exec("getprop ...")`
- 开启开关四通道降级：adb 一次性授权 `WRITE_SECURE_SETTINGS` 后直写 →
  root shell → Shizuku → 本地 sh → 纯引导（跳转系统设置）
- 没装 Shizuku、服务起不来或被杀时，开发者选项跳转、无线调试设置、
  配对步骤、端口读数、「复制授权命令」仍全部可用
- `grantCommand()` 给出 `adb shell pm grant <包名> android.permission.WRITE_SECURE_SETTINGS`
- Manifest 新增 `<uses-permission WRITE_SECURE_SETTINGS>` 与 `<queries>`（Android 11+
  包可见性，让 Shizuku 安装检测拿到真实结果）

### ④ 第 12 套启动动画「新星」与流畅度
`AuroraBackgroundPrefs.SPLASH_NOVA` + `drawNova()`：白热核心、六色衍射环、
18 条旋转射线、双冲击波、60 点星尘（合并为 3 组 `drawPoints`），
整屏绘制调用数保持常数；性能模式下启动时长压到 1.2s。
监控仍是 1s 一次、每 3 次才做一次 shell 发现，中间帧复用缓存。

### ⑤ 重新设计的 App 图标 + 可自定义图标
重绘 `ic_launcher_foreground.xml`（双层星轨 + 极光弧带 + 渐变晶体 + 星点）；
新增深渊裂隙 / 薄荷薄雾 / 银翼三套 adaptive icon 变体，
Manifest 用 4 个 `activity-alias` 承载 LAUNCHER 入口，
`AuroraIconPrefs.apply()` 先启用目标再禁用其他，避免桌面图标空窗。

### ⑥ 一键隐藏环境继续补全
新增 3 个零 root 自查点（无线调试开关、Shizuku 授权痕迹、
WRITE_SECURE_SETTINGS 授权状态），`applySafe()` 在已 adb 授权时可回退地
关闭无线调试，配置脚本补「无 root 自查」步骤与「收敛调试痕迹」入口。

### 诚实边界
Shizuku 给的是 shell(uid 2000)，不是 root；配对码必须在系统弹窗或电脑 adb 输入，
普通 App 无法自行配对；WRITE_SECURE_SETTINGS 需 adb 授权一次才具备直写能力；
图标切换依赖系统 activity-alias，个别桌面刷新有延迟；安装管理器不等于获得 root。

## v3.3.2-aurora.30 · Shizuku 真修 + 相册自定义图标 + 首页分页 + 通知栏配对助手

- **温度链路真因补齐**：Shizuku 13.1.5 的 `newProcess` 是 private static 隐藏 API，
  R8 会把未直接调用的私有方法裁掉，导致「已授权 · 读到 11 个节点 · 未找到
  Shizuku.newProcess」。proguard-rules.pro 增加 keepclassmembers 保活，
  exec 改用精确签名 + 遍历兜底 + 错误流诊断，并新增「自测节点」。
- shellGlobs 扩到 thermal_zone 双路径、hwmon、devfreq、kgsl、GED、电源节点；
  CPU/GPU 温度在 type 分类失败时用全部 thermal zone 峰值兜底，不再直接显示「—」。
- **相册自定义图标**：`ShortcutManager.requestPinShortcut` + `Icon.createWithAdaptiveBitmap`
  把选中的图片做成桌面固定快捷方式；重绘极光晶核前景（双层星轨 / 渐变双晶体 / 星点）。
- **首页不再长滑**：新增 `AuroraHubCard` 把调试 / 外观 / 隐藏 / Shizuku 四张卡收进分页；
  外观面板改 5 个内部分页（风格 / 背景 / 动画 / 图标 / 细节），一次只渲染一屏。
- **启动动画全局精修**：12 套共用暗角 + 颗粒 + 斜向扫光 + 上下柔化带，
  每帧绘制调用数为常数；默认时长 2500ms，性能模式 1100ms。
- **无线调试配对助手**：常驻通知显示调试端口与三个操作（打开设置 / 复制授权命令 /
  重新采样），并如实说明配对码由系统弹窗生成，普通应用不能生成或静默激活。
  `service.adb.tls.port` 明确标注为 connect 端口而非配对端口。

## v3.3.2-aurora.31 · 按设备能力收敛调试入口 + GPU 频率 + 全量 LKM + 图标三通道

- 新增 `AuroraRootState`：IO 线程探测 KSU 内核 / su(uid 0) / Shizuku 授权，缓存为 StateFlow。
  root 设备隐藏 Shizuku 与内置无线调试；无 root 且 Shizuku 已授权时只隐藏内置无线调试。
- `adbConnectPort()` 改 root shell → Shizuku → 本地 sh 三级读 `service.adb.tls.port`；
  通知读不到端口时用 `<调试端口>` 占位，不再把「未读到」写进 adb connect 命令。
- Shizuku exec 增加 `/system/bin/sh` 绝对路径形式兜底，保留错误流诊断。
- `gpuFreq()` 宽扫描 shell 发现的全部频率类节点（排除 CPU policy / max/min），
  按 Hz/kHz/MHz 归一取最大，兼容 kgsl / GED / devfreq 自定义路径。
- 隐藏环境新增「设备能力 · 只读」层、调试端口暴露、已配对设备清单；一键隐藏
  可通过 adb 直写 / Shizuku / root shell 收敛无线调试；新增复制体检报告。
- App 内 LKM 资产卡列出 9 KMI × 2 架构 = 18 份直链并可一键复制全部；直链更新到本版 tag。
- 自定义图标改 root / Shizuku / adb 三通道：优先 pm enable/disable，回退本地 API；
  相册图片用 setDynamicShortcuts 承载，桌面支持时再尝试固定快捷方式。
- 12 套启动动画共用层新增双色呼吸光晕、三圈色散残影与两段旋转细光弧。

## v3.3.2-aurora.32 · 玻璃雾感背景 + root 收敛外观 + 图标原地替换 + 环境检测补齐

- 新增「玻璃雾感」偏好（轻 / 标准 / 强）：自定义图片先画高斯模糊底（8/16/26dp），
  再低不透明度叠回清晰层，最后铺中性深蓝竖向渐变玻璃蒙层；`AuroraFrostVeil`
  模糊副本同步增强，新框架根层也补薄雾层，性能模式降级为纯蒙层。
- `AuroraHubCard` 按 root 状态收敛：root 设备首页移除「外观」分页，
  显示「设置 → 外观与体验」引导；设置页外观功能全部保留。
- 自定义图标改为**原地替换**：停止 `requestPinShortcut`（不再产生桌面第二个图标），
  进入图标页即 `removeAllDynamicShortcuts` 清理旧痕迹；新增 4 套 activity-alias
  共 8 套内置图标，root / Shizuku / adb 走 `pm enable/disable`，失败回退本地 API。
- 隐藏环境新增只读检测点：SELinux 状态、ro.debuggable、ksud 版本、
  Shizuku 服务版本、模块目录数、超级用户数、su 二进制与 Magisk 痕迹；报告同步补充。
- 硬件监控展开区新增 CPU 各核频率、GPU 频率命中节点与采样通道诊断。

## v3.3.2-aurora.33 · root 完全收敛 + GitHub 一键隐藏 + 文字参数 + 官方功能直达

- `AuroraHubCard`：root 设备整块工具中心不渲染（无标题、无状态、无任何提示），
  隐藏环境改为独立紧凑卡；非 root 显示「Shizuku / adb 已授权」或「未授权」。
- 新增 `AuroraHideInstall`：查过酷安 knjw_hide 教程、KernelSU 模块库、
  HMA-OSS 上 KSU 顺序教程与各模块 GitHub Releases，按分层栈提供 8 个可勾选模块
  （默认 ZygiskNext / HMA-OSS / TrickyStoreOSS / PlayIntegrityFork），
  解析 latest release 的 zip 资产并交给上游 `flashModule()` 顺序刷入，
  之后应用可回退 ksud 特性。Shamiko / knjw_hide 未开源到 GitHub，只给教程直达。
- 隐藏环境卡重绘：标题 + 环境分胶囊 + 单行横滑操作，分层清单与一键刷入面板默认收起；
  清单按层分页、垫可读玻璃底板，红色未就绪项与详情文字不再被壁纸吃掉。
- 新增 `AuroraTextPrefs`：文字颜色（自动 / 亮字 / 暗字 / 高对比）、
  字号（小 / 标准 / 大）、强度（标准 / 增强 / 极强），在「外观 → 细节」调节，
  Aurora 卡片即时重绘；框架原生页面跟随系统主题。
- 新增「官方功能直达」卡：逐文件对照 `tiann/KernelSU` main，官方 261 个 Kotlin
  与全部 res 在本仓库 main 已 0 缺失（另有 15 个 Aurora 自研文件），
  把模块仓库 / 调色板 / App Profile 模板 / 超级用户日志 / 安装刷入接出首页入口。
- 首页不再长滑：工具中心收敛、各面板默认折叠、清单按层显示。

## v3.3.2-aurora.34 · 内置 18 份官方 LKM + 完整重启 + 检测面体检

- 把 9 KMI × aarch64/x86_64 = 18 份匹配证书的 `kernelsu.ko` 内置进 `assets/lkm/`（约 7.4 MB）。
  新增 `AuroraLkmLocal`：只读探测 uname -r / ABI / Android 版本，按官方 KMI 矩阵推断并高亮
  命中资产；首页新卡可导出命中 LKM 到私有缓存、复制路径、展开 18 份清单。
  不自动加载 KO、不刷 boot、不改系统分区。
- 一键隐藏补「完整重启设备」：模块挂载在 post-fs-data / init 阶段建立，软重启只重启
  zygote/system_server，不重走内核与 init；上游 issue #1778 记录 soft-reboot 重复拉起守护
  进程导致黑屏。新增「仅重试失败项」，超时收敛到 15s/30s，失败不阻断后续模块。
- 新增「检测面 · 反检测」层：20 个检测器包名（ADPDEDT 名单）、检测器私有目录、MT2、
  内核编译主机痕迹、fingerprint/security_patch 一致性、maps 注入与 memfd、Zygisk 守护进程、
  ro.secure、BL 锁属性；原有 6 层与全部只读项保留。
- 体检新增「修复建议」：按未就绪必选项给出层 / 检测点 / 具体动作 + 分层顺序 +
  检测器复验 + 社区来源，可一键复制；配置脚本同步补检测面与完整重启提醒。
- 继续查酷安隐藏环境篇 / knjw_hide v1.7.2 / KernelSU 官方文档 / ADPDEDT /
  issue #1778 / HMA-OSS 上 KSU 顺序教程与各模块 Releases；一键隐藏目录 8 → 12 个模块，
  新增 ADPDEDT、ZN-AuditPatch、NoMount-Suite、NyaZygisk。

## v3.3.2-aurora.35 · 无 root 仅检查 / LKM 导出到手机存储 / UI 可读性

- `AuroraHideEnvCard` 按 root 能力分流：无 root 标题「环境检查」，只保留
  体检 / 分层清单 / 复制报告 / 修复建议四项只读操作；一键隐藏、配置脚本、
  模块库、教程、整个 GitHub 刷入面板（含完整重启、重试失败项）全部不渲染。
  工具中心对应分页「隐藏」→「检查」；`AuroraHideInstall.run()` 加 root 硬门槛。
- LKM 导出从 `/data` 私有缓存改到**手机公共存储**：`MediaStore.Downloads` 写
  `下载 / KSUYU / lkm`（`/sdcard/Download/KSUYU/lkm/`），无需存储权限、分区存储合规，
  同名旧条目先删再写、写完清 IS_PENDING，复制可见路径 + content Uri 清单。
  低于 Android 10 明确提示，不静默失败。
- UI：工具中心 / 环境检查 / 无线调试 / 内置 LKM / 官方功能直达卡片内容区
  统一垫可读玻璃底板；次级文字对比度整体提升（不改用户已存偏好）；
  刷入面板操作行改横滑修掉「清除结果」竖排，chip 加最小宽度防截断。

## v3.3.2-aurora.36 · UI 精修（视觉统一）

- 全 App 卡片圆角统一 22dp、内边距统一 12dp（原先 20/24 混用），
  `AuroraGlassDefaults.CornerDp` 同步为 22，列表卡与首页大卡同一节奏。
- `auroraGlassSurface()` 新增一次斜向玻璃反光（强调色低透明度线性渐变），
  仍在同一 `drawWithCache` 内、绘制调用恒定；顶部白高光略收减少眩光。
- `auroraReadablePanel()` 改三段渐变（底色 → 极淡强调色 → 底色），
  可读底板更自然，文字对比度不变。
- 新增独立仓库 [lyu323/ksuyu-kernel-launcher](https://github.com/lyu323/ksuyu-kernel-launcher)
  「内核启动器 · 内核驱动器」：纯 Java、零权限、零联网的只读诊断与
  用户确认式 LKM 加载工具，不含提权利用、漏洞利用、绕过检测代码。

## v3.3.2-aurora.37 · 浅色文字对比度修复 + 内核驱动器 v1.1.0

- 真因：`AuroraWirelessAdb` / `AuroraShizuku` / `AuroraPersonalize` 把前景字
  硬编码为 `0xFFEAF2FA`（近白），浅色主题 + 浅色玻璃底板下几乎不可见；
  工具中心 chip 主色也是写死的浅青 `0xFFB9F0FF`。
- 三张卡全部改走 `AuroraTextPrefs.fg()`；新增主题感知墨色
  `auroraAccentInk / auroraCyanInk / auroraAmberInk`，深色主题保持亮薄荷/亮青/琥珀，
  浅色主题自动换同色系深墨；状态文字、chip 主色、强调提示全部接入。
- `auroraReadablePanel()` 浅色侧基色略加深、最低遮盖 0.30 → 0.42，深色侧不变；
  文字颜色 / 字号 / 强度自定义照常生效。
- 配套 [lyu323/ksuyu-kernel-launcher](https://github.com/lyu323/ksuyu-kernel-launcher)
  升级 v1.1.0：硬件只读自检、安全自检、复制加载命令、报告附硬件快照、UI 22dp 统一。

## v3.3.2-aurora.38 · 桌面应用挂件 + UI 统一

- 新增 `AuroraWidgetProvider`（AppWidgetProvider）：桌面「原子组件 / 小组件」列表里
  出现「KSUYU 硬件监控」挂件，圆角渐变玻璃卡显示 CPU/GPU 频率、CPU/电池/整机温度、
  电池功率与采样时间；整卡点击打开管理器，刷新按钮立即采样。
- 挂件数据：App 前台由 `AuroraDeviceMonitor` 每 5s 节流推送，后台由 AlarmManager
  每 60s 兜底，系统 30min 周期再兜一层；采样统一走 `sampleOnce()` 加同一把锁，
  不新增权限、不联网、不后台常驻服务。
- 首页硬件监控卡展开区新增「添加桌面挂件」（`requestPinAppWidget`，不支持时给手动引导）
  与挂件说明；底部提示追加「展开可添加桌面挂件」。
- UI 统一：首页硬件卡圆角 24→22dp、内边距 14→12dp，与全 App 玻璃卡一致；
  中英文挂件文案补齐。
- 配套 [lyu323/ksuyu-kernel-launcher](https://github.com/lyu323/ksuyu-kernel-launcher)
  升级为**完整内核驱动器项目** v2.0.0：kernel/ 162 个驱动源码、uapi/、DDK 构建链、
  build-driver.sh、18 份匹配证书 LKM 产物、DRIVER.md；App 前端更名「内核驱动器」。

## v3.3.2-aurora.39 · 实时挂件 / root 三态 / 月蚀晶核图标 / 驱动状态

- 挂件推送 5s → **1s**，与硬件采样同频（前台实时）；后台 60s 不精确闹钟兜底；
  `AuroraDeviceMonitor.sampleOnce()` 加 5s 缓存的 root 三态探测：
  未获取 / 临时 root（su 可用但 `isFullFeatured()` 为假）/ KSU 完整授信。
  挂件新增状态行，分别给提示、临时标记与工作中标识，时间显示到秒。
- 新默认自适应图标「月蚀晶核」：`ic_launcher_bg_eclipse` 深空极光渐变 +
  `ic_launcher_eclipse_fg` 双环星轨 / 四片晶体蝶翼 / 中心光核 / 星点；别名图标切换不受影响。
- 新增 `AuroraDriverStatusCard` 并接入 Miuix / Material 首页：三态、内核 KSU 版本、
  内核与管理器 UAPI、授信、LKM 模式、内置 LKM、安全模式、su 兼容、超级用户数、复制诊断。
- 全部 12 套启动动画共用 `drawSplashPolish` 新增 6 点旋转星轨尾迹与边缘流光带，
  绘制调用数仍为常数、性能模式跳过。
- 内核驱动器项目 [ksuyu-kernel-launcher](https://github.com/lyu323/ksuyu-kernel-launcher)
  升级 v2.1.0：产物校验脚本接入 CI 门禁、`/proc/modules` 驱动加载状态、DRIVER.md 三态与校验章节。

### v39 叠加：棱镜翼核图标 / 挂件实时服务 / root 三态挂件行 / 动画精修

- 新增第 9 套「棱镜翼核」图标变体（`ic_launcher_bg_nova` + `AliasNova`），
  `ic_launcher_foreground` 重绘为双翼渐变棱镜 + 菱形晶核；原有别名与月蚀图标共存。
- 新增可选 `AuroraWidgetLiveService`（dataSync 前台服务）：开启后挂件每秒更新，
  不受 App 前后台限制；常驻通知一键关闭，关闭时回到 60s 闹钟兜底；
  App 前台推送节流由 5s 去掉，与 1s 采样同频。
- 挂件新增 root 状态行（`AuroraWidgetRoot` 10s 异步缓存，不阻塞渲染）：
  「未获得 root · 仅只读监测」/「临时 root（无 KSU 驱动）· 重启可能失效」/
  「KSU 驱动工作中 · root 已就绪」，点刷新强制重探；角标显示「实时」。
- 首页硬件卡展开区加实时刷新开关；12 套动画共用精修层加边缘色散光带、
  8 道终点星芒、12 线细网格脉动（各合并为单次绘制，性能模式跳过）。
- 配套内核驱动器 v2.1.0：`tools/check_driver.py` 纳入 CI 门禁、
  `prebuilt/SHA256SUMS.txt`、`DRIVER.md` 自检章节，前端安全卡展示驱动规模。

## v3.3.2-aurora.40 · 挂件重复 id 修复 / 新默认图标 / 驱动推荐 LKM

- **修复桌面挂件双 root 行**：布局里曾有两个 `@+id/w_root_state`（标题下方与底栏各一），
  `setTextViewText` 只更新其一，导致截图同时出现「未获得 root」与滞留的「正在检测 root 状态…」。
  现统一为唯一状态行（色点 + 本地化文案），底栏只留时间。
- **修复数值裁切**：数值区改为两行 × 三列全 `wrap_content`，不再用 `weight` 撑高；
  所有文本 `includeFontPadding=false` / `maxLines=1`，`minHeight` 90→110dp、
  `targetCellWidth/Height=3×2`，小尺寸格子不再切掉温度值。
- **挂件实时开关上桌面**：新增「实时 / 关闭」胶囊，点一下启停 1s 前台服务，
  角标显示「● 实时」；首页硬件卡开关与桌面状态双向同步。
- **root 探测不再卡在「正在检测」**：`AuroraWidgetRoot` 改为 Level 枚举 + 首帧轻量 JNI 检查，
  探测完成用最近一帧快照立刻重绘；状态文案走中英文资源，不再硬编码。
- **新默认图标「极光棱环」**：三层棱环 + 六边晶核 + 极光弧 + 星点，深空靛紫渐变底；
  `application` 与 `AliasAurora` 图标同步更新，图标列表 9 套不变。
- **UI/动画**：硬件卡加极光状态色条；挂件玻璃底改双层渐变 + 顶部高光 + 右上冷光斑；
  12 套启动动画共用层加流光彗尾（旋转渐变弧 + 端点光点，2 次绘制，性能模式跳过）。
- **内核驱动器 v2.2.0**：状态卡新增「推荐 LKM」与「复制加载命令」（按 uname/ABI 生成
  `adb push` + `ksud insmod`），卡片圆角统一 22dp，自检报告补完整性门禁结论，
  `tools/check_driver.py` 支持 `--json` 结构化输出。

## v3.3.2-aurora.41 · 划后台仍 1s 实时 / 温度兜底 / 更多指标

**① 划掉后台仍实时**
- 挂件 `onEnabled` / `onUpdate` 自动 `ensureLive()` 开启 1s 前台服务，不再需要手动点「实时」；
  `hasWidgets()` 保证没有挂件实例时不留常驻通知。
- 新增 `AuroraWidgetWakeReceiver`：开机 / LOCKED_BOOT_COMPLETED / 应用替换 /
  60s 守护闹钟 / 划掉最近任务后 3s 短闹钟，都会尽力拉起服务并立即渲染一帧；
  服务 `onTaskRemoved` / `onDestroy` 排短闹钟自我恢复，`START_STICKY`。
- 首页展开区加「电池优化白名单」入口，引导排除省电冻结（vivo/OriginOS 关键）。

**② 数值不再全「—」（截图根因）**
- `renderLatest()` 曾读 `AuroraDeviceMonitor.snapshot.value`；`sampleOnce()` 只返回结果不写 StateFlow，
  于是 root 探测完成后的重绘会用**默认空快照**把整卡数值覆盖成「—」。
  现在 `sampleOnce()` 同步写 StateFlow，Provider 另存 `lastSnap`，重绘一律复用最近真实帧。
- `shellBatch()` 失败门控：通道全失败时 20s 内不重试且保留旧缓存；
  `probeRootLevel()` 同样加 30s su 失败门控，避免无 root 后台广播每次起 su 卡住 goAsync。
- 温度链补：thermal_zone 固定索引 0..31 直读（不依赖被 SELinux 挡的 listFiles），
  `cpuFreq()` 扫 shellCache 发现的 cpufreq/policy 节点，
  CPU/GPU/整机温度链路末尾统一用零权限 BatteryAPI 电池温度兜底，
  `gpuTemp` 新增上屏，采样通道写进快照。

**③ 显示更多**
挂件扩到 3×3 格：3 行 × 3 列数值（新增 GPU 温度、可用内存、电量），
再加「负载 / 运行 / CPU 核数」与「采样通道」两行，时间精确到秒；
`aurora_widget_info` 目标格改 3×3、minHeight 150dp。

**④ root 状态**：`render()` 直接采纳采样帧里的 rootLevel（5s 缓存），
不再在后台渲染路径里额外起 su；`AuroraWidgetRoot.adopt()` 同步内部缓存。

## v3.3.2-aurora.42 · 真正自动实时 / GPU 频率节点 / 后台隐藏

**① 自动实时（划掉后台也能自己回来）**
根因：Android 12+ 禁止后台广播 `startForegroundService`（`ForegroundServiceStartNotAllowedException`），
v41 的守护接收器从广播直接起服务必然被系统拒绝，自动实时形同虚设。本版：
- `setAlarmClock` 精确闹钟是少数合法的后台启动 FGS 豁免窗口，新增
  `ACTION_START_FGS`：普通守护广播只写偏好并排 1.2s 精确闹钟，闹钟回调里再启动服务；
- `MainActivity.onCreate` 与首页硬件卡可见时走前台上下文直接 `ensureLive()`；
- 开机 / 应用替换 / APPWIDGET 更新 / 60s 守护 / 划掉最近任务 全部汇入守护链；
  服务 `START_STICKY` + `stopWithTask=false` + 进程内 `isRunning` 真实状态；
- 挂件角标区分「● 实时 / ● 守护 / ● LIVE」；声明 `SCHEDULE_EXACT_ALARM` 与
  `USE_EXACT_ALARM`，精确闹钟不可用时回退普通闹钟，不静默失败。

**② GPU 频率不再显示「—」**
- `shellGlobs()` 扩充高通 kgsl（`gpuclk` / `max_gpuclk` / `devfreq/*freq*`）、
  MTK ged（`*freq*` / `*frequency*`）、`devfreq/*freq*`、平台 gpu 目录、
  `mali` 设备节点与 `/proc/gpufreq/*freq*`；
- `parseBatch()` 保留原始文本，新增 `firstNumber()` 从
  `"850000000 Hz"` / `"freq=850000"` / `"[0] 850000"` 里取首个数字；
- `gpuFreq()` 改为两轮候选（GPU 专属关键词优先，再通用 devfreq），
  Hz/kHz/MHz 三量级归一后取最大合理值，并把命中节点写进 `gpuSource`；
  挂件「采样通道」行追加 `· GPU <节点名>`，方便核对数值来源，不臆造频率；
- `/proc/loadavg` 加入 shell 兜底，修复「负载 —」。

**③ 后台隐藏与保活**
- 新增 `AuroraStealthPrefs`：静默通知（IMPORTANCE_MIN 渠道、无状态栏图标与声音、
  锁屏不可见、极简文案、去掉关闭按钮）与隐藏最近任务卡片
  （`AppTask.setExcludeFromRecents`，一键清后台不会划掉实时服务）；
- 首页硬件卡展开区新增「后台隐藏与保活」分区：服务状态文案 + 两个随时可关的开关；
  原有电池优化白名单入口保留；隐藏只影响通知与任务卡片，不改采样数据。

## v3.3.2-aurora.43 · 10s 看门狗 / 后台自动运行

**根因：只实时 10 秒后就要手动刷新**
vivo / OriginOS 冻结前台服务后，守护广播的 `goAsync()` 协程只有系统给的约 10 秒窗口，
里面跑完整 `sampleOnce()` 会触发慢 shell（无 root 设备 su 尝试），广播被杀且**没有下一次唤醒**。

**① 死人开关（dead-man switch）**
- 新增 `AuroraKeepAlive`：每次成功渲染 `markRendered()` 并把 10s 精确闹钟续期；
  只要还在 1s 实时渲染，看门狗永不触发，不产生额外耗电唤醒。
- 渲染一中断（服务被冻结 / 划卡 / 进程回收），10s 后 `ACTION_WATCHDOG` 必触发：
  轻量采样补一帧（数值真的变化，不只是重画旧帧）+ 排 `setAlarmClock` 豁免窗口把
  前台服务拉回 + 自排下一次，**链不会断**，无需手动点刷新。
- 看门狗用 `setExactAndAllowWhileIdle`，不产生状态栏闹钟图标；
  `setAlarmClock` 只用于 FGS 启动豁免窗口；60s inexact 闹钟保留作双保险。

**② 轻量采样 `sampleLite()`**
只读 BatteryAPI / 直读 / 已有 shellCache，**明确跳过 shellBatch**，毫秒级完成，
杜绝广播协程在 10 秒窗口内被慢 su 拖死；root 探测的 30s 失败门控继续生效。

**③ 后台自动运行引导**
首页「后台隐藏与保活」新增「后台自动运行」分区：保活状态实时文案、
精确闹钟权限页（Android 12+，`canScheduleExactAlarms` 状态显示）、
自启动/关联启动/后台高耗电（vivo/iQOO/小米/OPPO/华为组件逐个尝试并回退应用详情）、
电池优化白名单、以及「立即重启实时服务与看门狗」。
状态区现在直接显示「自动运行中 · 1s 实时 · 看门狗 10s 守护」或停滞/守护中原因。

**④ 链路完整性**
`MainActivity` / 首页可见 / `onEnabled` / `onUpdate` / 开机 / 应用替换 /
APPWIDGET 更新 / 划卡 / 服务 onCreate / 服务每帧 / 挂件刷新按钮 全部续上看门狗；
用户主动关闭实时或删除最后一个挂件时取消看门狗，不留后台唤醒。

## v3.3.2-aurora.44 — Rust 引擎与新架构（性能专项）

完整分层、动机与边界见 `ARCHITECTURE.md`。本轮修改清单：

### 新增

- `userspace/aurora-core/`（独立 Rust workspace，`staticlib`，零 crates.io 依赖，
  `panic = "abort"`）：`aurora_snapshot` 单次 sysfs 批量采样、`aurora_clock_nanos`
  单调时钟、`aurora_startup_mark/read` 启动打点、`aurora_core_version`；含 4 个
  纯逻辑单元测试（温度/频率量级归一、快照字段、时钟单调性）。
- `manager/app/src/main/java/me/weishu/kernelsu/ui/core/AuroraCore.kt`：JNI 门面 +
  不可变 `AuroraSnapshot`，`snapshot()` 在 `Dispatchers.IO` 一次完成。
- `.../ui/core/AuroraStartup.kt`：分级启动、首帧后延迟队列、启动诊断报告。
- `.../ui/core/AuroraFrameClock.kt`：Rust 单调时钟驱动的 draw 阶段相位、
  濒死心跳包络、硬件层 Modifier。
- `.github/workflows/aurora-rustcore.yml`：主机单测 + 三 ABI 交叉编译 + 产物上传。
- `ARCHITECTURE.md`：新架构说明。

### 修改

- `manager/app/src/main/cpp/CMakeLists.txt`：按 ABI 查找
  `rust-prebuilt/<abi>/libaurora_core.a`，存在则链进 `libkernelsu.so` 并定义
  `AURORA_CORE=1`；不存在自动降级，普通 CI / 本地源码构建不受影响。
- `manager/app/src/main/cpp/jni.cc`：新增 5 个 JNI 桥（快照/时钟/打点/读取/版本），
  降级路径返回空串或 CLOCK_MONOTONIC，绝不崩。
- `KernelSUApplication.kt`：`okhttpClient` 改 `by lazy`；HiddenApiBypass、
  超级用户列表扫描、webroot 全部移到首帧后；onCreate 只做 TMPDIR + Rust 打点。
- `ui/MainActivity.kt`：`installSplashScreen()` 后记录 Activity 启动打点。
- `ui/component/aurora/AuroraSplash.kt`：逐字/副标题/`shimmer` 由组合阶段
  `by` 解包改为 `State<Float>` 传进 `graphicsLayer { .value }`（draw 阶段读取，
  零重组）；逐字延迟 42→38ms。
- `.github/workflows/aurora-build.yml`：新增 `build-rustcore` job；
  `build-manager` 下载三份 staticlib 到 `manager/app/rust-prebuilt/` 后编译。

### 未改动 / 边界

- UI 框架仍是 Kotlin + Compose + Miuix；Rust 重写的是核心引擎与热路径。
- 既有 12 套启动动画、桌面挂件、Shizuku / 无线调试、隐藏环境、18 份 LKM、
  固定证书发布链全部保留。
- 真机帧率与冷/热启动计时未做对比验证；诊断入口 `AuroraStartup.report()`。

### 构建链附带修复

- `userspace/ksud/src/sepolicy.rs`：Rust 1.101 新增 `clippy::try_from_instead_of_from_str`
  在 `#![deny(clippy::all, clippy::pedantic)]` 下让 Clippy 工作流失败；保留上游
  `TryFrom<&str>` 调用契约，仅对该 impl 加 `#[allow(...)]`，不改变任何行为。
- Rust core 单测主机跑通用 `std::fmt::Write`（写 String），与交叉编译口径一致。


## v3.3.2-aurora.45 — 引擎接管主通道 / 分帧启动 / 可观测化

### 新增

- Rust core `aurora_snapshot_cached(buf, cap, min_interval_ms)`：引擎侧最小间隔缓存，
  同一秒多渠道复用一帧；`min_interval_ms=0` 强制重算。新增单测
  `cached_snapshot_reuses_frame`（验证复用一致性、cores/gpu_node 字段、强制重算）。
- Rust 帧新增 `skin_temp`（skin/shell/board/case 类 zone）、`cores`（CPU 各核 MHz）、
  `gpu_node`（GPU 频率命中节点）；`max_with_hits()` 收集命中值与节点名。
- `ui/core/AuroraCore.kt`：`snapshotCached()` 门面；`AuroraSnapshot` 增
  `skinTempC` / `coreFreqsMhz` / `gpuNode`。
- `ui/core/AuroraStartup.kt`：`runNextDeferred()` 逐帧执行延迟队列；`report()` 附
  引擎版本、onCreate→首帧→重型就绪耗时与采样通道说明。

### 修改

- `manager/app/src/main/cpp/jni.cc`：新增 `nativeSnapshotCached` 桥；`aurora_snapshot`
  复用同一 `write_cstr` 写缓冲逻辑。
- `ui/component/aurora/AuroraDeviceMonitor.kt`：新增 `readSnapshot()` 分发 +
  `readSnapshotRust()` 轻路径；原实现保留为 `readSnapshotLegacy()` 作兼容回退。
  Rust 主通道跳过 shellBatch/thermalZones 重扫；新增 `engineSampleNanos` StateFlow
  （IO 线程写入、UI 只读，绝不触发主线程采样）；`refreshNow()` 强制刷新引擎缓存。
- `ui/screen/home/AuroraHomeSections.kt`：硬件卡显示引擎版本与单帧采样耗时；
  「复制诊断报告」附 `AuroraStartup.report()`。
- `ARCHITECTURE.md`：补 v45 增量章节。

### 边界

- 引擎未链入或帧无效时自动回落 Kotlin 全量路径，任何设备行为不退化。
- 诊断报告不触发同步采样，避免主线程 I/O；采样耗时由 IO 线程写入 StateFlow。
- 帧率与冷/热启动收益仍是构建期与代码路径验证，真机逐帧对比未做。


## v3.3.2-aurora.46 — 按春秋检测项文档重做「一键隐藏环境」

依据公开文档《春秋检测项解决方案（跟进最新版本）中文版》
`https://mingzun09.github.io/Chunqiu-Detector-Problem-solution/#/language/answer_zh`
（核对版本 4.6.6 / 79，更新 2026-12-12）重新制作内置环境隐藏功能。
文档声明：仅面向 Android 技术爱好者用于技术学习、环境研究与探讨；
严禁用于绕过应用反作弊、规避风控机制、游戏作弊等违法违规场景。

### 新增

- `ui/component/aurora/AuroraChunqiuCatalog.kt`：离线词条库
  - `ChunqiuCategory` 十类 + 附类，`ChunqiuEntry`（标题 / 检测方式 / 文档办法 / 关联 / 本地信号 / 设备适用）
  - 57 条词条，覆盖属性、挂载、进程、内核接口、内存映射、SELinux/AVC、Keystore/KeyMint/TEE、
    包管理、时序侧信道、本地服务与附录未归类词条
  - `ChunqiuDevice` 四型术语（真解锁 / 假回锁 / 免解 / 自签）与「最小完美隐藏环境」组合
  - `ChunqiuGuide`：模块推荐、模块正确配置、通用排查七步、安全提示与合规声明
- `ui/component/aurora/AuroraChunqiuEngine.kt`：词条驱动的只读自查引擎
  - 28 组本地只读信号（属性 / uname 三路一致性 / mountinfo peer-group 连续性 / tmp 元数据 /
    高危路径 / fdinfo / maps / SELinux / TEE 目录 / 包可见性 / service.d）
  - 词条 → 信号映射产出 命中 / 疑似 / 本地未见 / 需检测器复验 四态；低置信度只算疑似
  - `buildReport()` / `buildFixPlan(device)` / `buildModuleCatalog()` 只生成可复制文本，不执行
  - `recommendedKeys(device)` 把文档最小栈映射到已核对 GitHub 官方 Release 的可直刷模块
- `ui/component/aurora/AuroraChunqiuHideCard.kt`：新的「一键隐藏环境」主卡
  - 设备类型选择、环境体检、词条库（搜索 + 按类分页一次一类）、一键隐藏、配置清单五面板收起式
  - 一键隐藏复用上游 `flashModule()` 从 GitHub 官方 Release 顺序刷入，含失败项重试 / 完整重启 /
    教程直达 / 清除结果；无 root 时不渲染隐藏、刷入、重启
  - 全部面板横滑 chip + 可读玻璃底板，延续文字颜色 / 字号 / 强度自定义

### 修改

- `ui/component/aurora/AuroraHubCard.kt`：root 分支与「检查」分页改用 `AuroraChunqiuHideCard()`；
  旧的 `AuroraHideEnvCard` 保留在仓库作兼容实现但不再挂载
- `ui/screen/home/HomeMiuix.kt`：移除未使用的旧卡 import

### 边界

- 本地只读自查 ≠ 检测器实际结果，仅供定位参考；文档标注「待补充 / 未知 / 侧信道」的项
  一律归为需复验，不伪造命中
- 不内置 keybox / 闭源模块 / 指纹，不 resetprop、不删目录、不改权限、不刷 boot、不做反作弊绕过
- 文档推荐但未核对到公开 Release 资产的模块（TEESimulator-RS、OhMyKeymint、
  Hybrid-Mount、NoMount、NoHello.kpm、SELinux_Hook.kpm 等）只作词条与清单索引，不提供一键刷入
- 刷完模块仍需完整重启；keybox / target.txt / HMA 模板仍由用户手动配置

## v3.3.2-aurora.47 — 词条库按 4.7.1 实测与文档全文补齐

### 新增词条（80 条，v46 为 57 条）

- 第八类：风险应用 / Risk apps（pm + `/sdcard/Android/data` 双通道、Unicode 零宽字符归一化、
  FuseFixer、限制 zygote 权限除 INET_GID 外全开）、双通道不可单压、隐藏应用列表生效2、
  找到了Fgetpriority、实验性环境一致性判定（输入法预设）、发现 ROOT 管理器、
  HMA或许存在 / 容器多开、SU binary detected
- 第三类：异常进程0000（cgroup 进程组扫描 + PPID 聚类、审计日志泄露、安全补丁 2026/01/01、
  ps -ef 反查、Android 17 才彻底修）、Zygote 存在异常（GID 3009 / INET_GID）、
  zygote test (1)、OBB 目录存在异常、具有ROOT权限的进程 / 环境伪造、
  Current-app-root-domain-trace
- 第七类：TrickyStore Hook/2、Tee伪造3 / Tee伪造(2-c) / TEE 伪造(2)、
  找到了 TEESimulator、Tampered Attestation Key(X)、L1 不符
- 第九类：zygote数值过大（软重启残留，文档无该词条，按侧信道 / 热重启残留归类）、
  发现APatch 的鉴权密钥
- 第六类：ROOT进程 / 伪装成特权应用的root进程；第十类：检测到Scene端口占用

### 数据补齐

- `ChunqiuGuide.RISK_PACKAGES`：附录 A 85 个风险包名全量内置
- `RISK_PACKAGES_EXTRA`：4.7.1 实测新增的 3 个包名（KSU / Shizuku / HMA-OSS）
- `SUSPICIOUS_PATHS`：附录 B 可疑路径高频 25 条（只读比对）
- `NO_AUTO_FIX`：文档明确「待补充 / 无解决方案 / 误报 / 不提供解决方案 / 不稳定」10 类条目
- `CONFLICTS`：7 组配置牵制项（Vold 隔离、限制 zygote 权限、仅还原挂载、
  审计日志补丁、输入法预设、伪装安装来源等互相触发）

### 引擎

- 新增 7 组只读信号：`risk_pm` / `risk_dir`（双通道分别判定、目录名零宽归一化）、
  `hma_state`、`zygote_gid`、`su_binary`、`abnormal_proc`（cgroup 格式）、`sus_paths_b`
- 配置清单增加牵制项、无解条目、附录 A/B 全量输出；体检报告标注词条数与附录规模
- 所有新增信号均标 `reliable=false`，只算「疑似」不伪造成命中

### 边界不变

本地自查 ≠ 检测器结果；不内置 keybox / 闭源模块 / 指纹，不 resetprop、不删目录、
不改权限、不刷 boot、不做反作弊绕过；文档方案的用途约束照旧。

## v3.3.2-aurora.48 — 分支特性对照 / UI 精修 / 词条实测映射

### 与「杂鱼」源码逐条对比（SukiSU-Ultra → SukiSU-Nova/SukiSU-Nova）

官方仓库现重定向为 `SukiSU-Nova/SukiSU-Nova`（GPL-3.0 / kernel GPL-2.0-only，
main 1379 文件，549 个 manager Java/Kotlin 文件，190 个 kernel 文件）。
按官方 README 的 8 条 Features 逐条对照，落地为 `AuroraNovaCard.kt`：

- 状态分三类：`已对齐`（内核 su / App Profile、双 UI Miuix / Material3 + 玻璃主题）、
  `索引`（主题商店、临时 root / 内核无关预览）、`需驱动`（KPM、内置 Zygisk NyaZygisk、
  内核扩展中心、内置 SUSFS 管理）
- 每条附官方核心源码路径（app_profile.c / allowlist.c / supercall.c /
  susfs_extension.c / kpm.c / SuSFSScreen.kt / KpmRepository.kt /
  ThemeStoreRepository.kt / WebUIScreen.kt / InstallScreen.kt 等 14 条）
- 「复制清单」输出完整对照 + 源码索引 + 仓库地址；「源码仓库」直达
- 只读索引：不改内核、不注入 Zygote、不伪造 KPM / SUSFS 能力

### UI 与流畅度

- 新卡默认收起、状态分页一次只渲染一组、横滑 chip、文字跟随 AuroraTextPrefs、
  背景为静态渐变不逐帧重绘，绘制调用恒定
- 工具中心 root 分支改为两张卡间距 9dp 的 Column；非 root 新增「对照」分页
- 面板圆角 16→18dp、chip 圆角 11→13dp 与内边距微增，主色渐变保持双层高光

### 边界

内核侧能力依赖驱动与 CONFIG_KPM / SUSFS 内核补丁，管理器 APK 无法单独提供；
本版只对齐管理器侧可落地部分并给出源码索引，不宣称已合并内核源码。

## v3.3.2-aurora.49 — AppProfile 移植 / KPM 命令面整合 / 分支调研

### AppProfile（SukiSU-Nova 移植）

- 逐字节比对确认 `Capabilities.kt` / `Groups.kt` / `ProfileConfig.kt` 与 Nova
  **仅包名不同**；AppProfileScreen / UiState / TemplateConfig / SuperUserViewModel
  等整棵结构 KSUYU 与 Nova 同源于 KernelSU v3.3.2，主体无需移植
- 新增 `AuroraAppProfileCard.kt`：等价重写 `Natives.isVersionLessThan`（纯 Kotlin）、
  `TemporaryRoot` 授权时长模型（10 秒 / 10 分钟 / 自定义 / 直到重启）与偏好存储、
  内核无关预览的等价只读判定；附 8 条同源文件清单与「复制移植报告」
- 运行时探测 `ksud temporary-root`；本仓库 ksud 无该子命令，不支持时只给只读状态，
  写动作需「选中 → 确认」两步；不新增 JNI、不改 `jni.cc`、不自动授权

### KPM（管理器侧命令面）

- 新增 `AuroraKpmCard.kt`：对齐 Nova `KpmRepository` / `KpmKernelModule` 的
  `ksud kpm` 命令面，含 `version` 探针、7 条只读命令、6 条需二次确认的写动作、
  模块 ID 安全字符校验、shell 单引号转义、复制完整命令面
- 默认判定「不支持：需 CONFIG_KPM=y」；仅探测通过才开放写动作
- 不内置 KPM 载荷、不自动加载、不刷内核、不改 CONFIG_*

### 分支调研与对照卡升级

- 调研 8 组类似分支（KazeSU / BakaSU·ReSukiSU / TsukiSU / FinaSU / YukiSU /
  SakiSU / RKSU·MKSU / KernelSU Next·APatch），写入 `NOVA_PORT_REPORT.md` 与卡内「分支参考」分页
- `AuroraNovaCard` 扩为 10 项，新增「已移植 / 已整合 / 分支参考」状态；复制清单附分支参考
- 工具中心 root 分支加两张卡（间距 9dp），非 root 加「Profile」「KPM」分页

### 许可与边界

SukiSU-Nova 非 kernel 部分 GPL-3.0-or-later，本报告与卡内均署名；含动漫人物的
`ic_launcher*` 有专项许可，**未复制其图标资源**。内核侧能力依赖驱动与 ksud 子命令，
管理器 APK 不单独提供；未做真机 KPM 加载与临时 root 授权验证。

## v3.3.2-aurora.50 — 首页分页重构 / 排查路线卡 / 模块 v1.3.0 对齐

### 首页流畅度与 UI

- `AuroraHubCard` 的 root 分支由「4 张卡竖排」改为「状态行 + 横滑标签 + 一次只渲染一页」，
  标签：隐藏 / 路线 / 对照 / Profile / KPM，默认「隐藏」；非 root 分支新增「路线」分页
- 修正过时的工具中心注释（原文写 root 完全不渲染，与 v49 实际行为不符）
- chip 主色渐变 0.30→0.34 双层高光、未选中底 0.09→0.08，配合 v49 的 18dp / 13dp 圆角
- 隐藏卡文案补「检测器 4.7.1 实测 6 项」，把文档 4.6.6(79) 与检测器版本口径分开

### 新增「环境排查路线 · 4.7.1」卡

与春秋词条模块 v1.3.0 数据同源，管理器内随手可查、不依赖刷模块：

- 6 项实测异常（P0 异常进程 / 风险应用，P1 Misc(a) / zygote数值过大 / TEE 环境不可信 / Tricky Store Hook）
- 7 步排查路线：记录现状 → 完整重启 → 最小集复测 → P0 风险应用 → P0 异常进程 → P1 三项 → 二分定位，
  每步含复测要求与关联配方
- 9 组互相牵制：Vold隔离↔Misc(3)、INET_GID↔Zygote 存在异常、仅还原挂载↔内核卸载模块、
  伪装安装来源↔隐藏应用列表生效2、PIF 全量覆盖↔Environment spoofing(148) 等
- 复测节奏与误报边界；「复制索引」一次输出全文
- 默认收起、4 个状态分页一次只渲染一组、横滑 chip、静态渐变不逐帧重绘

### 边界

纯只读引导：不写属性、不删目录、不改权限、不刷模块、不重启、不注入；
本地自查 ≠ 检测器结果，文档方案不保证完全生效。

## v3.3.2-aurora.51 — bug 修复与文档一致性

- 修 `AuroraNovaCard`「分支参考」页的多余空 Column 与重复页脚
- 修 `AuroraAppProfileCard` 探测 `ksud temporary-root` 却执行 `setAppProfile` 的语义误导，
  明确时长模型仅为本地偏好、不产生内核租约
- 修 6 份仓库文档版本过期（停在 aurora.43）与 README 下载直链失效：
  统一改用 `releases/latest` 稳定入口，更新「当前正式版」功能清单，
  纠正顶部「先卸载同包名管理器」的过时要求
- 新增 `BUGFIX_v51.md` 记录本轮检查与修复清单
- 配套模块同步升级 v1.4.0（字面搜索、WebUI 引号转义、独立计数、动态版本）

## v3.3.2-aurora.52 — apply 通道打通与统计定序

- 修 `AuroraAppProfileCard`：v51 把探测 `ksud temporary-root` 与提交
  `Natives.setAppProfile` 判为不等价并把时长降级为"仅本地偏好"；本版改为等价重写 Nova
  `TemporaryRoot.saveProfile` 的 apply 命令面（`mode=seconds/permanent`、JSON 序列化
  `Natives.Profile`），探测与提交同走一条通道，所选时长真正生效；卡内文案、按钮名、
  移植报告与 `NOVA_PORT_REPORT.md` 同步更新
- 修协程内直接读 `options[armed]` 的竞态，改为点击时捕获索引
- 新增 `BUGFIX_v52.md` 记录本轮检查与修复清单
- 配套模块同步升级 v1.5.0（stats 定序、usage 去重、check 拆分、WebUI 参数统一转义）

## v3.3.2-aurora.53 — 标签显式化、版本文案解耦、通道释义同步

- 修 `AuroraHubCard` 两处 `when (current)` 用 `else` 承载真实标签（KPM / Shizuku），
  改为逐标签显式映射 + `else -> Unit` 兜底
- 修 `AuroraRouteCard` 四处写死「v1.3.0 同源」的过期文案，改为不绑定版本号的表述
- 新增 `CHANNELS` 常量与复制索引「四、通道标记」段、「复测」分页展示，与词条模块
  `channels.tsv` 对齐；明确标注文档未给缩写表
- 新增 `BUGFIX_v53.md`；配套模块升级 v1.6.0（通道释义、编号格式、空结果提示、覆盖一致性断言）

## v3.3.2-aurora.54 — 词条库搜索态口径与通道数据单源化

- 修词条库面板：搜索态是全库过滤却显示「【当前分类】共 N 条」、按钮写「复制该类词条」，
  改为「【全库搜索】共 N 条 · 不受分类限制」/「复制搜索结果」
- 抽 `AuroraChunqiuChannels.kt` 作唯一数据源，RouteCard 改为引用；
  词条库加「通道释义」chip，可展开查看 6 组释义并一键复制
- 新增 `BUGFIX_v54.md`；配套模块升级 v1.7.0（安装脚本修复 + zip 内条目门禁）

## v3.3.2-aurora.55 — 报告自包含与配置清单编号整理

- 修 `buildReport()` 写死的「v47 词条」版本标记，改不带版本号口径；报告追加
  `ChunqiuChannels.text()` 与本地信号总数，复制一份即自包含通道释义
- 修 `buildFixPlan()` 三个连续「三·补、」章节，顺序重排为一~八
- 清理探测段版本标记注释；新增 `BUGFIX_v55.md`
- 本轮实测数据一致性：80 词条 / 35 信号 / 34 引用 key，引用但引擎未产出 = 0
- 配套模块升级 v1.8.0（usage 补 safety 声明 + 子命令登记一致性门禁）

## v3.3.2-aurora.56 — 新架构 UI（设计系统 / 统一壳 / 声明式注册表）

- 新增 `AuroraDesign.kt`：`AuroraTokens` 统一圆角 / 间距 / 字号 / 色板，
  `AuroraSection` 统一分段壳（状态行 + 横滑标签 + 单页挂载），
  `AuroraHubSpec` 声明式注册表（10 页，按能力过滤），
  `AuroraArchitectureCard`「设计」页可查看并复制架构摘要
- 重写 `AuroraHubCard`：单一状态源 + 按标签名持有（原先两套重复实现约 90 行删除）
- 修 3 处真 bug：选择态写在分支内被销毁、下标跨两套列表串页、
  `secureSettingsGranted` 每次重组重复跨进程查询（改 remember 缓存）
- 既有功能全保留，未引入新依赖、未改导航 / ViewModel / Natives / jni.cc / cli.rs
- 新增 `BUGFIX_v56.md`；配套模块升级 v1.9.0（脚本结构修复 + 嵌套定义门禁）

## v3.3.2-aurora.57 — 新的底层系统架构

- 新增 `AuroraSystem.kt`：能力快照（L0~L3）/ 能力门控 / 单次启动引导 /
  采样重算判定 / 诊断聚合 五层单一入口 + 分层清单数据
- `AuroraHubCard` 状态文案、门控、启动 bootstrap 全部下沉到底层；
  「设计」页升级为「系统架构」页，新增能力等级 / 门控结论 / 启动状态 / 六层清单
  与「复制完整系统诊断」（IO 线程一次只读词条评估 + 系统报告合并）
- 修 `AuroraChunqiuHideCard` 首次组合双 LaunchedEffect 重复完整采样；
  `AuroraRootState.refresh()` / `watchAuthorization()` 收敛为全进程单次
- 修 `AuroraHubSpec.summary()` 的 v56 版本硬编码；未引入新依赖、未改底层 native
- 新增 `BUGFIX_v57.md`；配套模块升级 v1.10.0（system 结构自检 + MODPROP 修复）
- 发布链编译修复：补齐 `AuroraDesign.kt` 缺失的 `remember` import，并做全包 Compose import 扫描

## v3.3.2-aurora.58 — 内核架构层 + 底层系统架构重制

- 新增 `AuroraKernelArch.kt`：GKI / LKM 双路径、9 KMI × 2 架构 = 18 份内置资产矩阵、
  授信链、加载命令面、同步/完整内核诊断报告
- 新增「内核」页 `AuroraKernelCard`（模式 / 矩阵 / 授信 / 本机四个分页 + 4 个复制入口），
  注册进声明式注册表，root 与非 root 均可见
- `AuroraSystem` 接入内核层：`Sampling` 内核指纹缓存真正生效、系统报告内联内核矩阵、
  `fullReport` 追加本机探测段、`LAYERS` 与架构摘要同步
- 修 3 处真 bug：`exportPublic` 失败残留 IS_PENDING 占位、本机探测按钮跑两遍 IO、
  两个重复 Composable 合并
- 全包 Compose 符号 ↔ import 一致性扫描；新增 `BUGFIX_v58.md`
- 配套模块升级 v1.11.0（getprop 空值兜底 + system 结构标注）
- 发布链编译修复：`AuroraKernelCard` 的 `ifEmpty` 类型推断改为显式字符串拼接

## v3.3.2-aurora.59 — 全部架构重设计

- 新增 `AuroraRuntime.kt`：七层单一运行时容器（能力/门控/生命周期/帧调度/缓存/内核/诊断）；
  `AuroraSystem` 退化为纯委托兼容门面
- 新增 `AuroraRenderPolicy.kt`：系统 UI 架构纯策略层（七层清单 / 选择态解析 / 单页挂载判定 / 报告）
- 新增 `AuroraFrameArch.kt`：App 流畅度架构（帧预算 / 5 条重组抑制 / 5 条 IO 合并 /
  5 条渲染策略 / 4 段启动路径 / 帧观测值对象）
- 设计页升级「系统架构 · v59」四分页（运行时 / UI 架构 / 流畅度 / 观测），
  4 个复制入口；Frames.record 接入「架构摘要」「完整诊断」两条真实路径
- 修 5 处真 bug：bootstrap 异常后永不重试、v58 缓存只展示不短路、
  fullReport 重复拼接矩阵与重复 detect、选择态不回写调用方、重复 Composable
- 新增 `BUGFIX_v59.md`；配套模块升级 v1.12.0（plan 数据单源化 + arch 架构自检）
- 发布链编译修复：补 `setValue` import、修 `resolveLabel` 缺 return，并做全包委托/末行扫描

## v3.3.2-aurora.60 — 新底层调度与双 UI 架构

- `AuroraRuntime` 扩到十层：新增调度层 / UI 风格层 / UI 架构层；缓存命中计数改原子累加
- 新增 `AuroraPerfScheduler.kt`：root / 无 root 双轨（通道/可写/并发/IO 预算/基准间隔）
  × 四档（流畅 / 均衡 / 省电 / 只读），轨道由能力硬门控、`Plan` 不可变、采样节流纯函数
- 新增 `AuroraUiScheme.kt`：深空极光 / 晨雾纸感 双视觉风格 + 内核态 / 只读态 双 UI 架构
  （各自默认页 / 标题 / 分层 / 交互 / 调度口径）
- `AuroraSection` 接收 `Style`，圆角 / 间距 / 色板 / 标签渐变按风格取值；
  HubCard 状态行显示调度档位，默认页由架构决定
- 设计页升级「系统架构 · v60」六分页，新增复制调度报告 / UI 风格等入口
- 修 5 处真 bug：无 root 默认页写死、缓存计数非原子、模块 plan 硬编码、
  模块 check 两处空值、架构层数文案不一致
- 新增 `BUGFIX_v60.md`；配套模块升级 v1.13.0

## v3.3.2-aurora.61 — 首页 UI 真正重制

- 新增 `AuroraUiV2.kt`：不透明整页底 + 实色新卡片壳，直接接管
  `AuroraBackdrop` / `AuroraGlassCard`，壁纸不再透出，首页 60+ 处卡片一次换干净
- root 后「深空控制台」（霓虹网格 / 冷光描边）与无 root「晨雾纸面」（同心弧 / 细线卡）
  两套可辨结构；明度跟随系统主题，四套配色保证文字可读
- `AuroraRuntime` 扩到十一层，新增 `Visual` 层；系统诊断内联视觉层报告
- 修 4 处真 bug：薄雾 veil 透壁纸、玻璃壳未换、默认页 remember 无 key、深色底文字不可读
- 新增 `BUGFIX_v61.md`；发布链先做源码编译预检再打标签

## v3.3.2-aurora.62 — 顶栏玻璃罩修复 + 整套 UI 框架重制

- 修截图圈出的白色弧罩：`GlassTopAppBar progressiveBlur` / `layerBackdrop` 生成，
  盖住标题与监控数值；顶栏关 blur / backdrop、Box 去掉 layerBackdrop
- 新增 `AuroraShellV2.kt`：页头 + 5 个编号 Deck 的分区式控制台骨架，
  取代「KSUYU 大字 + 一串玻璃卡平铺」；root / 无 root 两套分区与专属授权块
- `HomeMiuix.kt` 主渲染链重排：新 chrome 标题、AuroraV2Header、全部功能卡装入 Deck
- 新增 `AuroraCoreV2.kt`：Sense → Gate → Schedule → Render → Act 五阶段管线，
  Blueprint 真实驱动首页分区骨架
- 新增 `AuroraSchedulerV2.kt`：双轨执行契约，真实驱动监控采样 delay、
  页头档位与完整诊断；修掉重复下限压回流畅档的问题
- `AuroraRuntime` 扩到十二层，新增 Pipeline 层；设计页升级「系统架构 · v62」
- 新增 `BUGFIX_v62.md`
- 编译修复：AuroraShellV2 的 Dp 常量改普通 val（const val 不支持内联值类）

## v3.3.2-aurora.63 — 分区装配错位修复与口径统一

- `AuroraCoreV2.Section` 新增 slot 装配键；`HomeMiuix` 改按 slot 装卡片，
  修掉无 root 下「标题与内容错位一位」与「授权路径重复两次」
- 00 授权路径正式纳入蓝图、删除游离 Deck；compact 由 assemble 处理，
  页头分区数与实际渲染数一致
- 顶栏改短标题 AURORA、页头用 headline；Blueprint.statusLine 去重，
  消除「只读」重复三次
- `AuroraSchedulerV2.intervalLabel()` 与 delay 同源，修「页头 9000ms / 卡上 1s 采样」矛盾
- 根底柔光改按尺寸比例；监控组件 3 处过时注释同步更新
- 新增 `BUGFIX_v63.md`

## v3.3.2-aurora.64 — 双轨导航栏 + 性能与功能完善

- 新增 `AuroraNavArch.kt`：root / 无 root 两轨都保证 4 项导航栏与手势切页；
  角标与昂贵页面加载按轨道收敛
- 修真 bug：`BottomBarMiuix` / `BottomBarMaterial` 在无 root 时 `return`、
  railState 绑死 `isFullFeatured`、`userScrollEnabled` 绑死 `isFullFeatured`
  —— 旧版无 root 完全没有导航栏且无法切页
- 性能：只读态跳过应用列表 / 模块列表加载；角标计数 derivedStateOf 缓存；
  navPolicy remember 缓存
- 四个导航栏组件统一收敛 badgeState；`AuroraCoreV2.Blueprint` 带 nav 策略，
  首页页头、完整诊断、设计页、Runtime 十三层报告全部接入
- 新增 `BUGFIX_v64.md`

## v3.3.2-aurora.65 — 首屏密度 / 懒装配 / 底层耗电架构

- 新增 `AuroraPowerArch.kt`：四态电源契约，真实接入采样 delay、挂件推送、
  重探测、pager 预组合与页头/诊断报告
- `HomeMiuix` 改每分区独立 `items(key=slot)`，修「单 item 全量组合导致 LazyColumn 失效」
- 页头默认两行可展开；Deck 头部 hint 并入单行；间距 16→12 / 10→8 / 8→6dp
- 修 `statusLine` 整串去重无效导致 root 态「内核态」重复，改按语义段 distinct
- `AuroraSchedulerV2.intervalFor()` 叠加电源倍率、能力源统一 Natives；
  `MainActivity` 预组合页数改电源态门控
- `AuroraRuntime` 扩到十四层；设计页升级「系统架构 · v65」
- 新增 `BUGFIX_v65.md`

## v3.3.2-aurora.66 — 壁纸恢复 / 分区折叠 / 启动动画架构

- 新增 `AuroraWallpaperArch.kt`：根层唯一壁纸源 + 半透明 scrim / 卡片壳，
  修「首页自定义背景被不透明实底覆盖、App Profile 却有图」
- 新增 `AuroraDeckArch.kt`：默认展开前 2 个分区，收起时不组合卡片，
  状态持久化；修「首页要滑很久才看到后面功能」
- 新增 `AuroraBootArch.kt`：启动阶段由 contentReady 驱动、样式目标时长 + 兜底；
  `AuroraSplashOverlay(ready)` 改造，12 套动画绘制链完整保留
- `AuroraFrostVeil` 加 `wallpaperLayer` 参数，首页不再叠第二份模糊壁纸
- `AuroraV2Header` 加分区状态与「全部展开/收起」；`AuroraV2Deck` 加折叠
- `AuroraRuntime` 扩到十七层（壁纸 / 分区 / 启动）；设计页升级「系统架构 · v66」
- 新增 `BUGFIX_v66.md`

## v3.3.2-aurora.67 — 撤销 v64/v66 两处越界改动

- 无 root 导航栏从 4 项裁剪为「主页 / 设置」2 项，不再显示超级用户与模块；
  `AuroraNavArch.Policy.pages` 存真实 pageIndex，四个组件统一映射
- 无 root 关横滑、不预组合未展示页；侧栏状态两轨仍可用
- 撤销默认折叠：`AuroraDeckArch.expanded()` 全展开并清理 v66 旧偏好，
  首页不显示 +/- 与「全部展开/收起」，功能可见性回到 v65
- 保留每分区独立懒装配、壁纸层、启动阶段契约、电源态与调度架构
- 新增 `BUGFIX_v67.md`

## v3.3.2-aurora.68 — 无 root 三栏导航 / 目的地自动分配 / MVVM

- `AuroraNavArch` 引入 Destination 唯一事实来源：只读态为
  主页 / 功能 / 设置 3 项，内核态保持 4 项；四个导航栏组件统一按表取标签、图标、角标与 pageIndex
- `Policy.homeSlots` / `featureSlots` 自动分配首页分区；
  `MainActivity` 按 `destinationForPage()` 分派 FeaturePager / SuperUserPager
- 新增 `AuroraMainViewModel`（StateFlow + IO 装配/诊断）与 `FeaturePager`，
  `AuroraSectionBody` 共享装配；首页与功能页改为纯 View
- 新增 `strings_aurora_nav.xml`、架构报告链对齐 v68
- 新增 `BUGFIX_v68.md`

## v3.3.2-aurora.69 — 更新双通道 / 背景自适应 / 主页固定卡 / 密度

- 新增 `AuroraUpdateViewModel`：内置下载（进度 / 失败 / 重试）+ FileProvider 系统安装器，
  保留浏览器跳转安装；修覆盖安装后的更新误报
- 新增 `AuroraWallpaperAdapt`：壁纸亮度/主色采样，全 App 卡片、根底、玻璃 tint、
  文字色与二级页背板自动贴合自定义背景
- 新增 `AuroraDensity` / `AuroraNoteText`：只收长说明文字，不收功能入口
- `AuroraNavArch.PINNED_HOME_CARDS` 把「快捷功能」「设备与安全信息」自动放主页
- `AuroraMainViewModel` 跟随能力变化自动重算；Manifest 加 REQUEST_INSTALL_PACKAGES
- 新增 `BUGFIX_v69.md`

## v3.3.2-aurora.70 — 全部功能回主页 / 白边清除 / 背景真适配

- 分配规则改：homeSlots 拿全部功能分区；FeaturePager 重做为自动生成的分区索引，
  点击经 `AuroraMainViewModel.requestSlot` 回主页并滚到对应分区
- 三栏导航保留，功能页不再重复渲染任何功能卡；pinnedCards 搬运逻辑退役
- `AuroraWallpaperAdapt` 新增 `surfaceColors` / `rimColor`；所有卡片壳、页头、
  Deck、徽章、图标块、二级页背板统一去白边、融背景主色
- 根底 scrim 用背景主色本身；采样结果去重避免无谓重组
- `AuroraMainViewModel` 加索引跳转状态并在重算时保留
- 新增 `BUGFIX_v70.md`

## v3.3.2-aurora.71 — 更新不跳 GitHub / 删外观设置 / 去白框 / 精简文字 / 性能

- 更新卡删「浏览器跳转安装」，改复制下载链接；内置下载安装为唯一安装路径
- SettingsMiuix / SettingsMaterial 删除全部画圈外观与更新设置组，功能设置保留
- 玻璃白描边/高光线全删，卡面与描边同系融背景；页头/Deck/功能页文字精简
- 主页 7 处说明文字、设计页 35 行架构文字删除，间距与 contentPadding 收紧
- `AuroraWallpaperAdapt.snapshot` 统一状态订阅，网格步长加大，减少重组与绘制
- 新增 `BUGFIX_v71.md`

## v3.3.2-aurora.72 — 设置恢复 / 去装饰 / 融背景 / 浏览器通道

- 浏览器下载限定 CATEGORY_APP_BROWSER，不再唤起 GitHub App
- 设置页恢复上游标准项，不恢复自定义背景/外观配置组
- 全 UI 去描边、竖条、编号、细线、色带、几何层；页头/Deck 各减一行
- 卡片融背景主色权重 88%，删 12 处说明副标题，收紧间距
- 新增 `BUGFIX_v72.md`

## v3.3.2-aurora.73 — 设置页完整回退 v68

- `SettingsMiuix.kt` / `SettingsMaterial.kt` 按 aurora.68 原样恢复，全部设置项回归
- 首页/功能页/导航/视觉/更新通道/性能架构均保持 v72 状态
- 新增 `BUGFIX_v73.md`
