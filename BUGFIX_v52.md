# v52 检查与修复清单

## 一、KSUYU 侧

| # | 问题 | 性质 | 修复 |
|---|---|---|---|
| 1 | `AuroraAppProfileCard` 的 `probe()` 探测 `ksud temporary-root --help`，确认按钮却执行 `Natives.setAppProfile`；所选时长（10 秒 / 直到重启等）被 v51 降级为"仅本地偏好"，探测与实际提交仍是两条通道 | 语义错配 / 功能未打通 | `applyGrant` 等价重写 Nova 的 `TemporaryRoot.saveProfile`：`ksud temporary-root apply <selfUid> <mode> <expectedRoot> <json>`，`mode=seconds/permanent`，`Json.encodeDefaults` 序列化 `Natives.Profile`；探测通过时所选时长真正生效，探测不通过则完全不执行 |
| 2 | v51 卡内文案与移植报告写"时长仅本地偏好、探测与提交不等价"，与 v52 实现相反 | 文档过期 | 卡内说明、按钮名「确认提交(temporary-root apply)」、结果文案、复制的移植报告同步更新；`NOVA_PORT_REPORT.md` 补 apply 命令面一行并改写未移植说明 |
| 3 | `scope.launch` 内直接读 `options[armed].seconds`，用户在协程启动前再点 chip 会取到别的时长 | 竞态 | 点击时先 `val idx = armed` 捕获，协程内用 `options[idx]` |

## 二、配套词条模块 v1.5.0

| # | 问题 | 复现 | 修复 |
|---|---|---|---|
| 1 | `stats()` 把 awk 结果整体 `\| sort` | 输出里 `--- 类别 ---` 跑到列表末尾、`词条总数: 158` 夹在类别中间，结构完全乱（v1.0 起存在） | awk 内定序：状态按 AUTO/NOFIX/FLAKY/GUIDE，类别按 `entries.tsv` 首次出现顺序，去掉外层 sort |
| 2 | `usage()` 中 `top` 列两次，其中一条是旧描述；`hits` 仍写「含已消失项」 | 直接看 `sh glossary.sh` 帮助 | 删除重复项，hits 改为「实测 6 项异常 → 词条索引 / 通道 / 配方编号」 |
| 3 | `check()` 把 `getprop adb_enabled`(通常空) 与 `settings get global adb_enabled` 无分隔拼接；`getenforce` 失败无兜底 | 自查输出 `adb_enabled:` 空行、SELinux 空值 | 拆成两行标明来源，补 `\|\| echo 未知` |
| 4 | WebUI 带参调用仍裸拼进 shell 字符串 | `run('plan '+dev.value)` 等 | 统一 `run(sub, arg)`，可变参数一律经 `shQuote`；`doShow` 去掉冗余两次赋值 |
| 5 | 发版时 `update.json` 的 `zipUrl` 未随版本号更新 | 门禁断言直接抓到「zipUrl 未指向当前版本」 | 改为全量替换版本串；门禁已有三者一致性断言，本次真实拦下一次 |

门禁新增 8 条回归断言：stats 不含外层 sort、状态定序、usage 无重复 top 与过时描述、
check 两行拆分与兜底、WebUI `run(sub,arg)` / `shQuote(arg)` / 无裸拼 plan / doShow 简化。

## 三、未改动的已知边界（非 bug）

- 本仓库 ksud 的 `enum Commands` 无 `Kpm` / `temporary-root` 变体，内核侧也需
  `CONFIG_KPM=y`，故 KPM 卡与 AppProfile 卡在真机默认均显示"不支持/只读"，属硬边界。
- 文档声明仅供技术学习、环境研究与自查定位；本地自查 ≠ 检测器结果，不保证完全生效。
