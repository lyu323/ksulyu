# 源码、APK 与公开仓库发布指引

本文件不包含任何访问令牌。不要把 GitHub PAT、keystore 密码或 Android `local.properties` 提交到仓库。

## 1. 公开仓库应由账号持有人授权创建

目标公开仓库为 `https://github.com/lyu323/ksulyu`。如果仓库尚未创建，由账号持有人在 GitHub 网页新建 **Public** 空仓库，不要勾选自动生成 README、.gitignore 或 license（上游仓库已包含这些内容）。

如果使用 GitHub CLI，先由账号持有人执行 `gh auth login` 完成官方授权。无论使用网页还是 CLI，**提交 Aurora 修改都是推送前的必要步骤**。在源码根目录执行（把 `YOUR_NAME`、`YOUR_EMAIL` 换成实际值）：

```bash
git config user.name "YOUR_NAME"
git config user.email "YOUR_EMAIL"
git add -A
git commit -m "KernelSU Aurora v3.3.2: UI, diagnostics and release chain"

# 当前 clone 通常已有指向上游的 origin；先查看，再选择 set-url 或 add。
git remote -v
git remote set-url origin https://github.com/lyu323/ksulyu.git

# 仅当 git remote 输出中没有 origin 时改用：
# git remote add origin https://github.com/YOUR_ACCOUNT/YOUR_REPO.git

git branch -M main
git push -u origin main
```

如果仓库尚未创建，可在网页新建 **Public** 空仓库，或在没有 `origin` 时使用 `gh repo create KernelSU-Aurora --public --source=. --remote=origin --push`。已有 `origin` 时不要重复执行 `git remote add` 或假定 `gh repo create` 会替换它。

如果你拿到的是不含 `.git` 的源码 ZIP，则先执行一次 `git init`，再执行上述提交和远端设置步骤。即使跳过 Git 初始化，当前构建脚本也能生成 `aurora-source` 版本名，但标签构建仍需要完整 Git 历史。

推送时由 Git 弹出的浏览器登录或凭据管理器完成认证；不要把 PAT 写进 remote URL、命令行、截图或仓库文件。若旧令牌曾出现在聊天、日志或截图中，应到 GitHub Settings → Tokens 吊销，并检查 Security log。

## 2. 发布可追溯的完整 APK 与对应源码

仓库已包含 `.github/workflows/aurora-build.yml`。完整流程会先固定管理器签名证书，构建与该证书匹配的 GKI LKM、`ksuinit` 和三种 ABI 的完整 `ksud`，再构建 Aurora 管理器、替换原生组件、zipalign、重新签名并校验证书和 APK 内容。

**推送标签前必须先配置以下四个签名 Secrets**；标签构建遇到缺失密钥会直接失败，避免用一次性密钥发布正式版本。在仓库 **Settings → Secrets and variables → Actions** 配置：

| Secret | 内容 |
| --- | --- |
| `KEYSTORE` | keystore 文件的 Base64（不是明文密码） |
| `KEYSTORE_PASSWORD` | keystore 密码 |
| `KEY_ALIAS` | 密钥别名 |
| `KEY_PASSWORD` | 密钥密码 |

生成 Base64 的本地命令示例：

```bash
base64 -w0 aurora-release.jks       # Linux
base64 -i aurora-release.jks        # macOS
```

keystore 和密码必须另行安全备份；丢失后通常无法给已安装应用签发可覆盖升级的同签名 APK，也无法让同一签名体系的新内核继续识别管理器。

配置完成并推送 `main` 分支后，执行：

```bash
git tag v3.3.2-aurora.8
git push origin v3.3.2-aurora.8
```

在 GitHub 仓库的 **Actions → Aurora Manager Build** 查看构建。成功后：

