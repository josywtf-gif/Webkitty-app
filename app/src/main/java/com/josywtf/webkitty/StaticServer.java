package com.josywtf.webkitty;
import android.content.res.AssetManager;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

final class StaticServer implements Closeable {
    private final AssetManager assets;
    private final String assetRoot;
    private final Map<String, Long> sizes = new HashMap<>();
    private final ServerSocket listener;
    private final Set<Socket> clients = ConcurrentHashMap.newKeySet();
    private final ThreadPoolExecutor workers = new ThreadPoolExecutor(4, 4, 30, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(64));
    private volatile boolean closed;
    StaticServer(AssetManager assets, SiteCatalog.Site site, InetAddress address, int port) throws IOException {
        this.assets = assets;
        this.assetRoot = site.root();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                assets.open(site.index()), StandardCharsets.UTF_8))) {
            for (String line; (line = r.readLine()) != null;) {
                int i = line.indexOf('\t');
                if (i > 0) sizes.put(line.substring(i + 1), Long.parseLong(line.substring(0, i)));
            }
        }
        if (!sizes.containsKey("index.html")) throw new IOException("Сайт отсутствует");
        listener = bindAvailable(address, site.firstPort, port);
    }
    private static ServerSocket bindAvailable(InetAddress address, int firstPort, int preferred) throws IOException {
        int start = preferred >= firstPort && preferred <= firstPort + 10 ? preferred : firstPort;
        for (int attempt = 0; attempt < 11; attempt++) {
            int port = firstPort + (start - firstPort + attempt) % 11;
            ServerSocket socket = new ServerSocket();
            try {
                socket.setReuseAddress(true);
                socket.bind(new InetSocketAddress(address, port), 32);
                return socket;
            } catch (IOException e) {
                try { socket.close(); } catch (IOException ignored) {}
                if (!(e instanceof BindException) && !String.valueOf(e.getMessage()).contains("EADDRINUSE")) throw e;
            }
        }
        throw new IOException("Все порты " + firstPort + "–" + (firstPort + 10) + " заняты");
    }
    int port() { return listener.getLocalPort(); }
    void serve() throws IOException {
        while (!closed) {
            Socket s = listener.accept();
            clients.add(s);
            if (closed) { clients.remove(s); s.close(); break; }
            try { workers.execute(() -> handle(s)); }
            catch (RejectedExecutionException e) { clients.remove(s); s.close(); }
        }
    }
    private static String line(InputStream in) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        for (int c; (c = in.read()) != -1;) {
            if (c == '\n') return b.toString("ISO-8859-1").replace("\r", "");
            if (b.size() >= 8192) throw new IOException("Header too long");
            b.write(c);
        }
        return null;
    }
    private void handle(Socket s) {
        try (Socket client = s) {
            s.setSoTimeout(10000);
            InputStream in = new BufferedInputStream(s.getInputStream());
            OutputStream out = new BufferedOutputStream(s.getOutputStream());
            String request = line(in);
            if (request == null) return;
            String[] parts = request.split(" ");
            if (parts.length != 3) { error(out, 400, "Bad Request"); return; }
            boolean head = parts[0].equals("HEAD");
            if (!head && !parts[0].equals("GET")) { error(out, 405, "Method Not Allowed"); return; }
            for (int n = 0;; n++) {
                String h = line(in);
                if (h == null || n > 100) return;
                if (h.isEmpty()) break;
            }
            String path;
            try {
                URI uri = new URI(parts[1]);
                path = uri.getPath();
                if (uri.isAbsolute() || uri.getRawAuthority() != null || path == null || !path.startsWith("/")
                        || path.indexOf('\\') >= 0 || path.indexOf('\0') >= 0) throw new IllegalArgumentException();
                for (String segment : path.split("/")) {
                    if (segment.equals(".") || segment.equals("..") || segment.startsWith(".")) throw new IllegalArgumentException();
                }
            } catch (Exception e) { error(out, 400, "Bad Request"); return; }
            path = path.substring(1);
            if (path.isEmpty() || path.endsWith("/")) path += sizes.containsKey(path + "index.html") ? "index.html" : "index.htm";
            else if (!sizes.containsKey(path) && (sizes.containsKey(path + "/index.html") || sizes.containsKey(path + "/index.htm"))) {
                String raw = parts[1];
                int q = raw.indexOf('?');
                String location = q < 0 ? raw + "/" : raw.substring(0,q) + "/" + raw.substring(q);
                String redirect = "HTTP/1.1 302 Found\r\nLocation: " + location + "\r\nContent-Length: 0\r\nConnection: close\r\n\r\n";
                out.write(redirect.getBytes(StandardCharsets.US_ASCII)); out.flush(); return;
            }
            Long size = sizes.get(path);
            if (size == null) { error(out, 404, "Not Found"); return; }
            try (InputStream asset = assets.open(assetRoot + path, AssetManager.ACCESS_STREAMING)) {
                header(out, 200, "OK", mime(path), size);
                if (!head) {
                    byte[] buf = new byte[32768];
                    for (int n; (n = asset.read(buf)) != -1;) out.write(buf, 0, n);
                }
                out.flush();
            }
        } catch (IOException ignored) {
        } finally { clients.remove(s); }
    }
    private static void header(OutputStream out, int code, String message, String type, long len) throws IOException {
        String h = "HTTP/1.1 " + code + " " + message + "\r\nContent-Type: " + type
                + "\r\nContent-Length: " + len + "\r\nConnection: close\r\nX-Content-Type-Options: nosniff\r\n\r\n";
        out.write(h.getBytes(StandardCharsets.US_ASCII));
    }
    private static void error(OutputStream out, int code, String message) throws IOException {
        header(out, code, message, "text/plain; charset=utf-8", 0); out.flush();
    }
    private static String mime(String path) {
        String ext = path.substring(path.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        switch (ext) {
            case "html": case "htm": return "text/html; charset=utf-8";
            case "js": case "mjs": return "application/javascript; charset=utf-8";
            case "css": return "text/css; charset=utf-8";
            case "manifest": case "appcache": return "text/cache-manifest; charset=utf-8";
            case "json": return "application/json";
            case "svg": return "image/svg+xml";
            case "png": return "image/png";
            case "jpg": case "jpeg": return "image/jpeg";
            case "ico": return "image/x-icon";
            case "ttf": return "font/ttf";
            case "woff": return "font/woff";
            case "woff2": return "font/woff2";
            case "txt": return "text/plain; charset=utf-8";
            case "wasm": return "application/wasm";
            default: return "application/octet-stream";
        }
    }
    @Override public void close() {
        closed = true;
        try { listener.close(); } catch (IOException ignored) {}
        for (Socket s : clients) try { s.close(); } catch (IOException ignored) {}
        workers.shutdownNow();
    }
}
