#!/usr/bin/env python3
"""正式版手动性能采样与分析脚本（无需 root，不干扰操作过程）。

用法：
  python3 scripts/manual_perf_probe.py [--device SERIAL] [--pkg com.android.purebilibili] [--save-dir docs/perf/raw]
"""

from __future__ import annotations

import argparse
import datetime as dt
import os
import re
import subprocess
import sys
import time
from pathlib import Path


def run_adb(device: str, *args: str, check: bool = True) -> str:
    cmd = ["adb", "-s", device, *args]
    res = subprocess.run(cmd, capture_output=True, text=True)
    if check and res.returncode != 0:
        raise RuntimeError(f"adb command failed ({' '.join(cmd)}): {res.stderr.strip()}")
    return res.stdout


def pick_device(explicit: str | None) -> str:
    if explicit:
        return explicit
    out = subprocess.check_output(["adb", "devices"], text=True)
    devices = []
    for line in out.splitlines()[1:]:
        parts = line.strip().split()
        if len(parts) >= 2 and parts[1] == "device":
            devices.append(parts[0])
    if not devices:
        raise RuntimeError("未检测到在线的 adb 设备，请先连接手机并开启 USB 调试。")
    if len(devices) > 1:
        # 优先选择非模拟器真机
        for d in devices:
            if not d.startswith("emulator-"):
                return d
    return devices[0]


def get_pss_mb(meminfo_text: str) -> float | None:
    m = re.search(r"TOTAL PSS:\s*([\d,]+)", meminfo_text)
    if not m:
        return None
    return int(m.group(1).replace(",", "")) / 1024.0


def pct(values: list[float], p: float) -> float:
    if not values:
        return 0.0
    s = sorted(values)
    idx = min(len(s) - 1, max(0, int(len(s) * p / 100.0)))
    return s[idx]


def parse_gfx_summary(text: str) -> dict[str, str]:
    summary: dict[str, str] = {}
    patterns = {
        "total_frames": r"Total frames rendered:\s*(\d+)",
        "janky_new": r"Janky frames:\s*([^\r\n]+)",
        "janky_legacy": r"Janky frames \(legacy\):\s*([^\r\n]+)",
        "p50": r"50th percentile:\s*(\d+ms)",
        "p90": r"90th percentile:\s*(\d+ms)",
        "p95": r"95th percentile:\s*(\d+ms)",
        "p99": r"99th percentile:\s*(\d+ms)",
        "slow_ui": r"Number Slow UI thread:\s*(\d+)",
        "slow_draw": r"Number Slow issue draw commands:\s*(\d+)",
        "slow_bitmap": r"Number Slow bitmap uploads:\s*(\d+)",
        "missed_vsync": r"Number Missed Vsync:\s*(\d+)",
        "deadline_missed": r"Number Frame deadline missed:\s*(\d+)",
        "gpu_p50": r"50th gpu percentile:\s*(\d+ms)",
        "gpu_p90": r"90th gpu percentile:\s*(\d+ms)",
        "gpu_p95": r"95th gpu percentile:\s*(\d+ms)",
        "gpu_p99": r"99th gpu percentile:\s*(\d+ms)",
    }
    for k, pat in patterns.items():
        matches = re.findall(pat, text)
        if matches:
            summary[k] = matches[-1].strip()
    return summary


