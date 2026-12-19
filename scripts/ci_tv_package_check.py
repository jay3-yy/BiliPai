#!/usr/bin/env python3
"""TV APK 合规门：对最终安装包做机器可判定断言。

断言项（对应 Android TV 官方要件与本项目 TV 版约束）：
  1. applicationId == com.android.bilipai.tv
  2. targetSdkVersion == 30（目标 TV 系统 Android 11）
  3. minSdkVersion <= 30（可在 Android 11 上安装）
  4. 恰好一个 launchable-activity，且带 LEANBACK_LAUNCHER（桌面只出现一个图标）
  5. intent-filter 中不存在裸 LAUNCHER 分类（防止电视桌面收录为「手机样式」第二图标）
  6. application 声明 android:banner（TV 主屏横幅）
  7. uses-feature android.software.leanback 存在
  8. uses-feature android.hardware.touchscreen required=false（TV 可用性要件）

输出：stdout 摘要 + 可选 --out-dir 落盘 badging.txt / manifest-xmltree.txt / summary.md
"""

from __future__ import annotations

import argparse
import os
import re
import subprocess
import sys
from pathlib import Path

EXPECTED_PACKAGE = "com.android.bilipai.tv"
EXPECTED_TARGET_SDK = 30


def find_tool(*names: str) -> str | None:
    sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT") or ""
    candidates: list[str] = []
    if sdk:
        bt = Path(sdk) / "build-tools"
        if bt.is_dir():
            versions = sorted(
                (p for p in bt.iterdir() if p.is_dir()),
                key=lambda p: [int(x) if x.isdigit() else 0 for x in re.split(r"[.\-]", p.name)],
            )
            for v in reversed(versions):
                for n in names:
                    candidates.append(str(v / n))
    for n in names:
        candidates.append(n)
    for c in candidates:
        if Path(c).is_file() or _which(c):
            return c
    return None


def _which(cmd: str) -> str | None:
    from shutil import which

    return which(cmd)


