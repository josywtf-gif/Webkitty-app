from pathlib import Path
import hashlib
import re
import shutil
import zipfile

archive = Path("WebKitty-guide-with-avatar.zip")
expected = "e7b79807f6dde7f415900e64b021d6e29a97121e185f91c657dfbaf851f755da"
assert archive.is_file(), "Upload WebKitty-guide-with-avatar.zip at repository root before building"
assert hashlib.sha256(archive.read_bytes()).hexdigest() == expected, "Unexpected guide archive"
out = Path("app/src/main/assets/guide")
shutil.rmtree(out, ignore_errors=True)
names = {"WebKitty-guide-final.html", "avatar.html", "network-install.html", "profile.html",
         "sources.html", "sources-old.html", "yota-dns.html", "files/PS4-Avatar.rar"}
with zipfile.ZipFile(archive) as z:
    assert set(z.namelist()) == names and z.testzip() is None
    for name in sorted(names):
        target = out / name
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(z.read(name))
main = out / "WebKitty-guide-final.html"
for p in out.glob("*.html"):
    text = p.read_text(encoding="utf-8")
    # Local-only pages. Browser opens remote links outside the WebView.
    text = re.sub(r"<script\b[^>]*>[\s\S]*?</script>", "", text, flags=re.I)
    csp = """<meta http-equiv="Content-Security-Policy" content="default-src 'none'; img-src data: 'self'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; base-uri 'none'; form-action 'none'">"""
    text = re.sub(r"<head\b[^>]*>", lambda m:m[0]+csp, text, count=1, flags=re.I)
    if p == main:
        notice = '<aside style="margin:12px 0;padding:14px;border:1px solid #536a98;border-radius:14px;background:#191e2a;color:#f4f6fb"><b>Локальное подключение WebKitty</b><p>Подключите телефон и PS4 к обычной домашней сети. На PS4 выберите автоматический IP, ручной DNS 127.0.0.1 в обоих полях, автоматический MTU и без прокси. Открывайте локальный сервер по IP и порту из приложения. Интернет на телефоне и роутере отключать не нужно. Ранее приведённые внешние DNS относятся к оригинальному материалу. DNS не гарантирует блокировку внешних IP: для надёжной защиты ограничьте WAN только для PS4 на роутере, не блокируя локальную сеть. Отключите автоматические обновления. Уже скачанное обновление может оставаться на консоли.</p></aside>'
        text, count = re.subn(r'(<main\b[^>]*>)', lambda m:m[0]+notice, text, count=1, flags=re.I)
        assert count == 1, "Guide main missing"
        # Open all ancestor disclosure panels when returning from any local subpage.
        script = """<script>(function(){function jump(){var id=location.hash.slice(1);if(!id)return;var e=document.getElementById(id);if(!e)return;for(var n=e;n;n=n.parentElement){if(n.tagName==='DETAILS')n.open=true;}e.scrollIntoView();}window.addEventListener('load',jump);window.addEventListener('pageshow',jump);window.addEventListener('hashchange',jump);})();</script>"""
        text = re.sub(r"</body>", lambda m:script+m[0], text, count=1, flags=re.I)
    p.write_text(text, encoding="utf-8")
assert (out / "files/PS4-Avatar.rar").stat().st_size == 61498
print("Offline guide: 7 HTML pages and 1 RAR")
