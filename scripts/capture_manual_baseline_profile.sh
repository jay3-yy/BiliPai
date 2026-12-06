#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
PKG="com.android.purebilibili"
OUT_DIR="$ROOT_DIR/app/src/main/generated/baselineProfiles"
MODE="${1:-baseline}"

print_profile_report() {
  local target_file="$1"
  local target_mode="$2"
  if [[ ! -f "$target_file" ]]; then
    echo "Missing: $target_file"
    return 0
  fi
  python3 - "$target_file" "$target_mode" <<'PY'
import sys
from pathlib import Path

path = Path(sys.argv[1])
mode = sys.argv[2]
lines = [l for l in path.read_text(encoding="utf-8", errors="ignore").splitlines() if l.strip()]
total = len(lines)
print(f"--- Profile Health Report ({mode}): {total} rules ({path.name}) ---")

if mode == "startup" and total > 30000:
    print("  [WARN] Startup Profile > 30,000 rules: may bloat Primary DEX. Keep startup capture strictly to cold-start -> home first frame.")

noise_checks = [
    ("firebase", "Lcom/google/firebase/"),
    ("gms", "Lcom/google/android/gms/"),
    ("datatransport", "Lcom/google/android/datatransport/"),
    ("compose_tracing", "Landroidx/compose/runtime/tracing/"),
    ("tracing", "Landroidx/tracing/"),
]
leaked = [(k, sum(1 for l in lines if pat in l)) for k, pat in noise_checks]
leaked = [(k, c) for k, c in leaked if c > 0]
if leaked:
    print("  [WARN] Noise rules detected:", ", ".join(f"{k}={c}" for k, c in leaked))
else:
    print("  [OK] Zero Firebase/GMS/Tracing noise rules.")

if mode == "baseline":
    journeys = [
        ("home", "Lcom/android/purebilibili/feature/home/"),
        ("video", "Lcom/android/purebilibili/feature/video/"),
        ("dynamic", "Lcom/android/purebilibili/feature/dynamic/"),
        ("search", "Lcom/android/purebilibili/feature/search/"),
        ("live", "Lcom/android/purebilibili/feature/live/"),
        ("space", "Lcom/android/purebilibili/feature/space/"),
        ("bangumi", "Lcom/android/purebilibili/feature/bangumi/"),
        ("list", "Lcom/android/purebilibili/feature/list/"),
        ("settings", "Lcom/android/purebilibili/feature/settings/"),
        ("audio", "Lcom/android/purebilibili/feature/audio/"),
        ("media3", "Landroidx/media3/"),
        ("coil3", "Lcoil3/"),
    ]
    missing = []
    summary = []
    for name, pat in journeys:
        cnt = sum(1 for l in lines if pat in l)
        summary.append(f"{name}={cnt}")
        if name in {"home", "video", "dynamic", "search", "live", "space", "bangumi", "list", "settings"} and cnt < 100:
            missing.append(f"{name}({cnt})")
    print("  Coverage:", ", ".join(summary))
    if missing:
        print("  [WARN] Low/missing baseline journeys (<100 rules):", ", ".join(missing))
        print("         Tip: open live room + chat, UP space, bangumi detail, and scroll comments before capturing baseline.")
    else:
        print("  [OK] All core user journeys covered.")
PY
}

case "$MODE" in
  startup)
    OUT_FILE="$OUT_DIR/startup-prof.txt"
    ;;
  baseline)
    OUT_FILE="$OUT_DIR/baseline-prof.txt"
    ;;
  check)
    print_profile_report "$OUT_DIR/startup-prof.txt" "startup"
    print_profile_report "$OUT_DIR/baseline-prof.txt" "baseline"
    exit 0
    ;;
  reset)
    adb shell cmd package compile --reset "$PKG"
    adb shell am force-stop "$PKG"
    echo "Reset ART profile & compilation state for $PKG."
    echo "Recommended capture workflow (use Release/non-debuggable APK without runtime-tracing):"
    echo "  1. Startup: launch app -> wait for home first frame -> do NOT navigate -> run '$0 startup'"
    echo "  2. Baseline: browse home, video detail + comments, dynamic, search, live room + chat, UP space, bangumi, history/favorite, settings -> run '$0 baseline'"
    exit 0
    ;;
  *)
    echo "Usage: $0 [reset|startup|baseline|check]" >&2
    exit 1
    ;;
esac

mkdir -p "$OUT_DIR"

echo "Flushing ART profile for $PKG..."
adb shell cmd package dump-profiles "$PKG" >/dev/null 2>&1 || true
adb shell killall -s SIGUSR1 "$PKG" >/dev/null 2>&1 || true
sleep 2

adb root >/dev/null 2>&1 || true
sleep 1

APK_PATH="$(adb shell pm path "$PKG" | head -n 1 | cut -d: -f2 | tr -d '\r')"
if [[ -z "$APK_PATH" ]]; then
  echo "Error: $PKG is not installed on the connected device." >&2
  exit 1
fi

PROF_PATH="/data/misc/profiles/cur/0/$PKG/primary.prof"
PROF_SIZE="$(adb shell "stat -c %s '$PROF_PATH' 2>/dev/null || echo 0" | tr -d '\r')"
if [[ "$PROF_SIZE" -le 0 ]]; then
  echo "Error: $PROF_PATH is empty (size=$PROF_SIZE). Interact with the app for ~10s and retry." >&2
  exit 1
fi

TMP_FILE="$(mktemp)"
trap 'rm -f "$TMP_FILE"' EXIT

# 剥离 profman 附带的 inline-cache 尾缀（+]...）并剔除数组描述符行（[L...;），输出标准 HRF。
# 统一剔除 Firebase/GMS/DataTransport/Compose runtime-tracing/AndroidX tracing 等非热路径噪音；
# startup 模式额外剔除 ProfileInstallerInitializer，集中保护 Primary DEX 局部性。
FILTER_AWK='NF > 0 && $0 !~ /^[HSP]*\[/ && $0 !~ /Lcom\/google\/(firebase|android\/(gms|datatransport))\// && $0 !~ /Landroidx\/(compose\/runtime\/tracing|tracing)\//'
if [[ "$MODE" == "startup" ]]; then
  FILTER_AWK="$FILTER_AWK"' && $0 !~ /Landroidx\/profileinstaller\/ProfileInstallerInitializer/'
fi

adb shell profman \
  --dump-classes-and-methods \
  --profile-file="$PROF_PATH" \
  --apk="$APK_PATH" \
  | tr -d '\r' \
  | sed -E 's/\+\].*$//' \
  | awk "$FILTER_AWK" \
  | sort -u > "$TMP_FILE"

LINE_COUNT="$(wc -l < "$TMP_FILE" | tr -d ' ')"
if [[ "$LINE_COUNT" -le 0 ]]; then
  echo "Error: profman produced 0 rules." >&2
  exit 1
fi

mv "$TMP_FILE" "$OUT_FILE"
chmod 644 "$OUT_FILE"
echo "Saved $LINE_COUNT HRF rules ($MODE) -> $OUT_FILE"
print_profile_report "$OUT_FILE" "$MODE"
