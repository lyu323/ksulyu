# 与上游 KernelSU v3.3.2 的差异清单

本文件回答「和原版有什么区别、哪些东西没有加进来」。基线为上游
[tiann/KernelSU](https://github.com/tiann/KernelSU) `v3.3.2`，管理器包名仍为
`me.weishu.kernelsu`。改动逐项见 [AURORA_CHANGES.md](AURORA_CHANGES.md)。

## 一、上游功能，本仓库已完整保留

以下页面/能力均在上游源码中，Aurora 没有删除，也不是「没加进来」：

| 分组 | 内容 |
| --- | --- |
| 超级用户 | 应用授权列表、su 日志、允许/拒绝与撤销授权 |
| 模块 | 模块列表、安装/刷入、执行模块动作、模块仓库、模板与模板编辑器 |
| App Profile | 应用配置、uid/gid/组、能力、SELinux 与降级/隔离规则 |
| 安装与内核 | 安装页、刷入页、GKI/LKM 模式识别、内核更新、Jailbreak 模式入口 |
| 设置与外观 | 设置页、颜色/主题与调色板、悬浮底栏、导航样式、语言与随系统深色 |
| 其他 | 脚本运行、关于页、诊断报告、更新检查与本地下载、启动闪屏动画 |

也就是说，截图里「没有显示超级用户」**不是**因为页面被删了：底部导航的
超级用户页仍在，但列表数据必须通过与管理器证书匹配的内核驱动取得。
诊断报告 `KernelSU: not installed, kernel API: -` 与提权日志
`EXPLOIT FAILED: TIMEOUT` 表明当前设备没有可用的 KernelSU 内核接口，
因此页面为空、也不会出现任何授权请求；Magisk（面具）同理不会显示超级用户。

## 二、Aurora 新增（上游没有）

- Aurora 极光玻璃首页（AuroraHomeSections / AuroraGlass）、极光工具箱
  （复制/分享诊断报告、打开上游 Release）、默认极光青配色。
- 与本仓库发布链配套的工作流：`aurora-build.yml`（证书匹配 LKM + 三 ABI ksud）、
  `aurora-installable.yml`（-15 修复与预览发布）、`sync-apk-to-repo.yml`（APK 入库与 raw 备用直链）。
- `scripts/make_installable.py`：AXML `testOnly` 二进制修补。
- 全新 `Aurora Core` 自适应图标、渐变背景与单色主题图标。
- 更新检查改指本仓库，杜绝上游 `32767` 版本号误报与跨签名下载。
- 中文说明、改动标注、发布与签名规范、下载直链与校验值文档。

## 三、尚未纳入 / 需要设备侧条件（不能靠改 APK 补齐）

| 项目 | 状态与原因 |
| --- | --- |
| 与 Aurora 证书匹配的 GKI LKM / 内核 | **已产出**：`v3.3.2-aurora.18` Release 提供内置 Aurora 证书哈希的各 KMI LKM（本机为 `lkm-aarch64-android12-5.10_kernelsu.ko`）；需在设备上替换「越狱模式」当前加载的 `dfroot.ko`，见 `AURORA_CERT.md` |
| 三 ABI 完整 `ksud` + 正式签名发行版 | **已产出**：`v3.3.2-aurora.18`，三 ABI `ksud`、versionCode 30326、Aurora 极光玻璃 UI + 全新图标，完整上游 v3.3.2 管理器代码 |
| 固定发布证书 | **已配置**：`manager-cert.der` + 4 个 Actions Secrets，后续版本同证书可覆盖升级 |
| 真机 root / 模块 / 授权验证 | 未完成。只做了本地编译、AXML/dex/ZIP 校验、v1/v2/v3 签名与 zipalign 校验 |
| 上游版本号的跨仓库升级 | 已主动移除：Aurora 与官方签名体系不同，官方 APK 不能作为本管理器升级包 |
| 设备内核适配（iQOO Neo8 / Android 16 / 5.10 GKI） | 不在本仓库范围：需要设备内核源码、boot/init_boot 分区备份与 KMI 匹配的 LKM |

## 四、为什么官方管理器能显示超级用户

见 [AURORA_CERT.md](AURORA_CERT.md)：内核 `is_manager_apk()` 用 `EXPECTED_HASH`
校验管理器 v2 签名证书；设备「越狱模式」的自定义 LKM 内置官方证书，故官方
v3.3.2 管理器被 `crown_manager()` 授信，Aurora 旧证书则被拒。这是证书信任问题，
不是缺页面/缺代码；合并官方代码不会改变结果。修复靠**匹配证书的 LKM** 而非改 UI。

## 五、落地顺序建议

1. 安装正式版 APK（Aurora Core 图标 + 图4 极光玻璃 UI），确认界面与诊断信息正常。
2. 若目标是获得 root：先按设备内核版本构建与当前管理器证书匹配的 LKM/内核，
   再刷入并验证 `KernelSU: installed` 与内核 API 版本。
3. 配置签名 Secrets 后用 `aurora-build.yml` 产出三 ABI 正式版，之后版本即可同证书覆盖升级。

> 安装管理器不等于获得 root；内核会校验管理器签名。刷机前务必备份关键数据与分区。
