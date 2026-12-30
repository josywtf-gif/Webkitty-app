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
rm -rf "$assets/sites" "$assets/site" "$assets/site-index.tsv"
mkdir -p "$assets/sites/webkitty/content"
git -C "$tmp/upstream" archive HEAD index.html cache.html exploit.html includes src LICENSE README.md | tar -x -C "$assets/sites/webkitty/content"
python3 - <<'PY'
from pathlib import Path
root = Path("app/src/main/assets/sites/webkitty/content")
p = root / "includes/js/checkFw.js"
s = p.read_text()
old = "if (isLocalServer && !devMode) {"
new = 'if (isLocalServer && !devMode && user.platform !== "Android") {'
assert s.count(old) == 1
p.write_text(s.replace(old, new))
import re
import shutil
catalog = Path("sites/catalog.tsv")
destination = root.parent.parent
ids, ports = set(), set()
for line in catalog.read_text(encoding="utf-8").splitlines():
    if not line.strip():
        continue
    site_id, name, first = line.split("\t")
    first = int(first)
    assert re.fullmatch(r"[a-z0-9_-]+", site_id) and site_id not in ids
    assert name.strip() and 1024 <= first <= 65525
    assigned = set(range(first, first + 11))
    assert not (ports & assigned), "Site port ranges overlap"
    ids.add(site_id)
    ports.update(assigned)
    site_dir = destination / site_id
    content = site_dir / "content"
    if site_id != "webkitty":
        source = Path("sites") / site_id / "content"
        assert source.is_dir(), f"Missing source for {site_id}"
        assert not any(p.is_symlink() for p in source.rglob("*")), "Symlinks not supported"
        shutil.copytree(source, content, ignore=shutil.ignore_patterns(".*"))
    assert (content / "index.html").is_file(), f"Missing index.html: {site_id}"
    with (site_dir / "index.tsv").open("w", encoding="utf-8") as out:
        for p in sorted(content.rglob("*")):
            if p.is_file():
                relative = p.relative_to(content)
                assert not any(x.startswith(".") or "\\" in x or "\t" in x or "\n" in x for x in relative.parts)
                out.write(f"{p.stat().st_size}\t{relative.as_posix()}\n")
assert "webkitty" in ids
shutil.copyfile(catalog, destination / "catalog.tsv")
PY
