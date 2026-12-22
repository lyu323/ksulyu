#!/usr/bin/env python3
"""检查两个 APK 能否直接覆盖安装（同包名 / 同签名证书 / versionCode 不下降）。

用法：
  python3 scripts/check_signing_compat.py 已安装.apk 待安装.apk
可通过 ANDROID_HOME / ANDROID_SDK_ROOT 指定 Android SDK；需要 build-tools 里的
apksigner 与 aapt2。退出码 0 = 可直接覆盖，2 = 不能直接覆盖并给出原因。
"""
import os, re, subprocess, sys

def tools():
    root = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT") or ""
    bt = os.path.join(root, "build-tools")
    if not os.path.isdir(bt):
        return None, None
    ver = sorted(os.listdir(bt))[-1]
    d = os.path.join(bt, ver)
    return os.path.join(d, "apksigner"), os.path.join(d, "aapt2")

def run(cmd):
    return subprocess.run(cmd, capture_output=True, text=True).stdout

def inspect(apk, apksigner, aapt2):
    out = run([apksigner, "verify", "--verbose", "--print-certs", apk])
    m = re.search(r"certificate SHA-256 digest:\s*([0-9a-fA-F:]+)", out)
    cert = m.group(1).replace(":", "").lower() if m else ""
    badging = run([aapt2, "dump", "badging", apk])
    pkg = re.search(r"package: name='([^']+)'", badging)
    vc = re.search(r"versionCode='(\d+)'", badging)
    return {
        "pkg": pkg.group(1) if pkg else "?",
        "vc": int(vc.group(1)) if vc else -1,
        "cert": cert,
        "verified": "Verifies" in out,
    }

def main():
    if len(sys.argv) != 3:
        print(__doc__); return 1
    apksigner, aapt2 = tools()
    if not apksigner:
        print("找不到 Android build-tools，请设置 ANDROID_HOME"); return 1
    a, b = (inspect(x, apksigner, aapt2) for x in sys.argv[1:3])
    print("已安装: pkg=%s versionCode=%s cert=%s vfy=%s" % (a["pkg"], a["vc"], a["cert"], a["verified"]))
    print("待安装: pkg=%s versionCode=%s cert=%s vfy=%s" % (b["pkg"], b["vc"], b["cert"], b["verified"]))
    reasons = []
    if not (a["verified"] and b["verified"]): reasons.append("签名校验未通过")
    if a["pkg"] != b["pkg"]: reasons.append("包名不同")
    if not a["cert"] or a["cert"] != b["cert"]:
        reasons.append("签名证书不同 → 必须先卸载同包名旧应用（一次性），之后同证书链可直接覆盖")
    if b["vc"] < a["vc"]: reasons.append("待安装 versionCode 更低（降级）")
    if reasons:
        print("\n不能直接覆盖：")
        for r in reasons: print("  - " + r)
        return 2
    print("\n可直接覆盖安装：同包名、同证书、versionCode 未下降。")
    print("同版本重装还可用：adb install -r " + sys.argv[2])
    return 0

if __name__ == "__main__":
    sys.exit(main())
