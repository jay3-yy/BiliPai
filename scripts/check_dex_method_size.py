#!/usr/bin/env python3
"""Check Release R8 DEX method instruction counts against ART huge-method thresholds.

ART's dex2oat skips AOT compilation for methods exceeding `huge-method-max-instructions`
(default 10,000 Dalvik 16-bit code units), and 16,384 code units hits compiler limits.
This script inspects `minifyReleaseWithR8/classes*.dex` (with `mapping.txt`
deobfuscation) and enforces a ratchet baseline:

- Any app-owned method MUST stay strictly below `--max-insns` (10,000), even if baselined
  (tolerance never allows crossing the ART AOT ceiling).
- Any app-owned method in the baseline (between `--warn-insns` and `--max-insns`) may only
  shrink (within `--tolerance` jitter, capped strictly below `--max-insns`).
- `--update-baseline` refuses to record any method >= `--max-insns`.
- Once a baselined method shrinks below `--warn-insns`, the script reports that it can
  be removed from the baseline.
"""

from __future__ import annotations

import argparse
import glob
import json
import os
import re
import struct
import sys
from collections import Counter
from dataclasses import dataclass
from pathlib import Path
from typing import Dict, List, Optional, Set, Tuple

APP_PACKAGE_PREFIXES = ("com.android.purebilibili.", "com.android.bilipai.tv.")


def match_app_prefix(name: str):
    """Longest matching app-owned package prefix (phone or TV app)."""
    for prefix in sorted(APP_PACKAGE_PREFIXES, key=len, reverse=True):
        if name.startswith(prefix):
            return prefix
    return None


@dataclass(frozen=True)
class DexMethod:
    insns_size: int
    registers_size: int
    obf_class: str
    obf_method: str
    dex_file: str
    canonical_name: str
    display_name: str
    is_app_owned: bool


def read_uleb128(data: bytes, pos: int) -> Tuple[int, int]:
    result = 0
    shift = 0
    while True:
        b = data[pos]
        pos += 1
        result |= (b & 0x7F) << shift
        if (b & 0x80) == 0:
            break
        shift += 7
    return result, pos


def parse_dex_large_methods(path: str, min_insns: int) -> List[Tuple[int, int, str, str, str]]:
    with open(path, "rb") as f:
        data = f.read()
    if not data[:4] == b"dex\n":
        return []

    _, string_ids_off = struct.unpack_from("<II", data, 56)
    _, type_ids_off = struct.unpack_from("<II", data, 64)
    _, method_ids_off = struct.unpack_from("<II", data, 88)
    class_defs_size, class_defs_off = struct.unpack_from("<II", data, 96)

    string_cache: Dict[int, str] = {}

    def get_string(idx: int) -> str:
        cached = string_cache.get(idx)
        if cached is not None:
            return cached
        off = struct.unpack_from("<I", data, string_ids_off + idx * 4)[0]
        _, p = read_uleb128(data, off)
        end = data.index(0, p)
        s = data[p:end].decode("utf-8", errors="replace")
        string_cache[idx] = s
        return s

    def get_type(idx: int) -> str:
        s_idx = struct.unpack_from("<I", data, type_ids_off + idx * 4)[0]
        return get_string(s_idx)

    results: List[Tuple[int, int, str, str, str]] = []
    dex_name = os.path.basename(path)

    for i in range(class_defs_size):
        base = class_defs_off + i * 32
        class_data_off = struct.unpack_from("<I", data, base + 24)[0]
        if class_data_off == 0:
            continue
        p = class_data_off
        sf, p = read_uleb128(data, p)
        inf, p = read_uleb128(data, p)
        dm, p = read_uleb128(data, p)
        vm, p = read_uleb128(data, p)

        for _ in range(sf + inf):
            _, p = read_uleb128(data, p)
            _, p = read_uleb128(data, p)

        for count in (dm, vm):
            method_idx = 0
            for _ in range(count):
                diff, p = read_uleb128(data, p)
                method_idx += diff
                _, p = read_uleb128(data, p)  # access_flags
                code_off, p = read_uleb128(data, p)
                if code_off != 0:
                    regs, _, _, _, _, insns_size = struct.unpack_from("<HHHHII", data, code_off)
                    if insns_size >= min_insns:
                        c_idx, _, name_idx = struct.unpack_from(
                            "<HHI", data, method_ids_off + method_idx * 8
                        )
                        cls = get_type(c_idx)
                        dot_cls = cls[1:-1].replace("/", ".") if cls.startswith("L") and cls.endswith(";") else cls
                        name = get_string(name_idx)
                        results.append((insns_size, regs, dot_cls, name, dex_name))
    return results


