package com.iems5731.palace.web;

import com.iems5731.palace.http.Response;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Serves files under static/ with ETag / 304 support and long caching for images and fonts. */
public class StaticFiles {
    private static final Map<String, String> TYPES = Map.ofEntries(
            Map.entry("html", "text/html; charset=utf-8"), Map.entry("css", "text/css; charset=utf-8"),
            Map.entry("js", "application/javascript; charset=utf-8"), Map.entry("json", "application/json; charset=utf-8"),
            Map.entry("svg", "image/svg+xml; charset=utf-8"), Map.entry("png", "image/png"), Map.entry("jpg", "image/jpeg"),
            Map.entry("jpeg", "image/jpeg"), Map.entry("gif", "image/gif"), Map.entry("webp", "image/webp"),
            Map.entry("ico", "image/x-icon"), Map.entry("ttf", "font/ttf"), Map.entry("woff", "font/woff"),
            Map.entry("woff2", "font/woff2"), Map.entry("txt", "text/plain; charset=utf-8"), Map.entry("mp4", "video/mp4"));

    private final Path root;

    public StaticFiles(Path root) { this.root = root.toAbsolutePath().normalize(); }

    /** @return false if no such file (caller then sends a 404) */
    public boolean serve(HttpExchange ex, String path) throws IOException {
        String rel = path.startsWith("/static/") ? path.substring(8) : path.substring(1);
        Path file;
        try {
            file = root.resolve(rel).normalize();
        } catch (java.nio.file.InvalidPathException e) {   // e.g. "C:" or "*" in a URL on Windows
            return false;
        }
        if (!file.startsWith(root) || !Files.isRegularFile(file)) return false;   // blocks ../ traversal

        long size = Files.size(file), mtime = Files.getLastModifiedTime(file).toMillis();
        String etag = "\"" + Long.toHexString(mtime / 1000) + "-" + Long.toHexString(size) + "\"";
        Map<String, String> h = new HashMap<>();
        h.put("ETag", etag);
        h.put("Cache-Control", rel.matches("(Uploads|Public|relic|fonts)/.*") ? "public, max-age=86400" : "no-cache");
        String name = file.getFileName().toString();
        String ext = name.contains(".") ? name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT) : "";
        String type = TYPES.getOrDefault(ext, "application/octet-stream");
        if (etag.equals(ex.getRequestHeaders().getFirst("If-None-Match"))) {
            Response.send(ex, 304, new byte[0], type, h);
        } else {
            Response.send(ex, 200, Files.readAllBytes(file), type, h);
        }
        return true;
    }
}