def parse_profiledata(text: str) -> dict[str, float] | None:
    blocks = text.split("---PROFILEDATA---")
    rows: list[list[str]] = []
    header: list[str] = []
    for b in blocks[1:]:
        lines = [l.strip() for l in b.strip().splitlines() if l.strip()]
        if not lines or not lines[0].startswith("Flags,"):
            continue
        cur_header = [h for h in lines[0].split(",") if h]
        cur_rows = []
        for l in lines[1:]:
            parts = l.split(",")
            if len(parts) >= len(cur_header) and parts[0].isdigit():
                cur_rows.append(parts)
            elif not parts[0].isdigit():
                break
        if cur_rows:
            header = cur_header
            rows = cur_rows

    if not rows:
        return None

    idx = {name: i for i, name in enumerate(header)}
    required = [
        "IntendedVsync", "Vsync", "AnimationStart", "DrawStart",
        "SyncStart", "IssueDrawCommandsStart", "SwapBuffers",
        "FrameCompleted", "GpuCompleted", "DisplayPresentTime",
    ]
    if any(k not in idx for k in required):
        return None

    total_ms, ui_ms, draw_ms, rt_ms, gpu_ms = [], [], [], [], []
    vsync_intervals, display_intervals = [], []
    prev_vsync = None
    prev_present = None

    for r in rows:
        intended = int(r[idx["IntendedVsync"]])
        vsync = int(r[idx["Vsync"]])
        anim = int(r[idx["AnimationStart"]])
        draw = int(r[idx["DrawStart"]])
        sync = int(r[idx["SyncStart"]])
        issue = int(r[idx["IssueDrawCommandsStart"]])
        swap = int(r[idx["SwapBuffers"]])
        completed = int(r[idx["FrameCompleted"]])
        gpu_comp = int(r[idx["GpuCompleted"]])
        present = int(r[idx["DisplayPresentTime"]])

        total_ms.append((completed - intended) / 1e6)
        ui_ms.append((sync - anim) / 1e6)
        draw_ms.append((sync - draw) / 1e6)
        rt_ms.append((swap - sync) / 1e6)
        gpu_ms.append((gpu_comp - issue) / 1e6)

        if prev_vsync is not None:
            dt_ms = (vsync - prev_vsync) / 1e6
            if 1.0 < dt_ms < 150.0:
                vsync_intervals.append(dt_ms)
        prev_vsync = vsync

        if present > 0:
            if prev_present is not None:
                dt_ms = (present - prev_present) / 1e6
                if 1.0 < dt_ms < 150.0:
                    display_intervals.append(dt_ms)
            prev_present = present

    avg_fps = (
        1000.0 / (sum(display_intervals) / len(display_intervals))
        if display_intervals
        else 0.0
    )
    vsync_hz = (
        1000.0 / pct(vsync_intervals, 50)
        if vsync_intervals
        else 0.0
    )
    n = len(rows)
    return {
        "sample_frames": float(n),
        "vsync_hz": vsync_hz,
        "avg_fps": avg_fps,
        "total_p50": pct(total_ms, 50),
        "total_p90": pct(total_ms, 90),
        "total_p95": pct(total_ms, 95),
        "total_max": max(total_ms),
        "ui_p50": pct(ui_ms, 50),
        "ui_p90": pct(ui_ms, 90),
        "ui_p95": pct(ui_ms, 95),
        "ui_max": max(ui_ms),
        "draw_p50": pct(draw_ms, 50),
        "draw_p90": pct(draw_ms, 90),
        "draw_max": max(draw_ms),
        "rt_p50": pct(rt_ms, 50),
        "rt_p90": pct(rt_ms, 90),
        "rt_max": max(rt_ms),
        "gpu_p50": pct(gpu_ms, 50),
        "gpu_p90": pct(gpu_ms, 90),
        "gpu_max": max(gpu_ms),
        "ui_over_8": sum(1 for x in ui_ms if x > 8.33) * 100.0 / n,
        "ui_over_16": sum(1 for x in ui_ms if x > 16.67) * 100.0 / n,
        "rt_over_8": sum(1 for x in rt_ms if x > 8.33) * 100.0 / n,
    }