def deobfuscate_targets(
    mapping_path: Optional[str],
    targets: Set[Tuple[str, str]],
) -> Tuple[Dict[Tuple[str, str], Counter], Dict[Tuple[str, str], Counter], Dict[str, str]]:
    """Return (outermost_frame_counts, app_frame_counts, obf_to_orig_class)."""
    outermost: Dict[Tuple[str, str], Counter] = {}
    app_frames: Dict[Tuple[str, str], Counter] = {}
    cls_map: Dict[str, str] = {}

    if not mapping_path or not os.path.exists(mapping_path):
        return outermost, app_frames, cls_map

    target_classes = {c for c, _ in targets}
    cur_orig_cls: Optional[str] = None
    cur_obf_cls: Optional[str] = None
    last_group: Optional[Tuple[str, str, str, str]] = None

    def flush_group() -> None:
        nonlocal last_group
        if last_group is not None:
            oc, om, _, entry = last_group
            outermost.setdefault((oc, om), Counter())[entry] += 1
            last_group = None

    with open(mapping_path, "r", encoding="utf-8", errors="ignore") as f:
        for line in f:
            if not line.startswith(" "):
                flush_group()
                if " -> " in line and line.rstrip().endswith(":"):
                    orig, obf = line.rstrip()[:-1].split(" -> ", 1)
                    if obf in target_classes:
                        cur_orig_cls = orig
                        cur_obf_cls = obf
                        cls_map[obf] = orig
                    else:
                        cur_orig_cls = None
                        cur_obf_cls = None
            elif cur_obf_cls and line.startswith("    ") and " -> " in line and "(" in line:
                s = line.strip()
                if s.startswith("#"):
                    continue
                left, obf_m = s.rsplit(" -> ", 1)
                key = (cur_obf_cls, obf_m)
                if key not in targets:
                    flush_group()
                    continue

                m = re.match(r"^(\d+:\d+):(.+)$", left)
                obf_range = m.group(1) if m else ""
                rest = m.group(2) if m else left
                before_paren = rest.split("(", 1)[0]
                orig_method = before_paren.split(" ")[-1]
                if "." not in orig_method and cur_orig_cls:
                    orig_method = f"{cur_orig_cls}.{orig_method}"

                if match_app_prefix(orig_method) is not None:
                    app_frames.setdefault(key, Counter())[orig_method] += 1

                if (
                    last_group is not None
                    and last_group[0] == cur_obf_cls
                    and last_group[1] == obf_m
                    and last_group[2] == obf_range
                ):
                    last_group = (cur_obf_cls, obf_m, obf_range, orig_method)
                else:
                    flush_group()
                    last_group = (cur_obf_cls, obf_m, obf_range, orig_method)
    flush_group()
    return outermost, app_frames, cls_map


def normalize_method_key(outermost_name: str, app_counter: Counter) -> Tuple[str, str, bool]:
    """Produce a stable canonical name resilient to R8 horizontal class merging."""
    # If outermost already has app package prefix, use it directly.
    prefix = match_app_prefix(outermost_name)
    if prefix is not None:
        short = outermost_name[len(prefix):]
        # Strip Compose hash suffix like -iQbnorg / -h8g0kxA / -Ke9iBy8 for stability across refactors
        canonical = re.sub(r"-[A-Za-z0-9_]{7}\b", "", short)
        return canonical, outermost_name, True

    # If R8 horizontally merged an app-owned top-level Kt method into a 3P class
    # (e.g. zzrx1.VideoPlayerSectionContent or ConnectivityCheckerKt.AppNavigation$lambda$92),
    # app_counter will contain com.android.purebilibili.* frames.
    if app_counter:
        method_part = outermost_name.rsplit(".", 1)[-1]
        # Try to find an app_counter entry whose simple method name matches method_part
        for full_name, _ in app_counter.most_common():
            if full_name.rsplit(".", 1)[-1] == method_part:
                full_prefix = match_app_prefix(full_name)
                short = full_name[len(full_prefix):] if full_prefix else full_name
                canonical = re.sub(r"-[A-Za-z0-9_]{7}\b", "", short)
                return canonical, full_name, True
        # Otherwise use the merged simple method name (stripping unstable R8 merged host class)
        canonical = re.sub(r"-[A-Za-z0-9_]{7}\b", "", method_part)
        # Disambiguate lambdas by stripping numeric lambda index only if needed; keep full method_part
        return canonical, outermost_name, True

    # No app frames at all -> third-party library method
    return outermost_name, outermost_name, False


