# SukiSU-Nova → KSUYU 移植与对照报告

上游：`SukiSU-Nova/SukiSU-Nova`（圈内「KSU 杂鱼面具 / 杂鱼猫娘」，由
`SukiSU-Ultra` 更名而来，原 URL 重定向到新仓库；8120 stars，main 1379 文件）。
许可：非 `kernel/` 部分 GPL-3.0-or-later，`kernel/` GPL-2.0-only；
含动漫人物的 `ic_launcher*` 图标另有专项许可（原画怡子曰曰，版权明风OuO），
**本项目不复制其图标资源**。本仓库按 GPL-3.0 分发，保留上游署名。

## 一、AppProfile：核心已经同源

逐字节比对（仅 `package` 从 `com.sukisu.nova` 换成 `me.weishu.kernelsu` 后完全一致）：

| 文件 | KSUYU | Nova | 结论 |
|---|---|---|---|
| `profile/Capabilities.kt` | 7205 B | 7202 B | 换包名后字节一致 |
| `profile/Groups.kt` | 7923 B | 7920 B | 换包名后字节一致 |
| `ui/component/profile/ProfileConfig.kt` | 2347 B | 2335 B | 换包名后字节一致 |

另有 AppProfileScreen / AppProfileUiState / AppProfileMiuix / AppProfileConfigMiuix /
RootProfileConfigMiuix / TemplateConfigMiuix / TemplateScreen / TemplateEditorScreen /
SuperUserViewModel 等一整套同构结构，KSUYU 与 Nova 都在 —— 因为两者同源于
KernelSU v3.3.2 管理器。所以「移植 AppProfile.kt」的**主体不需要做**。

### 本版实际移植的 Nova 增量

| Nova 能力 | 落地位置 | 方式 |
|---|---|---|
| `Natives.isVersionLessThan` 版本段比较 | `AuroraAppProfileCard.NovaVersionCompare` | 纯 Kotlin 等价重写，无 JNI |
| `TemporaryRoot` 授权时长模型 / 分钟偏好 | `AuroraTemporaryRoot` | SharedPreferences + `RootGrant` 选项（10 秒 / 10 分钟 / 自定义 / 直到重启） |
| `TemporaryRoot.saveProfile` 的 apply 命令面 | `AuroraTemporaryRoot.applyGrant` | 等价 `ksud temporary-root apply <selfUid> <mode> <expectedRoot> <json>`，`mode=seconds/permanent`，所选时长真正生效 |
| 内核无关预览（preview mode）等价判定 | `AuroraAppProfileCard` | 只读探测 + 状态展示 |
| AppProfile 文件级同源清单 | 复制移植报告 | 8 条路径 |

### 明确未移植（硬边界，不假装做）

- Nova `Natives.kt` 新增的 `external fun`：`getFullVersion`、`getHookType`、
  `isAvcSpoofEnabled` / `setAvcSpoofEnabled`、`isMountHideEnabled` / `setMountHideEnabled`。
  这些要 `manager/app/src/main/cpp/jni.cc` 里的 JNI 符号，KSUYU 的 `libkernelsu` 没有，
  直接声明会 `UnsatisfiedLinkError`。
- `TemporaryRoot.status` 仍依赖 ksud；本仓库 `userspace/ksud/src/cli.rs` 的
  `enum Commands` **无 `temporary-root` 变体**，因此卡上默认探测不通过，
  只给只读状态与报告、不写入任何配置。探测与提交现已同走一条通道：
  一旦设备上的 ksud 支持该子命令，apply 即按 Nova 等价参数执行，不再用
  `setAppProfile` 顶替（v52 修正）。
- Nova `AppProfileUiState.temporaryRoot` / `AppProfileActions` 的新增回调、
  `LocalUiMode` / `navigation3` / `SuperUserViewModel` 差异属于整体架构耦合，
  不改动既有导航与 ViewModel，避免破坏可覆盖安装与既有页面。

## 二、KPM：管理器侧命令面已整合

Nova 的 KPM 命令面分散在 `KpmRepository.kt` / `KpmRepositoryImpl.kt` /
`ui/util/KpmKernelModule.kt` / `ui/screen/kpm/*`。本版用 `AuroraKpmCard.kt`
做等价重写并署名：

- 只读探针：`ksud kpm version`，识别 `unrecognized` / `not found` / 空输出
- 只读命令：`kpm list --json` / `kpm list` / `kpm info` / `kpm commands` /
  `kpm help` / `kpm log`
- 写动作（**点一次选中，再点「确认执行」**，不支持时明确拒绝）：
  `kpm load` / `unload` / `reload` / `control` / `install` / `uninstall`
- 模块 ID 做安全字符校验（`isSafeKpmModuleId` 等价），路径单引号转义
- 「复制命令面」输出全部 `ksud kpm ...` 命令

**硬边界**：Nova 的 KPM 需要内核 `CONFIG_KPM=y`，非 GKI 还需
`KALLSYMS=y` / `KALLSYMS_ALL=y`、4.19 以下需 `set_memory.h` 回移；
本仓库 `userspace/ksud/src/cli.rs` 的 `enum Commands` **没有 `Kpm` 变体**，
所以默认判定「不支持：需 CONFIG_KPM=y」，只有探测通过才开放写动作。
不内置 KPM 载荷、不自动加载、不刷内核、不改 CONFIG_*。

## 三、其他可参考的类似分支（GitHub + 玩机社区调研）

| 分支 | 定位 | 值得看的能力 |
|---|---|---|
| KazeSU | Nova 下游 | KPM + 内置 Zygisk + 可选挂载引擎、主题商店、KazeGuard 模块审计、防卡开机 |
| BakaSU（原 ReSukiSU） | SukiSU 系下游 | 最小 hook、多管理器、SUSFS 内置管理、非 GKI 手动 hook |
| TsukiSU | Nova 直接下游 | 模块商店多源与投稿生态、AI 助手、隐藏环境一键向导、云端快照 |
| FinaSU | 独立分支 | FolkZygisk + 内置 Sui(Shizuku) + NoMount VFS、.fpt 主题商店 |
| YukiSU | 独立分支 | C++ 重写 userspace、YukiZygisk、Kasumi 隐藏规则、Lua 插件 |
| SakiSU | vivo/iQOO 专向 | Vermagic 运行时适配、vendor_boot 预载 ko 清理 |
| RKSU / MKSU | 老设备 / 实验 | RKSU 覆盖 4.4~6.18 与 arm32；MKSU 为 Magic Mount API 源头 |
| KernelSU Next / APatch | 旁系参照 | Next 面向 GKI 与 SUSFS 优化；APatch 原生 KPM 与 SuperKey |

仅调研参考，**不复制代码、不合并内核**；各分支许可与兼容性以各自仓库为准。

## 四、架构约束

新增两张卡均为 `@Composable` 纯 UI + 少量 `Dispatchers.IO` 只读 shell 探测：
默认收起、状态分页一次只渲染一组、横滑 chip、静态渐变不逐帧重绘、
文字跟随 `AuroraTextPrefs`、绘制调用恒定；不引入新依赖、不改导航框架、
不改 `Natives` / `jni.cc` / `cli.rs`，保持与 v48 同证书可覆盖安装。
