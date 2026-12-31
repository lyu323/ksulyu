# v54 检查与修复清单

## 一、KSUYU 侧

| # | 问题 | 性质 | 修复 |
|---|---|---|---|
| 1 | 词条库面板在搜索关键字非空时，`list` 是**全库过滤**（不再按分类），但计数行仍写「【当前分类】共 N 条」，复制按钮也写「复制该类词条」 | 语义误导 | 搜索态改为「【全库搜索】共 N 条 · 不受分类限制」，按钮改「复制搜索结果」；非搜索态保留分类口径 |
| 2 | v53 把通道释义写进 `AuroraRouteCard` 的私有 `CHANNELS`，隐藏卡词条库要用就得再抄一份，容易漂移 | 数据重复 | 抽 `AuroraChunqiuChannels.kt` 的 `ChunqiuChannels`（唯一数据源，含 `text()` 可复制文本），RouteCard 改为引用；隐藏卡词条库加「通道释义」chip，展开显示 6 组释义并可一键复制 |

两份改动都不新增依赖、不改导航/ViewModel/Natives、不引入写动作。

## 二、配套词条模块 v1.7.0

| # | 问题 | 复现 | 修复 |
|---|---|---|---|
| 1 | `customize.sh` 的 `ui_print` 引号未闭合：上轮把多行变更块插进引号内，12 行说明变成一个带换行的超长参数 | 安装界面打印格式错乱 | 拆成 12 条独立 `ui_print` |
| 2 | `action.sh` / `uninstall.sh` 用 `MODDIR=${0%/*}`，相对路径调用时退成文件名本身 | `sh action.sh` → `cannot open action.sh/bin/glossary.sh` | 改 `$(cd "$(dirname "$0")" && pwd)`，与 `glossary.sh` 一致 |
| 3 | WebUI 非 KSU 环境回退分支用 `cmd.split('glossary.sh ')[1]` 取子命令，查询串含该文本会取错片段 | 参数含 `glossary.sh ` 时 | 直接回显完整命令 |

门禁新增 7 条断言：`customize.sh` 每条 `ui_print` 引号配对且不少于 10 条、两脚本不用
`${0%/*}`、WebUI 无脆弱 split，以及**逐条读取 zip 内条目**确认无 ELF / 无嵌套 ZIP
（此前只查工作区文件，打包结果是盲区）。

## 三、未改动的已知边界（非 bug）

- 本仓库 ksud 无 `Kpm` / `temporary-root` 变体，内核侧需 `CONFIG_KPM=y`，
  两张卡在真机默认显示"不支持/只读"，属硬边界。
- 文档声明仅供技术学习、环境研究与自查定位；通道释义由社区实测与行为观察整理，
  文档明确未给出缩写表，不冒充官方判据；本地自查 ≠ 检测器结果。