def run(cmd: list[str]) -> str:
    proc = subprocess.run(cmd, capture_output=True, text=True)
    if proc.returncode != 0:
        raise SystemExit(f"command failed ({proc.returncode}): {' '.join(cmd)}\n{proc.stderr}")
    return proc.stdout


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--apk", required=True)
    ap.add_argument("--out-dir", default=None)
    args = ap.parse_args()

    apk = Path(args.apk)
    if not apk.is_file():
        raise SystemExit(f"APK not found: {apk}")

    aapt = find_tool("aapt")
    if not aapt:
        raise SystemExit("aapt not found under $ANDROID_HOME/build-tools (AGP build should install it)")

    badging = run([aapt, "dump", "badging", str(apk)])
    xmltree = run([aapt, "dump", "xmltree", str(apk), "AndroidManifest.xml"])

    failures: list[str] = []
    notes: list[str] = []

    def check(cond: bool, label: str, detail: str = "") -> None:
        if cond:
            notes.append(f"PASS  {label}" + (f" — {detail}" if detail else ""))
        else:
            failures.append(f"FAIL  {label}" + (f" — {detail}" if detail else ""))

    # 1. package
    m = re.search(r"package: name='([^']+)'", badging)
    pkg = m.group(1) if m else ""
    check(pkg == EXPECTED_PACKAGE, "applicationId", pkg)

    # 2/3. sdk versions
    mt = re.search(r"sdkVersion:'(\d+)'", badging)
    mtt = re.search(r"targetSdkVersion:'(\d+)'", badging)
    min_sdk = int(mt.group(1)) if mt else -1
    target_sdk = int(mtt.group(1)) if mtt else -1
    check(target_sdk == EXPECTED_TARGET_SDK, "targetSdkVersion == 30 (Android 11)", str(target_sdk))
    check(0 < min_sdk <= EXPECTED_TARGET_SDK, "minSdkVersion <= 30", str(min_sdk))

    # 4. exactly one launchable-activity
    launchables = re.findall(r"launchable-activity: name='([^']+)'", badging)
    check(len(launchables) == 1, "exactly one launchable-activity (single icon)",
          ",".join(launchables) or "none")

    # 5. LEANBACK present, bare LAUNCHER absent (in the whole merged manifest intent-filters)
    # 按行计数：aapt xmltree 属性行同时打印 ="v" (Raw: "v")，整串 count 会翻倍
    leanback = sum(1 for ln in xmltree.splitlines() if "android.intent.category.LEANBACK_LAUNCHER" in ln)
    # 裸 LAUNCHER：LEANBACK_LAUNCHER 字符串不包含 "category.LAUNCHER" 子串，可直接判定
    plain = sum(1 for ln in xmltree.splitlines() if "android.intent.category.LAUNCHER" in ln)
    check(leanback == 1, "LEANBACK_LAUNCHER declared exactly once", str(leanback))
    if leanback != 1:
        xlines = xmltree.splitlines()
        for i, ln in enumerate(xlines):
            if "LEANBACK_LAUNCHER" in ln:
                print("  ctx: " + " | ".join(x.strip() for x in xlines[max(0, i - 14):i + 1]))
    check(plain == 0, "no bare LAUNCHER category (would duplicate icon on some TV launchers)", str(plain))
    if launchables and leanback >= 1:
        check(launchables[0].endswith("TvActivity"), "launchable activity is TvActivity", launchables[0])

    # 6. banner
    check("android:banner" in xmltree, "android:banner declared (TV home banner)")

    # 7/8. uses-feature
    check("android.software.leanback" in xmltree, "uses-feature android.software.leanback")
    # aapt badging 可能缺失该条目或用 uses-feature-not-required: 前缀；xmltree 回退时
    # 布尔属性以十六进制打印（false = (type 0x12)0x0，true = 0xffffffff）
    ts_lines = [
        ln for ln in badging.splitlines()
        if "android.hardware.touchscreen" in ln and "uses-feature" in ln
    ]
    for ln in ts_lines:
        print(f"  (badging) {ln.strip()}")
    ts_ok = any(
        ("required='false'" in ln) or ln.strip().startswith("uses-feature-not-required:")
        for ln in ts_lines
    )
    if not ts_ok:
        xlines = xmltree.splitlines()
        for i, ln in enumerate(xlines):
            if 'android:name "android.hardware.touchscreen"' in ln:
                window = xlines[i:i + 6]
                if any("required" in w and ("false" in w or re.search(r"\)0x0\b", w)) for w in window):
                    ts_ok = True
                    break
    check(ts_ok, "touchscreen not required",
          " | ".join(ts_lines) if ts_lines else "xmltree fallback")
    if not ts_ok:
        xlines = xmltree.splitlines()
        for i, ln in enumerate(xlines):
            if "touchscreen" in ln:
                print("  ctx: " + " | ".join(x.strip() for x in xlines[max(0, i - 3):i + 4]))
        for ln in badging.splitlines():
            if "feature" in ln:
                print(f"  (badging) {ln.strip()}")

    # 输出
    summary_lines = ["## TV APK gate", ""]
    summary_lines += [f"- {n}" for n in notes]
    summary_lines += [f"- **{f}**" for f in failures]
    summary = "\n".join(summary_lines) + "\n"
    print(summary)

    if args.out_dir:
        out = Path(args.out_dir)
        out.mkdir(parents=True, exist_ok=True)
        (out / "badging.txt").write_text(badging, encoding="utf-8")
        (out / "manifest-xmltree.txt").write_text(xmltree, encoding="utf-8")
        (out / "summary.md").write_text(summary, encoding="utf-8")

    step_summary = os.environ.get("GITHUB_STEP_SUMMARY")
    if step_summary:
        with open(step_summary, "a", encoding="utf-8") as f:
            f.write(summary)

    if failures:
        print("TV APK gate FAILED", file=sys.stderr)
        return 1
    print("TV APK gate PASSED")
    return 0


if __name__ == "__main__":
    sys.exit(main())
