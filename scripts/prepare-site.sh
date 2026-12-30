#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
commit=191e89994121edba74a747f7ba8bc31ded2e1ec4
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
git init -q "$tmp/upstream"
git -C "$tmp/upstream" remote add origin https://github.com/ArabPixel/WebKitty.git
git -C "$tmp/upstream" fetch --depth=1 origin "$commit"
git -C "$tmp/upstream" checkout --detach FETCH_HEAD
test "$(git -C "$tmp/upstream" rev-parse HEAD)" = "$commit"
assets=app/src/main/assets
mkdir -p "$assets"
rm -rf "$assets/site"
mkdir "$assets/site"
git -C "$tmp/upstream" archive HEAD index.html cache.html exploit.html includes src LICENSE README.md | tar -x -C "$assets/site"
python3 - <<'PY'
from pathlib import Path
root = Path("app/src/main/assets/site")
p = root / "includes/js/checkFw.js"
s = p.read_text()
old = "if (isLocalServer && !devMode) {"
new = 'if (isLocalServer && !devMode && user.platform !== "Android") {'
assert s.count(old) == 1
p.write_text(s.replace(old, new))
with (root.parent / "site-index.tsv").open("w") as out:
    for p in sorted(root.rglob("*")):
        if p.is_file():
            out.write(f"{p.stat().st_size}\t{p.relative_to(root).as_posix()}\n")
PY
