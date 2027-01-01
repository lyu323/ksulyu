# v58 检查与修复清单 · 内核架构与底层重制

## 一、新的内核架构层（本轮主项）

新增 `AuroraKernelArch.kt`，把此前散落在 `AuroraLkmLocal` / 驱动状态卡 / 隐藏卡里的
内核相关口径收敛成单一只读入口：

| 项 | 内容 |
|---|---|
| 双路径 | `Mode.GKI`（替换 boot 内核镜像）/ `Mode.LKM`（加载 kernelsu.ko），含各自硬边界 |
| KMI 矩阵 | 由 `AuroraLkmLocal.KMI_TABLE` 单点生成，9 KMI × 2 架构 = **18 份内置资产** |
| 授信链 | 管理器证书 → 内核 EXPECTED_HASH → 内核授信 → supercall / 匹配证书 LKM |
| 命令面 | `adb push` + `ksud insmod` / `insmod` / `rmmod`，纯文本只供复制，不执行 |
| 诊断 | `report()` 矩阵与授信链、`fullReport()` 叠加本机 uname -r / ABI / 资产命中 |

新增「内核」页 `AuroraKernelCard`：模式 / 矩阵 / 授信 / 本机四个分页，矩阵内 18 个资产
可直接点选，配「本机探测」「复制加载命令」「复制内核矩阵」「复制完整内核诊断」四个入口。
注册进 `AuroraHubSpec`，root 与非 root 都可见。

**如实边界（关于"内置 GKI 和 LKM 全部内核"）**：APK 内已真实内置 18 份匹配证书的
`kernelsu.ko`（9 KMI × aarch64/x86_64，7,376,472 字节），这轮把它们的矩阵、双模式与
授信链做进架构层。**GKI 内核镜像不能、也不该塞进管理器 APK**：它是按设备与 KMI 编译的
boot / init_boot 镜像，刷入属高风险不可逆操作，文档声明亦明确风险自担。管理器只做资产
索引与命令引导，不内置内核二进制、不自动刷 boot、不自动加载 .ko。KMI 不在 9 项矩阵内
需自定义 KO 或改走 GKI 路径，不能强行加载。

## 二、底层系统架构重制

`AuroraSystem` 从五层扩到含内核层，并让此前只被文档引用的 `Sampling` 真正生效：
- 新增 `Sampling.shouldDetect` / `detectKey` / `markDetected` / `cacheState`，
  内核指纹（uname -r | 架构 | 资产数）缓存由 `fullReport()` 落盘；设计页与系统报告可见
- `Diagnostics.systemReport()` 内联 `AuroraKernelArch.report()`；`fullReport()` 追加本机内核探测段
- `LAYERS` 加「内核层」，`AuroraHubSpec.summary()` 架构行同步更新
- 「系统架构」页新增内核层与采样缓存状态行

## 三、查到并修的真 bug

| # | 问题 | 修复 |
|---|---|---|
| 1 | `AuroraLkmLocal.exportPublic()` 插入 `IS_PENDING=1` 占位后，`openOutputStream` 失败或拷贝抛错会直接跳出，**文件管理里残留一个永远 pending 的空条目** | `try/finally` + `done` 标志，失败一律 `resolver.delete(uri)` 清占位 |
| 2 | 「本机探测」按钮同时调 `fullReport()` 和 `recommended()`，**一次点击跑两遍 assets 枚举与 uname 探测** | 只调 `recommended()` 一次并格式化结果；完整诊断按钮独立跑一次 |
| 3 | `AuroraKernelCard` 初版有 `KernelChip` 与 `KernelAction` 两个完全相同的 Composable | 合并为一个，按 `primary` 区分 |

另对 aurora 包全量做了 Compose 符号 ↔ import 一致性扫描与括号平衡检查，无缺失项
（v57 曾因漏 `remember` import 导致发布链编译失败，这轮提前拦住）。

## 四、配套词条模块 v1.11.0

- `check()` 的 `adb_enabled(getprop)` 属性为空时输出空行：`getprop` 失败也返回 0，
  `|| echo 未知` 不触发，现改用 `grep -v '^$' || echo 未知` 明确标注
- `system` 把「22 函数 / 20 分支」改为明确标注「20 子命令 + 2 内部函数」
- 门禁加 2 条断言防回退；20 子命令全量回归通过

## 五、未改动的已知边界（非 bug）

- 本仓库 ksud 无 `Kpm` / `temporary-root` 变体，内核侧需 `CONFIG_KPM=y`，
  两张卡在真机默认显示"不支持/只读"，属硬边界。
- 文档方案仅供技术学习、环境研究与自查定位；本地自查 ≠ 检测器结果；
  加载 `.ko` 需匹配 KMI 并备份 boot/init_boot，未做真机加载验证。

## 六、发布链编译修复（本轮实测）

首次 v58 发布链 `:app:compileReleaseKotlin` 报
`AuroraKernelCard.kt:120 Unresolved reference 'name' on receiver of type 'Any'`：
`list.ifEmpty { listOf("（无）") }` 把 `List<Asset>` 的元素类型推成 `Any`，
后面 `joinToString { it.name }` 就找不到 `name`。改为显式
`if (list.isEmpty()) "（无）" else list.joinToString(" / ") { it.name }`。
临时诊断工作流与日志已从仓库清理，不作为交付内容。