def collect_methods(dex_dir: str, mapping_path: Optional[str], min_insns: int) -> List[DexMethod]:
    dex_files = sorted(glob.glob(os.path.join(dex_dir, "classes*.dex")))
    if not dex_files:
        raise FileNotFoundError(f"No classes*.dex found in {dex_dir}")

    raw: List[Tuple[int, int, str, str, str]] = []
    for p in dex_files:
        raw.extend(parse_dex_large_methods(p, min_insns))

    targets = {(r[2], r[3]) for r in raw}
    outermost, app_frames, cls_map = deobfuscate_targets(mapping_path, targets)

    methods: List[DexMethod] = []
    for insns, regs, obf_cls, obf_m, dex_file in raw:
        key = (obf_cls, obf_m)
        outer_counter = outermost.get(key)
        if outer_counter:
            top_outer = outer_counter.most_common(1)[0][0]
        else:
            orig_cls = cls_map.get(obf_cls, obf_cls)
            top_outer = f"{orig_cls}.{obf_m}"

        canonical, display, is_app = normalize_method_key(top_outer, app_frames.get(key, Counter()))
        methods.append(
            DexMethod(
                insns_size=insns,
                registers_size=regs,
                obf_class=obf_cls,
                obf_method=obf_m,
                dex_file=dex_file,
                canonical_name=canonical,
                display_name=display,
                is_app_owned=is_app,
            )
        )
    methods.sort(key=lambda m: (-m.insns_size, m.canonical_name))
    return methods


def write_summary_md(path: str, app_methods: List[DexMethod], max_insns: int, warn_insns: int) -> None:
    lines = [
        "### Release DEX Method Size Report",
        "",
        f"- Hard ceiling (ART `huge-method-max-instructions`): **{max_insns:,}** code units",
        f"- Warning threshold: **{warn_insns:,}** code units",
        f"- App methods >= 16,384: **{sum(1 for m in app_methods if m.insns_size >= 16384)}**",
        f"- App methods >= {max_insns:,}: **{sum(1 for m in app_methods if m.insns_size >= max_insns)}**",
        f"- App methods >= {warn_insns:,}: **{sum(1 for m in app_methods if m.insns_size >= warn_insns)}**",
        "",
        "| # | Insns | Regs | Method | DEX |",
        "| ---: | ---: | ---: | :--- | :--- |",
    ]
    for idx, m in enumerate(app_methods[:20], 1):
        lines.append(
            f"| {idx} | {m.insns_size:,} | {m.registers_size} | `{m.canonical_name}` | `{m.dex_file}` |"
        )
    lines.append("")
    Path(path).parent.mkdir(parents=True, exist_ok=True)
    with open(path, "a", encoding="utf-8") as f:
        f.write("\n".join(lines) + "\n")