- 普通 `workflow_dispatch` 构建且未配置 Secrets 时，会生成仅该次构建有效的临时密钥；产物在 Artifacts 下载，只适合测试，不同次构建通常不能互相覆盖升级。
- 标签构建：在 **Releases** 下载最终重打包 APK、与 Aurora 证书匹配的各 KMI LKM、独立 `ksud`/`ksuinit`、`SHA256SUMS.txt`、完整源码 ZIP 与源码校验文件。
- 含 `-aurora` 的标签只会触发 Aurora 发布链；上游 `Release` 工作流会跳过 `build-manager`，避免把官方证书 LKM 混进同一 Release。

### 签名与现有内核的兼容性

KernelSU 内核/LKM 会校验管理器签名。Aurora 使用自己的证书后，官方预编译内核或 LKM 中内置的官方证书不会自动信任它。因此：

- 不要承诺“官方内核 + 直接覆盖 Aurora APK 后 root 保持可用”。
- 完整方案应同时分发本次 CI 构建、与 Aurora 证书匹配的 LKM/内核，或提供使用同一证书哈希自行编译的内核。
- 替换内核/LKM 前必须备份 boot/init_boot 等相关分区，并确认机型、KMI、镜像和刷写方式；错误刷写可能导致无法启动。
- 仅安装 APK 可以查看界面和诊断信息，但不代表设备已经获得 root。

## 3. GPL-3.0 对应源码检查清单

每次对外发布 APK 前确认：

1. Release 标签对应的提交已经推送到公开仓库。
2. 该提交包含全部 Aurora 修改、构建脚本和依赖锁定信息。
3. 根目录 `LICENSE` 及上游版权、NOTICE、第三方许可未被删除。
4. `AURORA_CHANGES.md` 与实际修改一致。
5. Release 同时提供对应源码包，或提供可公开访问的同标签源码地址。
6. 不提交 `local.properties`、`.jks`、`.keystore`、密码、令牌、`.gradle/`、`build/` 或临时诊断数据。
7. 不把官方 APK 改名为 Aurora 后冒充本次源码构建；发布说明应写清实际构建提交和签名方式。

公开仓库或源码 Release 是履行对应源码提供义务的一种方式。即使以后仓库转为私有，也不能拒绝已收到 APK 的用户依据 GPL 索取对应源码。

## 3.5 预发布、下载直链与 -15 安装错误

- 只有 Pre-release 时，`/releases/latest` 不会返回任何资产：请发布一个普通 Release，或在
  README 中给出 `https://github.com/lyu323/ksulyu/releases/download/<tag>/<asset>` 固定直链。
- 发布说明、README、AURORA_README.zh-CN.md 里的链接必须与真实资产名一致；
  `gh release view <tag>` / REST API 的 assets 列表可用于核对，不要凭记忆写链接。
- `assembleDebug` 产出的 APK 带 `android:testOnly="true"`，系统安装器会报
  `INSTALL_FAILED_TEST_ONLY (-15)`（vivo/OriginOS 显示「软件包似乎无效」）。
  对外提供预览包前，用 `scripts/make_installable.py` 修补二进制清单，
  再 `zipalign -f 4` 与 `apksigner sign`；`.github/workflows/aurora-installable.yml`
  把这套流程自动化并发布到 Release。
- `.github/workflows/sync-apk-to-repo.yml` 把预览 APK 同步到 `apk-assets` 分支的
  `download/`；`.github/workflows/sync-production.yml` 把正式版 APK 与匹配证书 LKM
  同步到同一分支的 `production/`，提供 `raw.githubusercontent.com` 备用直链。
  Release 资产与分支文件 SHA-256 必须一致，发布说明、README 与中文说明应同时给出
  当前有效的直链（现为 `production/`）。
- 修补/重签后证书会变化，发布说明需写明「先卸载同包名管理器再安装」，
  并注明该包仅 arm64-v8a、安装不等于获取 root。

## 4. 设备完整内核包另行适配

管理器 APK 可独立安装，但不能据此承诺获取 root。机型适配需要 `uname -r`、Android 版本、机型代号及设备内核源码/boot 镜像；详见 `AURORA_README.zh-CN.md` 第“完整内核适配”部分。