def main() -> int:
    parser = argparse.ArgumentParser(description="BiliPai 正式版交互式手动性能测试脚本")
    parser.add_argument("--device", help="ADB 设备序列号（默认自动选择真机）")
    parser.add_argument("--pkg", default="com.android.purebilibili", help="目标包名")
    parser.add_argument("--save-dir", default="", help="可选：保存原始 gfxinfo/meminfo 到目录")
    args = parser.parse_args()

    try:
        device = pick_device(args.device)
    except Exception as e:
        print(f"[错误] {e}", file=sys.stderr)
        return 1

    pid = run_adb(device, "shell", "pidof", args.pkg, check=False).strip()
    if not pid:
        print(f"[提示] 未检测到 {args.pkg} 运行中，请先在手机上打开应用再运行本脚本。")
        return 1

    dexopt = run_adb(device, "shell", f"dumpsys package {args.pkg} | grep -E 'status='", check=False).strip()
    print(f"已连接设备: {device} | 目标: {args.pkg} (pid={pid})")
    if dexopt:
        print(f"编译状态: {dexopt}")
    print("-" * 60)

    round_no = 1
    while True:
        label = input(f"\n[第 {round_no} 轮] 输入测试场景名称（如：上下滑动 / 点击卡片，直接回车开始，输入 q 退出）: ").strip()
        if label.lower() == "q":
            break
        if not label:
            label = f"测试轮次-{round_no}"

        mem_before = run_adb(device, "shell", "dumpsys", "meminfo", args.pkg, check=False)
        pss_before = get_pss_mb(mem_before)
        run_adb(device, "shell", "dumpsys", "gfxinfo", args.pkg, "reset", check=False)

        t0 = time.time()
        print(">>> 计数已清零！现在请在手机上手动操作（采样期间脚本不会执行任何 adb 干扰）...")
        input(">>> 操作完成后，按【回车键】采集并生成报告...")
        elapsed = time.time() - t0

        gfx_text = run_adb(device, "shell", "dumpsys", "gfxinfo", args.pkg, "framestats", check=False)
        mem_after = run_adb(device, "shell", "dumpsys", "meminfo", args.pkg, check=False)
        pss_after = get_pss_mb(mem_after)

        summary = parse_gfx_summary(gfx_text)
        detail = parse_profiledata(gfx_text)

        print("\n" + "=" * 60)
        print(f"场景: {label} | 时长: {elapsed:.1f}s")
        print("-" * 60)
        print(
            f"总帧数: {summary.get('total_frames', '-')} | "
            f"Jank(新): {summary.get('janky_new', '-')} | "
            f"Missed Vsync: {summary.get('missed_vsync', '-')} | "
            f"Slow UI: {summary.get('slow_ui', '-')} | "
            f"Slow Draw: {summary.get('slow_draw', '-')}"
        )
        print(
            f"系统直方图帧耗时: P50={summary.get('p50', '-')} | "
            f"P90={summary.get('p90', '-')} | "
            f"P95={summary.get('p95', '-')} | "
            f"P99={summary.get('p99', '-')}"
        )
        print(
            f"系统 GPU 直方图:   P50={summary.get('gpu_p50', '-')} | "
            f"P90={summary.get('gpu_p90', '-')} | "
            f"P95={summary.get('gpu_p95', '-')} | "
            f"P99={summary.get('gpu_p99', '-')}"
        )
        if pss_before is not None and pss_after is not None:
            print(f"内存 (TOTAL PSS):  {pss_before:.1f} MB -> {pss_after:.1f} MB (变化 {pss_after - pss_before:+.1f} MB)")

        if detail:
            print("-" * 60)
            print(
                f"近 {int(detail['sample_frames'])} 帧精细拆分 "
                f"(Vsync≈{detail['vsync_hz']:.1f} Hz, 实测呈递≈{detail['avg_fps']:.1f} FPS):"
            )
            print(f"  总耗时(Completed-Intended): P50={detail['total_p50']:.2f}ms  P90={detail['total_p90']:.2f}ms  P95={detail['total_p95']:.2f}ms  Max={detail['total_max']:.2f}ms")
            print(f"  UI线程(组合/测量/布局/Draw): P50={detail['ui_p50']:.2f}ms  P90={detail['ui_p90']:.2f}ms  P95={detail['ui_p95']:.2f}ms  Max={detail['ui_max']:.2f}ms")
            print(f"  └─ Draw记录阶段:            P50={detail['draw_p50']:.2f}ms  P90={detail['draw_p90']:.2f}ms  Max={detail['draw_max']:.2f}ms")
            print(f"  RenderThread:               P50={detail['rt_p50']:.2f}ms  P90={detail['rt_p90']:.2f}ms  Max={detail['rt_max']:.2f}ms")
            print(f"  GPU执行:                    P50={detail['gpu_p50']:.2f}ms  P90={detail['gpu_p90']:.2f}ms  Max={detail['gpu_max']:.2f}ms")
            print(
                f"  超预算占比: UI>8.33ms={detail['ui_over_8']:.1f}% | "
                f"UI>16.67ms={detail['ui_over_16']:.1f}% | "
                f"RT>8.33ms={detail['rt_over_8']:.1f}%"
            )
        else:
            print("  (本次操作期间未产生新的 PROFILEDATA 帧数据)")
        print("=" * 60)

        if args.save_dir:
            save_path = Path(args.save_dir)
            save_path.mkdir(parents=True, exist_ok=True)
            stamp = dt.datetime.now().strftime("%Y%m%d-%H%M%S")
            safe_label = re.sub(r"[^0-9A-Za-z_\-\u4e00-\u9fff]+", "_", label)
            raw_file = save_path / f"manual-{stamp}-{safe_label}.gfx.txt"
            raw_file.write_text(gfx_text, encoding="utf-8")
            print(f"原始数据已保存: {raw_file}")

        round_no += 1

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
