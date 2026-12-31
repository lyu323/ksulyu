# v51 检查与修复清单

## 一、KSUYU 侧

| # | 问题 | 性质 | 修复 |
|---|---|---|---|
| 1 | `AuroraNovaCard` 切到「分支参考」页后，仍挂载一个 `NOVA_FEATURES.filter` 的空 `Column`，并把「内核侧能力」「核心源码路径」两行重复渲染 | 冗余重组 / 文案重复 | 用 `if (current != "分支参考")` 包住特性列；页脚说明只在该页之外渲染一次 |
| 2 | `AuroraAppProfileCard` 探测的是 `ksud temporary-root --help`，实际「确认」按钮执行的却是 `Natives.setAppProfile`；所选时长并未生效，却给用户「临时授权」的暗示 | 语义不一致 / 误导 | 按钮改「确认提交(setAppProfile)」，结果文案与卡内说明明确「时长仅为本地偏好记录，非内核级临时租约」「探测与提交不等价」，移植报告同步补充 |
| 3 | 仓库 6 份文档停在 `v3.3.2-aurora.43`，README 下载直链指向已不存在的 `KernelSU_Aurora_..._30044-release.apk`；顶部仍写「先卸载同包名管理器再安装」 | 文档过期 / 失效下载入口 | 统一对齐 v51；所有具体 APK 直链改为 `releases/latest` 稳定入口；顶部改为「当前正式版同证书可直接覆盖，仅首次从官方 KernelSU 切换需卸载一次」；补上当前版本功能清单 |

## 二、配套词条模块 v1.4.0

| # | 问题 | 复现 | 修复 |
|---|---|---|---|
| 1 | `search` / `list` 把用户输入当 awk 正则 | `search 'GMS['` → `regular expression compile failed`；`search 'Misc(a)'` 静默漏检 | 改 `index(tolower(...), tolower(q))` 字面匹配 |
| 2 | `document` 用 `grep -n -i "$1"` | 含 `[` `*` 的检索串报错 | 改 `grep -n -i -F -- "$1"` |
| 3 | WebUI 搜索裸拼 shell | 输入带空格被截断成多参数，单引号被 `replace` 吞掉 | 新增 `shQuote()` 单引号包裹并转义内部单引号；空结果给提示 |
| 4 | `hits` / `recipes` / `conflicts` 用 `NR-2` 编号 | 增删一行注释即全体编号错位 | 改 awk 内 `++n` 独立计数 |
| 5 | `usage()` 写死 `v1.0.0` | 每次发版显示旧版本 | 从 `module.prop` 动态读取 |
| 6 | `conflicts.tsv` 末行词条列为「七、Keystore」 | 输出 `#七、Keystore` 不规范 | 规范为 `123,124,126,131` |

门禁新增 10 条回归断言，含 `update.json` 与 `module.prop` / `zipUrl` 三者版本一致性校验，
避免再次出现版本不同步。

## 三、未改动的已知边界（非 bug）

- KPM 卡默认显示「需 CONFIG_KPM=y」、临时 root 探测显示不支持：本仓库 `ksud` 的
  `enum Commands` 无 `Kpm` / `temporary-root` 变体，内核侧也需 `CONFIG_KPM=y`，
  属于硬边界，管理器 APK 无法单独提供。
- 文档声明仅供技术学习、环境研究与自查定位；本地自查 ≠ 检测器结果，
  不保证完全生效，不存在把全部词条一次性隐藏的可行方案。
