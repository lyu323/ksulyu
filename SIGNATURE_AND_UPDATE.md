# 签名冲突、同版本覆盖更新与固定证书链

对应真机报错：「应用未安装：软件包与现有软件包存在冲突」「安装包的开发者签名有异常，
建议清除同包名的数据或联系开发者」（vivo / OriginOS 安装器）。

## 1. 为什么会报这个错

Android 要求**同包名的应用必须使用同一签名证书**才能覆盖安装。本仓库包名是
`me.weishu.kernelsu`，与官方 KernelSU 管理器相同。设备上如果还留着官方管理器
（官方证书）或早期 Aurora 预览包（另一张调试证书），再安装固定证书版
`KernelSU_Aurora_*.apk` 时，PackageManager 会判定签名不一致并拒绝安装。
这不是 APK 损坏，也不是版本号问题，改 versionCode、重新打包都解决不了。

Aurora 固定发布证书（v2 签名证书 DER 的 SHA-256）：

```
6b5e159bec47c3b9981fa920188f19f9002f7761ff3e0688e889b84d16f861d2
```

`v3.3.2-aurora.18` 起所有正式版都由仓库 Actions Secrets 里的同一 keystore 签名，
`aurora-build.yml` 的 `prepare-signing` 把该证书哈希同时写入 LKM，
`repack-and-release` 又会校验 APK 证书与 LKM 证书一致——因此**正式版之间是同一证书链**。

## 2. 一次性解决（只需做一次）

1. 备份需要保留的数据（App Profile、模块等）。
2. 卸载设备上当前 `me.weishu.kernelsu` 的应用（vivo 提示的「清除同包名的数据」
   就是这个意思；或用 `adb uninstall me.weishu.kernelsu`）。
3. 安装本仓库最新正式版 APK（例如 `KernelSU_Aurora_v3.3.2-aurora.18_*_release.apk`）。
4. 之后任何 Aurora 新版本都可以**直接覆盖安装**：不卸载、不丢数据、不会再出现
   「开发者签名有异常」。

注意：如果要让内核继续授信（首页显示「工作中」、超级用户/模块有数据），
越狱模式加载的 LKM 必须是同一证书哈希的版本，见 [AURORA_CERT.md](AURORA_CERT.md)。

## 3. 同版本覆盖更新 / 重装

同证书 + versionCode 不低于已装版本时，系统允许覆盖：

- 系统安装器出现「已安装相同版本」弹窗时，选**重新安装当前版本**即可（等价于覆盖重装）。
- 或直接用 adb（**不需要卸载、不丢数据**）：

```bash
adb install -r KernelSU_Aurora_v3.3.2-aurora.18_<code>-release.apk
```

- App 内「仓库与更新 → 检查仓库更新」会查询本仓库最新 Release；
  「签名与覆盖更新」卡片会显示当前已安装包的证书指纹、是否与 Aurora 固定证书匹配，
  并展开上述步骤。诊断报告里也带 `Signing certificate SHA-256` 与
  `Certificate match` 两行，便于排查。

## 4. 本地提前判断能不能直接覆盖

```bash
python3 scripts/check_signing_compat.py 已安装.apk 待安装.apk
```

脚本用 Android build-tools 的 `apksigner` / `aapt2` 比较包名、签名证书 SHA-256
与 versionCode，输出结论。证书不同会明确提示「先卸载一次」，避免反复试装。

## 5. 内核侧同样认这张证书

内核 `check_v2_signature(path, EXPECTED_SIZE, EXPECTED_HASH)` 校验管理器 v2 签名证书；
官方内核/LKM 内置官方证书哈希，所以官方管理器能显示超级用户/模块。
Aurora 要被 `crown_manager()` 授信，必须使用内置 Aurora 证书哈希的 LKM
（Release 里的 `lkm-aarch64-android12-5.10_kernelsu.ko` 等）。
