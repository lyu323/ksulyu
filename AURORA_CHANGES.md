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