def main() -> int:
    parser = argparse.ArgumentParser(description="Check Release R8 DEX method instruction ceilings.")
    parser.add_argument(
        "--dex-dir",
        default="app/build/intermediates/dex/release/minifyReleaseWithR8",
        help="Directory containing Release R8 classes*.dex files.",
    )
    parser.add_argument(
        "--mapping",
        default=None,
        help="Path to R8 mapping.txt for deobfuscation (defaults to newest of intermediates/outputs mapping).",
    )
    parser.add_argument(
        "--baseline",
        default="scripts/dex_method_size_baseline.json",
        help="Path to ratchet baseline JSON file.",
    )
    parser.add_argument("--max-insns", type=int, default=10000, help="Hard ceiling for non-baselined app methods.")
    parser.add_argument("--warn-insns", type=int, default=8000, help="Warning / baseline tracking threshold.")
    parser.add_argument(
        "--tolerance",
        type=int,
        default=250,
        help="Allowed code-unit jitter above baseline entry before failing.",
    )
    parser.add_argument(
        "--update-baseline",
        action="store_true",
        help="Write current app methods >= --warn-insns into the baseline file and exit 0.",
    )
    parser.add_argument(
        "--summary-md",
        default=None,
        help="Optional path to append a Markdown summary (e.g. $GITHUB_STEP_SUMMARY).",
    )
    args = parser.parse_args()

    mapping_path = args.mapping
    if mapping_path is None:
        candidates = [
            "app/build/intermediates/mapping/release/minifyReleaseWithR8/mapping.txt",
            "app/build/outputs/mapping/release/mapping.txt",
        ]
        existing = [p for p in candidates if os.path.exists(p)]
        mapping_path = max(existing, key=os.path.getmtime) if existing else candidates[0]

    methods = collect_methods(args.dex_dir, mapping_path, min_insns=min(5000, args.warn_insns))
    app_methods = [m for m in methods if m.is_app_owned]

    if args.summary_md:
        write_summary_md(args.summary_md, app_methods, args.max_insns, args.warn_insns)

    if args.update_baseline:
        over_ceiling = [m for m in app_methods if m.insns_size >= args.max_insns]
        if over_ceiling:
            print(
                f"Refusing to update baseline: {len(over_ceiling)} app method(s) >= hard ceiling {args.max_insns:,}:",
                file=sys.stderr,
            )
            for m in over_ceiling:
                print(f"  * {m.canonical_name}: {m.insns_size:,} insns", file=sys.stderr)
            return 1
        entries: Dict[str, int] = {}
        for m in app_methods:
            if m.insns_size >= args.warn_insns:
                prev = entries.get(m.canonical_name, 0)
                if m.insns_size > prev:
                    entries[m.canonical_name] = m.insns_size
        payload = {
            "schemaVersion": 1,
            "hardCeilingInsns": args.max_insns,
            "baselineTrackThresholdInsns": args.warn_insns,
            "methods": dict(sorted(entries.items(), key=lambda kv: (-kv[1], kv[0]))),
        }
        Path(args.baseline).write_text(json.dumps(payload, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
        print(f"Updated baseline {args.baseline} with {len(entries)} app methods >= {args.warn_insns} insns.")
        return 0

    baseline_methods: Dict[str, int] = {}
    if args.baseline and os.path.exists(args.baseline):
        data = json.loads(Path(args.baseline).read_text(encoding="utf-8"))
        baseline_methods = {str(k): int(v) for k, v in data.get("methods", {}).items()}

    failures: List[str] = []
    warnings: List[str] = []
    seen_canonical: Dict[str, int] = {}

    for name, limit in sorted(baseline_methods.items(), key=lambda kv: (-kv[1], kv[0])):
        if limit >= args.max_insns:
            failures.append(
                f"BASELINE VIOLATION: {name} baseline {limit:,} >= hard ceiling {args.max_insns:,}"
            )

    for m in app_methods:
        if m.insns_size > seen_canonical.get(m.canonical_name, 0):
            seen_canonical[m.canonical_name] = m.insns_size

    for name, insns in sorted(seen_canonical.items(), key=lambda kv: (-kv[1], kv[0])):
        if insns >= args.max_insns:
            failures.append(
                f"HARD CEILING EXCEEDED: {name} has {insns:,} insns (must stay strictly < {args.max_insns:,} for ART AOT)"
            )
            continue
        if name in baseline_methods:
            limit = baseline_methods[name]
            allowed = min(limit + args.tolerance, args.max_insns - 1)
            if insns > allowed:
                failures.append(
                    f"REGRESSION: {name} grew from baseline {limit:,} to {insns:,} insns (allowed <= {allowed:,})"
                )
        elif insns >= args.warn_insns:
            warnings.append(
                f"WARNING: {name} has {insns:,} insns (approaching {args.max_insns:,} ceiling)"
            )

    removable = [
        f"{name} (baseline {limit:,} -> now {seen_canonical.get(name, 0):,})"
        for name, limit in sorted(baseline_methods.items(), key=lambda kv: -kv[1])
        if seen_canonical.get(name, 0) < args.warn_insns
    ]

    print(
        f"DEX method size check: {len(app_methods)} app methods >= 5,000 insns | "
        f">= 16,384: {sum(1 for m in app_methods if m.insns_size >= 16384)} | "
        f">= {args.max_insns:,}: {sum(1 for m in app_methods if m.insns_size >= args.max_insns)}"
    )
    for w in warnings:
        print(f"  {w}")
    if removable:
        print("Baseline entries eligible for removal (now below tracking threshold):")
        for item in removable:
            print(f"  - {item}")

    if failures:
        print("DEX method size check FAILED:", file=sys.stderr)
        for fail in failures:
            print(f"  * {fail}", file=sys.stderr)
        return 1

    print("DEX method size check PASSED (no regressions or new methods >= hard ceiling).")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
