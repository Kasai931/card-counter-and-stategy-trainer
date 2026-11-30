#!/usr/bin/env bash
# Regenerate the desktop installer icons from the store icon. macOS only (sips, iconutil).
#   desktop/icons/CountingEdge.icns  macOS app and .dmg
#   desktop/icons/CountingEdge.ico   Windows .msi, shortcuts and window
#   desktop/src/main/resources/icon.png  window and taskbar icon at runtime
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SRC="$REPO_ROOT/fastlane/metadata/android/en-US/images/icon.png"
OUT="$REPO_ROOT/desktop/icons"
WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT
mkdir -p "$OUT" "$REPO_ROOT/desktop/src/main/resources"

# The source is 512x512, so the iconset stops at 512 (no 1024 @2x size).
ICONSET="$WORK/CountingEdge.iconset"
mkdir "$ICONSET"
for size in 16 32 128 256 512; do
  sips -z $size $size "$SRC" --out "$ICONSET/icon_${size}x${size}.png" >/dev/null
  double=$((size * 2))
  if (( double <= 512 )); then
    sips -z $double $double "$SRC" --out "$ICONSET/icon_${size}x${size}@2x.png" >/dev/null
  fi
done
iconutil -c icns "$ICONSET" -o "$OUT/CountingEdge.icns"

ICO_SIZES=(16 24 32 48 64 128 256)
for size in "${ICO_SIZES[@]}"; do
  sips -z $size $size "$SRC" --out "$WORK/ico_$size.png" >/dev/null
done
# An .ico is a small directory header followed by PNG images (Windows Vista and later).
python3 -I - "$OUT/CountingEdge.ico" "${ICO_SIZES[@]/#/$WORK/ico_}" <<'PY'
import struct, sys
out, pngs = sys.argv[1], [p + ".png" for p in sys.argv[2:]]
images = [open(p, "rb").read() for p in pngs]
offset = 6 + 16 * len(images)
header = struct.pack("<HHH", 0, 1, len(images))
entries = b""
for path, data in zip(pngs, images):
    width, height = struct.unpack(">II", data[16:24])
    entries += struct.pack("<BBBBHHII", width % 256, height % 256, 0, 0, 1, 32, len(data), offset)
    offset += len(data)
open(out, "wb").write(header + entries + b"".join(images))
PY

sips -z 256 256 "$SRC" --out "$REPO_ROOT/desktop/src/main/resources/icon.png" >/dev/null
echo "Wrote $OUT/CountingEdge.icns, $OUT/CountingEdge.ico and desktop/src/main/resources/icon.png"
