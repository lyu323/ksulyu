# KernelSU Aurora（极光玻璃改版）

基于官方 **KernelSU v3.3.2** 的非官方修改版，保留上游管理器的 root、模块、应用授权、App Profile 等功能与包名。首版重点重做首页视觉、启动图标和诊断工具，不宣称所有页面均已完成同款玻璃化。

> 本项目不是 KernelSU 官方版本。KernelSU 是内核级 root 方案；管理器 APK 本身不能替代设备所需的内核支持，也不能保证解锁或 root 任意机型。

## 本次修改

- **Aurora 极光玻璃首页（默认 Miuix 模式）**
  - 静态极光渐变背景，减少持续动画带来的电量消耗；Material 模式仍保留上游首页。
  - 半透明渐变卡片、描边和顶部高光。
  - 重新设计工作状态卡、LKM/GKI 徽标、更新提示与设备信息分组。
  - 长状态文本允许撑高卡片，避免固定高度裁切。
- **极光工具箱**
  - 复制诊断报告到剪贴板。
  - 通过系统分享面板发送纯文本诊断报告。
  - 打开上游官方 Releases，用于核对 KernelSU 动态。
  - 不新增 Android 权限；只有主动复制或分享时才导出报告。
- **视觉与品牌**
  - 新的极光渐变启动背景和 KSU 前景标记。
  - 应用显示名改为 `KernelSU Aurora`，应用 ID 保持 `me.weishu.kernelsu`。
  - 新安装默认使用极光青；已保存的颜色和动态颜色选项继续有效。
- **完整发行构建链**
  - `.github/workflows/aurora-build.yml` 固定管理器证书，并把证书尺寸与 SHA-256 传给 GKI LKM 构建。
  - 构建各 KMI 的 arm64/x86_64 LKM、三种 ABI 的 `ksuinit` 和嵌入这些资产的完整 `ksud`。
  - 构建管理器后，通过上游 `repack_apk.py` 替换三种 ABI 的 `libksud.so`、strip、zipalign 并重新签名。
  - 最终校验 APK 签名证书与 LKM 使用的证书一致，并检查关键 ABI 载荷。
  - 标签发布同时提供 APK、SHA-256 校验值和同标签完整源码 ZIP。

超级用户、模块、设置等页面目前主要沿用上游布局；更早讨论的独立备份恢复等新功能尚未实现。具体代码改动见 `AURORA_CHANGES.md`。

## 下载、安装与签名边界

