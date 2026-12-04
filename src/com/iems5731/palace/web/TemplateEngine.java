package com.iems5731.palace.web;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/**
 * Very small server-side template engine: pages in templates/ include the shared
 * head / header / footer partials with {@code <!--#include name-->}, and get three variables:
 * {{nav}} (active menu item), {{path}} (request path) and {{v}} (asset version for cache busting).
 * Files are cached and reloaded when they change on disk.
 */
public class TemplateEngine {
    private record Cached(long mtime, String text) {}

    private final Path dir;
    private final Path staticDir;
    private final Map<Path, Cached> cache = new ConcurrentHashMap<>();

    public TemplateEngine(Path dir, Path staticDir) {
        this.dir = dir;
        this.staticDir = staticDir;
    }

    private String load(String name) {
        Path p = dir.resolve(name);
        try {
            long m = Files.getLastModifiedTime(p).toMillis();
            Cached c = cache.get(p);
            if (c != null && c.mtime() == m) return c.text();
            String t = Files.readString(p, StandardCharsets.UTF_8);
            cache.put(p, new Cached(m, t));
            return t;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public String render(String template, String nav, String path) {
        String page = load(template)
                .replace("<!--#include head-->", load("partials/head.html"))
                .replace("<!--#include header-->", load("partials/header.html"))
                .replace("<!--#include footer-->", load("partials/footer.html"));
        return page.replace("{{nav}}", nav).replace("{{path}}", escape(path)).replace("{{v}}", assetVersion());
    }

    /** Newest modification time (seconds) of anything under static/css and static/js. */
    private String assetVersion() {
        long newest = 0;
        for (String d : new String[]{"css", "js"}) {
            try (Stream<Path> s = Files.walk(staticDir.resolve(d))) {
                newest = Math.max(newest, s.mapToLong(p -> p.toFile().lastModified()).max().orElse(0));
            } catch (IOException ignored) { /* folder missing */ }
        }
        return String.valueOf(newest / 1000);
    }

    static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }
}
