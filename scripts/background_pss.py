"""Read BiliPai process PSS over adb. No app launch, UI actions or forced GC."""
import argparse
import json
import re
import subprocess
import time

PACKAGE = "com.android.purebilibili"


def processes(output, package):
    result = {}
    for line in output.splitlines():
        fields = line.split()
        if len(fields) != 2 or not fields[0].isdigit():
            continue
        pid, name = fields
        if name == package or name.startswith(package + ":"):
            result[pid] = name
    return result


def read_pss(output):
    matches = re.findall(r"TOTAL PSS:\s*([0-9][0-9,]*)\b", output)
    if len(matches) != 1:
        raise ValueError("Missing or ambiguous TOTAL PSS")
    value = int(matches[0].replace(",", ""))
    if value <= 0:
        raise ValueError("Invalid TOTAL PSS")
    return value


def snapshot(shell, package):
    def current():
        return processes(shell("ps", "-A", "-o", "PID,NAME"), package)

    before = current()
    if not before:
        raise ValueError("No matching processes")
    rows = []
    for pid, name in before.items():
        info = shell("dumpsys", "meminfo", "--local", pid)
        if not re.search(r"MEMINFO in pid " + pid + r" \[" + re.escape(name) + r"\]", info):
            raise ValueError("Unexpected process identity for PID " + pid)
        rows.append(dict(pid=pid, name=name, pss_kib=read_pss(info)))
    if before != current():
        raise ValueError("Process set changed during sample")
    return {"processes": rows, "total_pss_kib": sum(row["pss_kib"] for row in rows)}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--serial")
    parser.add_argument("--package", default=PACKAGE)
    parser.add_argument("--scenario", required=True)
    parser.add_argument("--at", nargs="+", type=int, default=[0, 3, 10, 30, 130])
    args = parser.parse_args()
    if args.at != sorted(set(args.at)) or args.at[0] < 0:
        parser.error("--at requires increasing non-negative seconds")
    adb = ["adb"] + (["-s", args.serial] if args.serial else [])

    def shell(*cmd):
        return subprocess.check_output(adb + ["shell", *cmd], text=True, timeout=8)

    start = time.monotonic()
    incomplete = False
    for offset in args.at:
        time.sleep(max(0, start + offset - time.monotonic()))
        actual = time.monotonic() - start
        row = dict(scenario=args.scenario, target_s=offset, started_s=round(actual, 3))
        try:
            row.update(snapshot(shell, args.package))
        except (OSError, ValueError, subprocess.SubprocessError) as exc:
            incomplete = True
            row["error"] = str(exc)
        row["ended_s"] = round(time.monotonic() - start, 3)
        print(json.dumps(row, ensure_ascii=False), flush=True)
    return int(incomplete)


if __name__ == "__main__":
    raise SystemExit(main())