在 [Releases 页面](https://github.com/lyu323/ksulyu/releases) 下载；当前可用的直链：

- 正式版 APK（三 ABI，versionCode 30730）：
  `https://github.com/lyu323/ksulyu/releases/download/v3.3.2-aurora.36/KernelSU_Aurora_v3.3.2-aurora.36_30044-release.apk`
- 匹配证书 LKM（android12-5.10）：
  `https://github.com/lyu323/ksulyu/releases/download/v3.3.2-aurora.36/lkm-aarch64-android12-5.10_kernelsu.ko`
- 校验值：`https://github.com/lyu323/ksulyu/releases/download/v3.3.2-aurora.36/SHA256SUMS.txt`
- 备用直链（仓库 `apk-assets` 分支 `production/`，内容与 Release 资产逐字节一致）：
  `https://raw.githubusercontent.com/lyu323/ksulyu/apk-assets/production/KernelSU_Aurora_v3.3.2-aurora.36_30044-release.apk`、`https://raw.githubusercontent.com/lyu323/ksulyu/apk-assets/production/lkm-aarch64-android12-5.10_kernelsu.ko`

- 原 debug 预览包（归档，勿直接安装）：
  `https://github.com/lyu323/ksulyu/releases/download/debug-preview-20261220/KernelSU_Aurora_arm64-v8a_debug.apk`

只有预发布（Pre-release）时 `/releases/latest` 不会返回 APK，请使用上面的固定直链或
[Releases 页面](https://github.com/lyu323/ksulyu/releases)；可安装版发布为普通 Release 后
`/releases/latest` 才可用。测试构建可在 GitHub Actions Artifacts 下载。

**安装报 `-15` /「软件包似乎无效」怎么办**：Gradle debug 变体会被 AGP 注入
`android:testOnly="true"`，PackageManager 以 `INSTALL_FAILED_TEST_ONLY (-15)` 拒绝。
不要反复点安装，改用上面的**可安装预览 APK**；它由
`scripts/make_installable.py` 把二进制清单中的该布尔值改为 false 后重新对齐、重签，
DEX / 资源 / `libksud.so` 与来源包一致。也可用 `adb install -t <debug.apk>` 强制安装调试包。

不同签名的管理器不能直接覆盖安装：

- 从官方 KernelSU 管理器切换到 Aurora，通常需要先卸载官方管理器，再安装 Aurora；这不会自动卸载模块或修改内核。操作前仍应备份关键数据。
- 正式标签构建使用仓库配置的固定密钥；缺少签名 Secrets 时标签发布会失败。普通手动构建可使用一次性 CI 密钥，但不同次构建通常不能互相覆盖升级。
- 长期维护需配置 `KEYSTORE`、`KEYSTORE_PASSWORD`、`KEY_ALIAS`、`KEY_PASSWORD`，并安全备份 keystore 和密码。

**已有官方内核/LKM 的用户特别注意：** 内核会校验管理器签名，官方预编译内核内置的是上游证书。Aurora 的新证书不会自动被这些内核信任，因此不能承诺“保留官方 root，只覆盖安装 APK 即可继续使用”。需要迁移到与 Aurora 证书匹配的 LKM/内核，或自行编译信任 Aurora 证书的内核。刷机前必须确认机型、KMI、镜像和启动分区，并备份相关数据与分区。

没有匹配的内核支持时，管理器可以安装、打开并显示诊断信息，但不代表设备已经获得 root。


## 本版更新与「没有超级用户」说明

- 换成全新「Aurora Core」自适应图标；修掉「发现新版本：32767」误报（那取自上游
  `KernelSU_v3.3.2_32767-release.apk`，官方证书的 APK 不能作为 Aurora 升级包）。
- 超级用户、模块、App Profile 等页面**都在**，没有删减；但它们的数据来自与管理器
  证书匹配的内核驱动。诊断报告显示 `KernelSU: not installed` 时列表必然为空，
  面具（Magisk）也不会出现授权请求。提权日志末尾 `EXPLOIT FAILED: TIMEOUT`
  说明内核模块 bootstrap 超时，提权并未真正成功 —— 这需要匹配证书的 LKM/内核，
  不是更换图标或补 UI 页面能解决的。完整清单见 [AURORA_GAP.md](AURORA_GAP.md)。

## 从源码构建

完整构建请直接参考 `.github/workflows/aurora-build.yml`。只执行 Gradle 并不等同于生成完整发行 APK：`ksud` 还需要对应 KMI 的 LKM 和 `ksuinit`，最终 APK 也需要重打包与签名。

管理器本身的环境要求：

- JDK 21
- Android SDK Platform `android-37.2`、Build Tools `37.0.0`
- NDK `30.0.16248370`、CMake `3.22.1`
- Rust stable；RISC-V64 使用工作流指定的 nightly 工具链

本地仅做 UI/编译验证时，可在以下位置临时放入与上游版本对应的 `libksud.so`：

```text
manager/app/src/main/jniLibs/arm64-v8a/libksud.so
manager/app/src/main/jniLibs/x86_64/libksud.so
manager/app/src/main/jniLibs/riscv64/libksud.so
```

然后执行：

```bash
cd manager
./gradlew assembleDebug
```

这些本地二进制和 `local.properties` 不应提交。正式发布必须从本仓库源码准备 LKM、`ksuinit`、`ksud`，再执行：

```bash
python3 repack_apk.py repack \
  -b release -t release \
  -a arm64-v8a -a x86_64 -a riscv64 \
  -K /path/to/aurora-release.jks \
  -A your-alias \
  -P "$KEYSTORE_PASSWORD" \
  -S "$KEY_PASSWORD" \
  --strip
```

完整的自动化顺序、产物目录和签名配置以工作流为准。

## 开源许可与对应源码

上游 KernelSU 以 **GNU General Public License v3.0** 发布，完整文本见根目录 `LICENSE`。本修改版继续按 GPL-3.0 分发，并保留上游版权与许可声明。

对外发布 APK 时，必须同时向接收者提供该 APK 对应的完整源代码、构建脚本和许可信息。本项目通过公开仓库和同标签源码 Release 履行该要求。不能仅提供 APK 而拒绝提供对应修改源码，也不能用私有仓库规避对已接收二进制用户的源码义务。

第三方依赖仍遵循其各自许可证；上游各子目录可能有额外许可或说明，发布前应一并保留。

## 完整内核适配（B 部分）

通用管理器 APK 不等于某机型可刷写的完整 KernelSU 内核方案。进行设备适配至少需要：

1. 设备机型与代号（例如 `PDxxxx` / `marble`）。
2. Android 版本、内核版本（`uname -r` 完整输出）。
3. 设备内核源码仓库与分支，或官方内核包/boot 镜像。
4. 当前是否已解锁 Bootloader、是否已有第三方 Recovery、现有 root 方案。
5. 目标：GKI LKM 加载、直接内核集成，还是 boot 镜像 patch。

缺少这些信息时，无法负责任地生成“完整可用”的机型刷机包。
