# v82 · 功能区整合卡并入主页「仓库与更新」（去重）

## 需求
图一（功能页「内核与直达」末尾）画圈的整合卡 4 项 → 全部放到
图二（主页「仓库与更新」卡），重复的不要，原卡删除。

## 重复项对照（不再重复添加）
| 整合卡原项 | 主页「仓库与更新」已有 |
|---|---|
| 检查仓库更新 | 检查仓库更新（同名） |
| 打开最新 Release | 我的 Release + 顶部更新 Banner（同 REPO_RELEASES） |
| 官方上游 Release | 检查上游版本 + 官方上游仓库（同 UPSTREAM_RELEASES / UPSTREAM_URL） |
| 打开模块仓库 | **无** → 唯一并入项 |

## 改动
- `AuroraRepoCard` 末尾补「打开模块仓库」一行（`Route.ModuleRepo`），
  与整合卡原点击行为一致；副标题/标题/其余 6 行与更新 Banner 不动。
- 删除 `AuroraFeatureResourcesCard` 函数及全部调用：
  `FeaturePager` kernel 分区、`HomeMiuix` 与 `HomeMaterial` 的 v81 root 态回挂分支，
  同步清理 4 个 import。
- 功能页「内核与直达」现在只剩 官方功能直达 + 内置官方 LKM 两张卡。

## 检查
- root 态入口不丢：v81 的「root 无 FEATURE 目的地」风险由本次合并天然消除，
  因为 `AuroraRepoCard` 在 root / 只读两套首页装配里一直存在。
- 括号配对、import 使用/未用扫描、字符串引用全绿；
  双轨导航、slot 装配、MVC、状态卡、v77～v81 修复全部保留。
