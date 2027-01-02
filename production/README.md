# 正式版资产（仓库内分发通道）

由 `.github/workflows/sync-production.yml` 从正式 Release 同步，
与 Release 资产逐字节一致，提供不依赖 release-assets CDN 的
`raw.githubusercontent.com` 下载通道。

- APK：正式版三 ABI 管理器，固定 Aurora 证书签名
- `lkm/`：**官方全部 9 个 KMI × aarch64 / x86_64 = 18 份**
  匹配证书 LKM，全部内置 Aurora 管理器证书哈希
  `6b5e159bec47c3b9981fa920188f19f9002f7761ff3e0688e889b84d16f861d2`
- 校验值：`SHA256SUMS.txt`（含 APK 与全部 18 份 LKM）

KMI 对照、选择方式与刷入备份提醒见仓库 `AURORA_CERT.md`、
`AURORA_GAP.md` 与 `AURORA_CHANGES.md`。
