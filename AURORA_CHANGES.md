# Aurora modifications / 修改说明

This file records the manager changes made by the Aurora fork so that modified versions are identifiable under GPL-3.0. Upstream copyright, license texts, notices and source headers remain unchanged unless a file listed below was modified.

本文件记录 Aurora 改版对上游管理器的修改，便于识别修改版本并满足 GPL-3.0 的修改标注与对应源码要求。上游版权、许可证和声明继续保留。

## Baseline / 基线

- Upstream: https://github.com/tiann/KernelSU
- Release tag: `v3.3.2`
- Component: `manager/` Android application, plus build/release documentation and CI packaging configuration. Kernel and `ksud` source interfaces remain unchanged.
- The Android application ID remains `me.weishu.kernelsu`; Aurora release packages are signed with the maintainer's Aurora certificate rather than the upstream KernelSU release certificate. The CI builds signature-matched LKM assets for that certificate.
- The bundled `ksud` and its LKM/`ksuinit` assets are built from the corresponding source in this repository during the full release workflow.

## Changed files / 修改文件

### Added / 新增

- `manager/app/src/main/java/me/weishu/kernelsu/ui/component/aurora/AuroraGlass.kt`
  - Aurora background, glass card, status badge, icon tile and section title components.
- `manager/app/src/main/java/me/weishu/kernelsu/ui/screen/home/AuroraHomeSections.kt`
  - Redesigned home status/information cards and diagnostic toolbox.
  - Copy/share diagnostic report and open upstream releases.
- `manager/app/src/main/res/drawable/ic_launcher_aurora_background.xml`
  - Aurora launcher background.
- `.github/workflows/aurora-build.yml`
  - Build the manager certificate, signature-matched GKI LKM assets, `ksuinit`, complete per-ABI `ksud`, and the manager APK.
  - Keep the DER certificate within the kernel's 1024-byte limit and verify the final APK signing certificate against the LKM parameters.
  - Repack/zipalign/resign the final APK with all three ABIs and publish the APK, matched LKM/`ksud`/`ksuinit` assets, checksums and source archive on version tags.
- `AURORA_README.zh-CN.md`, `AURORA_CHANGES.md`, `DISTRIBUTION.md`
  - User instructions, change record and source-distribution notes.

### Modified / 修改

- `manager/app/src/main/java/me/weishu/kernelsu/ui/screen/home/HomeMiuix.kt`
  - Add Aurora backdrop and use the redesigned status, system information and toolbox sections.
- `manager/app/src/main/res/values/strings.xml`
  - English strings for Aurora UI and diagnostic actions.
- `manager/app/src/main/res/values-zh-rCN/strings.xml`
  - Simplified Chinese strings for Aurora UI and diagnostic actions.
- `manager/app/src/main/res/drawable/ic_launcher_foreground.xml`
  - Redesigned launcher foreground mark.
- `manager/app/src/main/res/mipmap-anydpi/ic_launcher.xml`
  - Use the Aurora launcher background.
- `manager/app/build.gradle.kts`
  - Display application name changed to `KernelSU Aurora`; application ID remains `me.weishu.kernelsu`.
- `manager/build.gradle.kts`
  - Make Git version metadata optional so source archives without `.git` remain buildable.
- `manager/app/src/main/java/me/weishu/kernelsu/data/repository/SettingsRepositoryImpl.kt`
  - Use Aurora cyan as the default seed color for fresh installations; existing saved color choices and the dynamic-color option remain available.
- `manager/app/src/main/java/me/weishu/kernelsu/ui/theme/Colors.kt`
  - Replace the cyan preset with the Aurora accent color.
- `manager/gradle.properties`
  - Limit Gradle/JVM parallelism and memory use for constrained build environments.
- `.github/workflows/release.yml`
  - Skip the upstream manager release chain for tags containing `-aurora`, preventing official-certificate LKM assets from being mixed into an Aurora release.

## Source correspondence / 源码对应

The exact source for a distributed APK is identified by the Git tag and commit from which it was built. For tag builds, the workflow publishes `git archive HEAD` as the source ZIP. Users may also obtain the corresponding source from the public repository at that tag.

Local `local.properties`, signing keys, passwords, build caches and generated APKs are not part of the source configuration and must not be committed.

## Not an official release / 非官方声明

Aurora is an independent modification. Do not represent it as an official KernelSU release or imply endorsement by the upstream maintainers. Kernel and device compatibility remain determined by the user's kernel, `ksud`, Android version and device environment.
