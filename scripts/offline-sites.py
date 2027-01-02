from pathlib import Path
import re
from html.parser import HTMLParser
from urllib.parse import urlsplit

base = Path("app/src/main/assets/sites")
web = base / "webkitty/content/index.html"
s = web.read_text(encoding="utf-8")
# Remove the automatic Google reachability probe, not the host functionality.
pattern = r'<script>\s*// Perform one lightweight internet reachability check per page load\.[\s\S]*?</script>'
s, n = re.subn(pattern, "", s, count=1)
assert n == 1, "WebKitty reachability probe changed upstream"
# The local indicator describes the source of the page, not actual WAN state.
s, n = re.subn(r'<span id="internetStatus" role="status" aria-label="Checking internet connection"\s*title="Checking internet connection" aria-live="polite">[\s\S]*?</span>', '<span id="internetStatus" role="status" aria-label="Local host" title="Local host" style="color:#22c55e">LAN</span>', s, count=1)
assert n == 1, "WebKitty status indicator changed"
# This package always serves HTTP on the local network.
s, n = re.subn(r'\s*// redirect to http request[\s\S]*?(?=\n\s*</script>)', '', s, count=1)
assert n == 1, "WebKitty external redirect changed"
s = s.replace('http://webkitty.arabpixel.net/includes/assets/icons/webkitty.svg', './includes/assets/icons/webkitty.svg')
s = re.sub(r'<meta property="og:url" content="http://webkitty\.arabpixel\.net">\s*', '', s)
# Existing homepage anchors should return to the embedded homepage.
s = s.replace('href="http://webkitty.arabpixel.net/"', 'href="./index.html"')
assert "www.google.com" not in s and "webkitty.arabpixel.net" not in s
web.write_text(s, encoding="utf-8")

akella = base / "akella/content"
css = akella / "style.css"
s, n = re.subn(r'@import\s+url\([^\n]*fonts\.googleapis\.com[^\n]*\);\s*', '', css.read_text(encoding="utf-8"), count=1)
assert n == 1, "Akella CSS font import changed"
css.write_text(s, encoding="utf-8")
dispatcher = akella / "dispatcher.html"
s, n = re.subn(r'<link\b[^>]*href="https://fonts\.googleapis\.com/[^"]*"[^>]*>\s*', '', dispatcher.read_text(encoding="utf-8"), count=1)
assert n == 1, "Akella dispatcher font import changed"
dispatcher.write_text(s, encoding="utf-8")

# Check markup and CSS for automatic requests to external web resources.
# Explicit hyperlinks and license/documentation metadata are not dependencies.
def remote(url):
    url = url.strip()
    if not url.startswith(("http://", "https://", "//")):
        return False
    host = urlsplit(url).hostname
    return host not in ("localhost", "127.0.0.1", "::1")

class Resources(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.bad = []
    def handle_starttag(self, tag, attrs):
        a = dict(attrs)
        keys = ["src", "poster", "srcset"]
        if tag == "link" and any(r in a.get("rel", "").lower().split() for r in ("stylesheet","icon","preload","prefetch","preconnect","dns-prefetch","modulepreload")):
            keys.append("href")
        if tag == "object":
            keys.append("data")
        for key in keys:
            v = a.get(key) or ""
            if remote(v):
                self.bad.append(v)

issues = []
for site in ("webkitty", "ps4webkit", "akella"):
    for p in (base / site / "content").rglob("*"):
        if p.suffix.lower() not in (".html", ".htm", ".css"):
            continue
        data = p.read_text(encoding="utf-8", errors="replace")
        if p.suffix.lower() in (".html", ".htm"):
            parser = Resources()
            parser.feed(data)
            issues.extend((str(p), v) for v in parser.bad)
        for m in re.finditer(r'''(?:@import\s+(?:url\(\s*)?|url\(\s*)["']?((?:https?:)?//[^"')\s]+)''', data, flags=re.I):
            if remote(m.group(1)):
                issues.append((str(p), m.group(1)))
assert not issues, f"External page resource references: {issues}"
print("Local presentation: no external HTML/CSS resource URLs")
