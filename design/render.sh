#!/usr/bin/env bash
# Re-render design shots and rebuild the live board in design/board/.
#   design/render.sh            all screens
#   design/render.sh settings   only tests whose name contains "settings"
#   design/render.sh -m "note"  attach a change note to this round
set -euo pipefail
cd "$(dirname "$0")/.."
note=""; filter=""
while [ $# -gt 0 ]; do case "$1" in -m) note="$2"; shift 2;; *) filter="$1"; shift;; esac; done
board=design/board; mkdir -p "$board/shots" "$board/prev"
# Keep the previous round for before/after.
cp -f "$board"/shots/*.webp "$board/prev/" 2>/dev/null || true
t0=$(date +%s)
touch design/.render-start
./gradlew -q --console=plain :app:testDebugUnitTest --rerun ${DESIGN_BACKUP:+-Ddesign.backup=$DESIGN_BACKUP} ${DESIGN_ICONPACK:+-Ddesign.iconpack=$DESIGN_ICONPACK} --tests "*design.*Shots*${filter:+${filter}*}" \
  -Pdesign -Pkotlin.incremental=true   2>&1 | grep -vE 'Picked up|^w: |^\s*$' || true
# A build that renders nothing (a compile error) is not a round.
if [ -z "$(find design/shots -name '*.png' -newer design/.render-start)" ]; then
  echo "Nothing rendered: see the errors above." >&2; exit 1
fi
python3 - "$board" "$note" "$(( $(date +%s) - t0 ))" "$(git rev-parse --short HEAD)" "$(git status --porcelain app/src/main | wc -l)" <<'PY'
import sys, json, os, glob, time
from PIL import Image
board, note, secs, rev, dirty = sys.argv[1:]
man_p = os.path.join(board, "manifest.json")
man = json.load(open(man_p)) if os.path.exists(man_p) else {"round": 0, "log": []}
shots = {}
for f in sorted(glob.glob("design/shots/*.png")):
    name = os.path.basename(f)[:-4]
    out = os.path.join(board, "shots", name + ".webp")
    if not os.path.exists(out) or os.path.getmtime(f) > os.path.getmtime(out):
        Image.open(f).convert("RGB").save(out, "WEBP", quality=88, method=5)
    screen, mode = name.rsplit("-", 1)
    shots.setdefault(screen, {})[mode] = {"v": int(os.path.getmtime(out)),
        "prev": os.path.exists(os.path.join(board, "prev", name + ".webp"))}
man["round"] += 1
man.update(shots=shots, at=int(time.time()), secs=int(secs), rev=rev + ("+edits" if dirty != "0" else ""))
man["log"] = ([{"round": man["round"], "at": man["at"], "note": note or "Re-render", "rev": man["rev"]}] + man["log"])[:30]
json.dump(man, open(man_p, "w"), indent=1)
print(f"round {man['round']}: {sum(len(v) for v in shots.values())} shots in {secs}s")
PY
