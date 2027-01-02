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
# Second site: pin the exact upstream revision represented by the supplied ZIP.
ps4webkit_commit=881f47d35b8608b0761899aed3bed7ba875998bc
git init -q "$tmp/ps4webkit"
git -C "$tmp/ps4webkit" remote add origin https://github.com/laroping/ps4webkit.git
git -C "$tmp/ps4webkit" fetch --depth=1 origin "$ps4webkit_commit"
git -C "$tmp/ps4webkit" checkout --detach FETCH_HEAD
test "$(git -C "$tmp/ps4webkit" rev-parse HEAD)" = "$ps4webkit_commit"
mkdir -p "$assets/sites/ps4webkit/content"
git -C "$tmp/ps4webkit" archive HEAD | tar -x -C "$assets/sites/ps4webkit/content"
rm -f "$assets/sites/ps4webkit/content/.nojekyll"
# Akella: exact revision matching all 33 files in the supplied archive.
akella_commit=90945625dc4c50cf2767ce4c8348c243ce93cf86
git init -q "$tmp/akella"
git -C "$tmp/akella" remote add origin https://github.com/akela-x/ps4freeforall.git
git -C "$tmp/akella" fetch --depth=1 origin "$akella_commit"
git -C "$tmp/akella" checkout --detach FETCH_HEAD
test "$(git -C "$tmp/akella" rev-parse HEAD)" = "$akella_commit"
mkdir -p "$assets/sites/akella/content"
git -C "$tmp/akella" archive HEAD README.md dispatcher.html index.html ps4.appcache ran style.css | tar -x -C "$assets/sites/akella/content"
python3 scripts/prepare-guide.py
python3 - <<'PY'
from pathlib import Path
root = Path("app/src/main/assets/sites/webkitty/content")
p = root / "includes/js/checkFw.js"
s = p.read_text()
old = "if (isLocalServer && !devMode) {"
new = 'if (isLocalServer && !devMode && user.platform !== "Android") {'
assert s.count(old) == 1
p.write_text(s.replace(old, new))
import hashlib
import re
import shutil
ps4root = root.parent.parent / "ps4webkit" / "content"
ps4files = sorted((p for p in ps4root.rglob("*") if p.is_file()), key=lambda p: p.relative_to(ps4root).as_posix())
assert len(ps4files) == 97, "Unexpected PS4WebKit file count"
ps4digest = hashlib.sha256()
for p in ps4files:
    ps4digest.update(f"{hashlib.sha256(p.read_bytes()).hexdigest()}  {p.relative_to(ps4root).as_posix()}\n".encode("utf-8"))
assert ps4digest.hexdigest() == "8ca9107afc372cad71a2e974689fe130d001a1d669f556f121eec53118b7be8c", "PS4WebKit differs from supplied ZIP"
akella_root = root.parent.parent / "akella" / "content"
akella_files = sorted((p for p in akella_root.rglob("*") if p.is_file()), key=lambda p: p.relative_to(akella_root).as_posix())
assert len(akella_files) == 32, "Unexpected Akella file count"
akella_digest = hashlib.sha256()
for p in akella_files:
    akella_digest.update(f"{hashlib.sha256(p.read_bytes()).hexdigest()}  {p.relative_to(akella_root).as_posix()}\n".encode("utf-8"))
assert akella_digest.hexdigest() == "a7f598cba126b0c49ca2712bab7b6e08c2ddc75dda127beee8edceb1324e0e61", "Akella differs from supplied ZIP"
# Verify every local CACHE entry is actually bundled.
manifest = akella_root / "ps4.appcache"
section = "CACHE"
for line in manifest.read_text(encoding="utf-8").splitlines()[1:]:
    line = line.strip()
    if not line or line.startswith("#"):
        continue
    if line in {"CACHE:", "NETWORK:", "FALLBACK:"}:
        section = line[:-1]
    elif section == "CACHE":
        assert (akella_root / line).is_file(), f"Missing Akella cache resource: {line}"
# Patch only presentation/network dependencies after verifying the original archive.
exec(compile(Path("scripts/offline-sites.py").read_text(encoding="utf-8"), "offline-sites.py", "exec"), {"__name__": "__main__"})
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
    if site_id not in {"webkitty", "ps4webkit", "akella"}:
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
assert {"webkitty", "ps4webkit", "akella"} <= ids
shutil.copyfile(catalog, destination / "catalog.tsv")
PY
