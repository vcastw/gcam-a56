#!/usr/bin/env bash
# Rebuild, from your own local APK, the key lists used in our research.
# Usage: scripts/extract_keys.sh /absolute/path/MGC_9.6.080_V42_scan3d.apk
set -euo pipefail
APK="${1:?give the APK path}"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
OUT="$ROOT/evidence"; EXT="$ROOT/extract"
mkdir -p "$OUT" "$EXT"

EXPECTED=ca3dd15576431c9272eba93af309f3a640a14c4188c9a5a313e448a2d7c27c4f
ACTUAL=$(sha256sum "$APK" | cut -d' ' -f1)
[ "$ACTUAL" = "$EXPECTED" ] || echo "WARNING: SHA-256 is different from the version we studied ($ACTUAL)" >&2

python3 -I - "$APK" "$EXT" <<'PY'
import sys, zipfile
apk, dst = sys.argv[1:]
z = zipfile.ZipFile(apk)
for n in z.namelist():
    if n.endswith(".dex"):
        z.extract(n, dst)
PY

python3 -I "$ROOT/scripts/dex_strings.py" "$OUT/dex_strings.txt" "$EXT"/classes*.dex
grep -E '^(pref_|lib_)' "$OUT/dex_strings.txt" | sort > "$OUT/pref_keys.txt"
echo "pref_/lib_ keys: $(wc -l < "$OUT/pref_keys.txt") -> $OUT/pref_keys.txt"
