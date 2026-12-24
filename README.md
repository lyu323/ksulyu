# KernelSU Aurora（lyu323/ksulyu）

基于 [KernelSU v3.3.2](https://github.com/tiann/KernelSU) 的非官方改版：Aurora 极光玻璃首页、
诊断报告复制/分享、独立签名与可复现发布链。包名仍为 `me.weishu.kernelsu`。

> 上游英文文档见 [docs/README.md](docs/README.md)；中文说明见
> [AURORA_README.zh-CN.md](AURORA_README.zh-CN.md)；改动清单见
> [AURORA_CHANGES.md](AURORA_CHANGES.md)；发布与签名规范见 [DISTRIBUTION.md](DISTRIBUTION.md)。

## 下载（Release 直链）

| 包 | 说明 |
| --- | --- |
| [**正式版 APK**](https://github.com/lyu323/ksulyu/releases/download/v3.3.2-aurora.30/KernelSU_Aurora_v3.3.2-aurora.30_30044-release.apk) | **推荐**。三 ABI、versionCode 30593、Aurora 极光玻璃 UI + 全新图标 |
| [**匹配证书 LKM**](https://github.com/lyu323/ksulyu/releases/download/v3.3.2-aurora.30/lkm-aarch64-android12-5.10_kernelsu.ko) | iQOO Neo8 / android12-5.10 用，替换「越狱模式」的自定义 LKM 后 Aurora 才会被内核授信 |
| [SHA256SUMS.txt](https://github.com/lyu323/ksulyu/releases/download/v3.3.2-aurora.30/SHA256SUMS.txt) | 全部资产校验值 |
| [原 debug 预览包](https://github.com/lyu323/ksulyu/releases/download/debug-preview-20261220/KernelSU_Aurora_arm64-v8a_debug.apk) | 仅归档，系统安装器会报 `-15`，勿直接安装 |
| [完整源码 ZIP](https://github.com/lyu323/ksulyu/releases/download/debug-preview-20261220/KernelSU-Aurora-source.zip) | 对应 `456a69b` |

- [Releases 页面](https://github.com/lyu323/ksulyu/releases)（或 [最新 Release](https://github.com/lyu323/ksulyu/releases/latest)）
- 备用下载通道（不经过 release-assets CDN，逐字节同 Release 资产）：
  `https://raw.githubusercontent.com/lyu323/ksulyu/apk-assets/production/KernelSU_Aurora_v3.3.2-aurora.30_30044-release.apk`、`https://raw.githubusercontent.com/lyu323/ksulyu/apk-assets/production/lkm-aarch64-android12-5.10_kernelsu.ko`
  （由 `.github/workflows/sync-production.yml` 同步到 `apk-assets` 分支 `production/`；
   同目录 `SHA256SUMS.txt` 为校验值）

- [正式版说明](https://github.com/lyu323/ksulyu/releases/tag/v3.3.2-aurora.30) ·
  [预发布说明](https://github.com/lyu323/ksulyu/releases/tag/debug-preview-20261220)

**为什么之前装不上**：debug 变体由 AGP 注入 `android:testOnly="true"`，PackageManager 以
`INSTALL_FAILED_TEST_ONLY (-15)` 拒绝，vivo/OriginOS 表现为「应用未安装：软件包似乎无效 /
应用程序安装异常 (-15)」。`scripts/make_installable.py` 把二进制清单里该布尔值改为 false，
再由 `.github/workflows/aurora-installable.yml` 对齐、重签并发布，载荷与来源 APK 完全一致。

> 可安装包使用独立证书，与官方 KernelSU、原 debug 预览包均不同：
> **先卸载同包名的管理器再安装**。安装管理器不等于获得 root；官方内核/LKM 不会自动信任
> Aurora 证书，完整方案需要签名匹配的内核或 LKM。真机 root / 模块 / 授权尚未验证。


## 装不上？先看这里

vivo 报「软件包与现有软件包存在冲突 / 开发者签名有异常」= 设备上还有**不同证书**
的同包名应用。卸载一次后安装本固定证书版，之后所有 Aurora 版本可直接覆盖更新；
同版本重装用 `adb install -r` 即可。详见 [SIGNATURE_AND_UPDATE.md](SIGNATURE_AND_UPDATE.md)
与 `scripts/check_signing_compat.py`。

## 本版更新（正式版 v3.3.2-aurora.30）

- 完整上游 v3.3.2 管理器代码 + 图4 的 Aurora 极光玻璃 UI 与「Aurora Core」图标，三 ABI。
- 修掉「已安装相同版本」：versionCode 由 30000 升到 30044，版本号按提交数生成。
- 修掉「官方管理器显示超级用户、Aurora 不显示」：根因是内核按 `EXPECTED_HASH` 校验证书，
  见 [AURORA_CERT.md](AURORA_CERT.md) · [SIGNATURE_AND_UPDATE.md](SIGNATURE_AND_UPDATE.md)；本版 APK 与 LKM 使用同一固定证书哈希。

### 上一轮（Aurora Core 图标版）

- 全新「Aurora Core」自适应图标（预览见 Release 资产的 `Aurora_Core_Icon_Preview.png`）。
- 修掉「发现新版本：32767，点击升级」误报：那是上游 `KernelSU_v3.3.2_32767-release.apk`
  的官方版本号，不是 Aurora 更新；现在更新检查指向本仓库 Release。
- 与上游的完整差异、已保留功能与尚未纳入项见 [AURORA_GAP.md](AURORA_GAP.md) · [AURORA_CERT.md](AURORA_CERT.md) · [SIGNATURE_AND_UPDATE.md](SIGNATURE_AND_UPDATE.md)。
- 本版证书变更：安装前需先卸载同包名管理器。

## 仓库与发布链

- `.github/workflows/aurora-build.yml`：完整正式发布链（固定证书 + 匹配证书的 LKM + 三 ABI ksud + Release）
- `.github/workflows/sync-production.yml`：正式版 APK/LKM 入库到 `apk-assets` 分支 `production/` 并提供 raw 直链
- `.github/workflows/aurora-installable.yml`：预览包 `-15` 修复与资产发布（可 `workflow_dispatch` 手动重跑）
- `scripts/make_installable.py`：AXML `testOnly` 修补与 ZIP 重打包（纯 Python，无第三方依赖）
- `repack_apk.py`：上游重打包工具，替换 `libksud.so`、strip、zipalign、重签

标签发布需先在 Settings → Secrets and variables → Actions 配置 `KEYSTORE`、
`KEYSTORE_PASSWORD`、`KEY_ALIAS`、`KEY_PASSWORD`；未配置时正式标签构建会主动失败，
避免用一次性密钥发布正式版本。

## 许可

上游 KernelSU 为 GPL-3.0（`kernel/` 与 `uapi/` 目录为 GPL-2.0-only）。Aurora 继续按
GPL-3.0 分发，并保留上游版权与许可声明；每次发布 APK 同时提供对应源码。
