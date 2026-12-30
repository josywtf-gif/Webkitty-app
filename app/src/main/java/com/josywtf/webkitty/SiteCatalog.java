package com.josywtf.webkitty;

import android.content.Context;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class SiteCatalog {
    static final class Site {
        final String id, name;
        final int firstPort;
        Site(String id, String name, int firstPort) {
            this.id = id; this.name = name; this.firstPort = firstPort;
        }
        String root() { return "sites/" + id + "/content/"; }
        String index() { return "sites/" + id + "/index.tsv"; }
        String portKey() { return id.equals("webkitty") ? "port" : "port." + id; }
    }

    static List<Site> load(Context context) throws IOException {
        List<Site> sites = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        Set<Integer> ports = new HashSet<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                context.getAssets().open("sites/catalog.tsv"), StandardCharsets.UTF_8))) {
            for (String line; (line = r.readLine()) != null;) {
                if (line.trim().isEmpty()) continue;
                String[] columns = line.split("\t", -1);
                if (columns.length != 3 || !columns[0].matches("[a-z0-9_-]+")
                        || columns[1].trim().isEmpty() || !ids.add(columns[0]))
                    throw new IOException("Некорректный каталог сайтов");
                int port;
                try { port = Integer.parseInt(columns[2]); }
                catch (NumberFormatException e) { throw new IOException("Некорректный порт", e); }
                if (port < 1024 || port > 65525) throw new IOException("Некорректный порт");
                for (int i = 0; i <= 10; i++)
                    if (!ports.add(port + i)) throw new IOException("Пересечение портов сайтов");
                sites.add(new Site(columns[0], columns[1], port));
            }
        }
        if (sites.isEmpty()) throw new IOException("Нет встроенных сайтов");
        return sites;
    }

    static Site selected(Context context, List<Site> sites) {
        String id = context.getSharedPreferences("server", Context.MODE_PRIVATE)
                .getString("site", "webkitty");
        for (Site site : sites) if (site.id.equals(id)) return site;
        return sites.get(0);
    }
}
