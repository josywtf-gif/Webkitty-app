from pathlib import Path
import re
import shutil
import sys
from urllib.parse import urlsplit, unquote

root = Path(sys.argv[1])
origin = "https://snejka1915.github.io"
excluded = {"ESP32S2", "ESP8266", "PS5", "manual"}
# The PS4 catalog uses this icon from the ESP32 tree.
icon = root / "ESP32S2/images/favicon.ico"
assert icon.is_file()
icon_bytes = icon.read_bytes()
for name in excluded:
    shutil.rmtree(root / name, ignore_errors=True)
icon.parent.mkdir(parents=True, exist_ok=True)
icon.write_bytes(icon_bytes)
# Hidden files are not accessible through the static server.
for p in sorted(root.rglob("*"), key=lambda p: len(p.parts), reverse=True):
    if p.name.startswith("."):
        if p.is_dir():
            shutil.rmtree(p)
        else:
            p.unlink()
# Keep host JS, binary files and cache manifests untouched.
# Only rewrite catalog navigation to existing bundled paths.
menus = ["index.html", "505.html", "672.html", "702.html", "755.html",
         "7xx.html", "900.html", "9xx.html", "1102.html", "1352.html", "1400.html"]
attr = re.compile(r'''(\b(?:href|src)\s*=\s*)(["'])(.*?)\2''', re.I)
def localize(m):
    key, q, link = m.groups()
    parsed = urlsplit(link)
    if parsed.hostname == "snejka1915.github.io":
        path = unquote(parsed.path).lstrip("/")
        target = root / path
        if target.is_file() or (target.is_dir() and (target / "index.html").is_file()):
            link = "/" + parsed.path.lstrip("/")
            if target.is_file():
                link = link.rstrip("/")
            if parsed.query:
                link += "?" + parsed.query
            if parsed.fragment:
                link += "#" + parsed.fragment
    elif link.startswith("/") and not link.startswith("//"):
        first = parsed.path.lstrip("/").split("/")[0]
        if first in excluded and not (root / unquote(parsed.path.lstrip("/"))).is_file():
            link = origin + link
    return key + q + link + q

for name in menus:
    p = root / name
    assert p.is_file(), f"Missing menu: {name}"
    text = p.read_text(encoding="utf-8-sig")
    text = attr.sub(localize, text)
    # Catalog presentation only: remove remote font and jQuery references.
    text = re.sub(r'<link\b[^>]*(?:fonts\.googleapis\.com|fonts\.gstatic\.com|fonts\.cdnfonts\.com)[^>]*>', '', text, flags=re.I)
    text = re.sub(r'<script\b[^>]*src=["\x27]https://ajax\.googleapis\.com/ajax/libs/jquery/3\.5\.1/jquery\.min\.js["\x27][^>]*>\s*</script>', '', text, flags=re.I)
    text = re.sub(r'setInterval\(\s*showdate\s*,\s*0\s*\)', 'setInterval(showdate,1000)', text)
    banner = '<div style="background:#191e2a;color:#fff;padding:10px;font:14px sans-serif;text-align:center">WebKitty: локальные копии хостов открываются без интернета. Внешние сайты и загрузки требуют подключения.</div>'
    text = re.sub(r'(<body\b[^>]*>)', lambda m: m[0] + banner, text, count=1, flags=re.I)
    p.write_text(text, encoding="utf-8")
# Replace the catalog-only sticky header implementation; independent of the host code.
(root / "scripts.js").write_text("""document.addEventListener('DOMContentLoaded',function(){
 var h=document.querySelector('.header-bg'); if(!h)return;
 function sync(){var fixed=window.pageYOffset>1;
 h.classList.toggle('header-bg_fixed',fixed);
 document.body.style.paddingTop=fixed?h.offsetHeight+'px':'0';}
 window.addEventListener('scroll',sync);sync();
});""", encoding="utf-8")
# Verify every PS4 menu exists and representative local host directories were kept.
for name in ("KARO218", "GAMERHACK", "backup", "Feyzee61", "Lapse"):
    assert (root / name).is_dir(), f"Missing host tree {name}"
assert not any(p.is_symlink() for p in root.rglob("*")), "Unexpected symlink"
print("Snejka files:", sum(p.is_file() for p in root.rglob("*")))
print("Snejka bytes:", sum(p.stat().st_size for p in root.rglob("*") if p.is_file()))
