# Aurora 固定发布证书与内核信任修复

本文件回答「为什么提权成功、官方管理器能显示超级用户/模块，而 Aurora 不显示」，
并给出唯一能让 Aurora 被内核信任的可复现做法。

## 1. 根因：内核校验证书，不是校验代码

KernelSU 内核侧 `kernel/manager/apk_sign.c` 的 `is_manager_apk()` 调用
`check_v2_signature(path, EXPECTED_SIZE, EXPECTED_HASH)`，从 `/data/app/.../base.apk`
读取 v2 签名块里的证书，与编译进内核/LKM 的 `EXPECTED_HASH` 比对；
`kernel/manager/throne_tracker.c` 里只有 `is_manager` 为真才会 `crown_manager()`，
给该 UID 授予 KernelSU 的 ioctl/su 能力。

`kernel/Kbuild` 的默认值是**上游官方管理器证书**：

```
KSU_EXPECTED_SIZE ?= 0x033b
KSU_EXPECTED_HASH ?= c371061b19d8c7d7d6133c6a9bafe198fa944e50c1b31c9d8daa8d7f1fc2d2d6
```

设备上的「越狱模式 / 自定义 LKM」（提权日志里的 `dfroot.ko`）沿用这个默认值，
所以官方 `KernelSU_v3.3.2_32767-release.apk` 能通过校验，显示 35 个超级用户、9 个模块；
Aurora 用自己的证书签名，`is_manager` 为假，内核根本不把它当管理器，于是
`KernelSU: not installed, kernel API: -`，超级用户列表为空、也不会有授权弹窗。

**结论：把官方管理器代码合并进来不会改变结果。** Aurora 本来就是基于上游 v3.3.2
管理器的完整源码分叉（超级用户、模块、App Profile、su 日志等页面一个没删，
见 `AURORA_GAP.md`）。差别只在 APK 的 v2 签名证书。官方私钥不可能取得，
因此正确做法是把**内核/LKM 里内置的期望证书换成 Aurora 证书**。

## 2. 本仓库的固定证书

| 项 | 值 |
| --- | --- |
| 证书文件 | `manager-cert.der`（X.509 DER，公钥信息，可公开） |
| 证书 SHA-256 | `6b5e159bec47c3b9981fa920188f19f9002f7761ff3e0688e889b84d16f861d2` |
| 证书长度 | `849` 字节 = `0x0351` |
| 密钥别名 | `aurora` |
| keystore | **不入库**，仅存放于仓库 Actions Secrets（`KEYSTORE` 等 4 项） |

`EXPECTED_SIZE` 必须是证书 DER 字节数的十六进制（`0x0351`），`EXPECTED_HASH` 是
该 DER 的 SHA-256。二者由 `.github/workflows/aurora-build.yml` 的 `prepare-signing`
自动导出并传给 LKM 构建，最终 `repack-and-release` 会校验 APK 签名证书与 LKM
使用的证书一致。已核对 `v3.3.2-aurora.25` 的 APK 证书指纹与
`lkm-aarch64-android12-5.10_kernelsu.ko` 内内置的哈希均为 `6b5e159b…`，
而上游官方证书哈希不在该 LKM 中。

## 3. 让真机信任 Aurora 的操作

1. 打开本仓库 `v3.3.2-aurora.25` Release，取 APK（用上面固定证书签名）与
   `lkm-aarch64-android12-5.10_kernelsu.ko`（与设备 `5.10.246-gki` / KMI `android12-5.10` 匹配，
   且已内置 Aurora 证书哈希）。
2. 把当前「越狱模式」加载的 `dfroot.ko` 换成该匹配证书的 LKM（按你所用提权工具的
   注入流程，`patch: <target> <- <ko>` 那一步替换文件）。**替换前备份
   boot/init_boot 与相关分区**，KMI 不匹配会导致无法启动。
3. 重启使内核重新加载 LKM，再打开 Aurora：首页应显示「工作中」而非「未安装」，
   诊断报告出现 `KernelSU: installed` 与内核 API 版本，超级用户/模块恢复数据。
4. 若继续用官方证书的内核，Aurora 仍会被 `is_manager` 拒绝；这是预期行为，
   不是 App 的 bug。

仓库内备用下载通道（与 Release 资产逐字节一致）：
`https://raw.githubusercontent.com/lyu323/ksulyu/apk-assets/production/KernelSU_Aurora_v3.3.2-aurora.25_30044-release.apk`、`https://raw.githubusercontent.com/lyu323/ksulyu/apk-assets/production/lkm-aarch64-android12-5.10_kernelsu.ko`。

也可自行编译内核 LKM，显式指定：

```bash
make KSU_EXPECTED_SIZE=0x0351 \
     KSU_EXPECTED_HASH=6b5e159bec47c3b9981fa920188f19f9002f7761ff3e0688e889b84d16f861d2
```

## 4. 版本号与「已安装相同版本」

预览包的 `versionCode=30000`、`versionName=aurora-source`。正式链由
`manager/build.gradle.kts` 按提交数生成 `30000 + commitCount`，`versionName` 取
`git describe`，因此不再与旧预览包同版本，vivo 安装器不会停在
「已安装相同版本」提示。

但**证书变更仍需先卸载同包名管理器**（或在 vivo 弹窗选「重新安装当前版本」，
它等价于卸载后安装，数据会清空）。此后同证书版本即可直接覆盖升级。


## 全 KMI 资产对照（18 份，全部内置同一 Aurora 证书哈希）

| KMI | aarch64 | x86_64 |
|---|---|---|
| android12-5.10 | ✓ | ✓ |
| android13-5.10 | ✓ | ✓ |
| android13-5.15 | ✓ | ✓ |
| android14-5.15 | ✓ | ✓ |
| android14-6.1 | ✓ | ✓ |
| android15-6.6 | ✓ | ✓ |
| android16-6.12 | ✓ | ✓ |
| android17-6.18-kg5 | ✓ | ✓ |
| android17-6.18-kg6 | ✓ | ✓ |

文件名格式：`lkm-<aarch64|x86_64>-<KMI>_kernelsu.ko`。
Release 直链：`https://github.com/lyu323/ksulyu/releases/download/<TAG>/<文件名>`；
仓库内备用直链：`https://raw.githubusercontent.com/lyu323/ksulyu/apk-assets/production/lkm/<文件名>`。
KMI 必须与设备实际内核接口一致（`cat /proc/sys/kernel/osrelease`），
内核 SubLevel 不属于 KMI；刷入前务必备份 boot/init_boot。
riscv64 只有 ksud，没有 LKM 驱动资产。

