package com.iems5731.palace.http;

import com.iems5731.palace.json.Json;
import com.sun.net.httpserver.HttpExchange;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.zip.GZIPOutputStream;

/** Helpers for writing responses (gzip for text, HEAD support, JSON). */
public final class Response {
    private Response() {}

    public static void send(HttpExchange ex, int status, byte[] body, String contentType, Map<String, String> headers)
            throws IOException {
        boolean gzip = body.length > 1024 && ex.getRequestHeaders().getOrDefault("Accept-Encoding", java.util.List.of())
                .stream().anyMatch(h -> h.contains("gzip"))
                && contentType.matches("(text/.*|application/(json|javascript).*|image/svg.*)");
        if (gzip) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            try (GZIPOutputStream gz = new GZIPOutputStream(bo)) {
                gz.write(body);
            }
            body = bo.toByteArray();
            ex.getResponseHeaders().set("Content-Encoding", "gzip");
            ex.getResponseHeaders().set("Vary", "Accept-Encoding");
        }
        ex.getResponseHeaders().set("Content-Type", contentType);
        ex.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        if (headers != null) headers.forEach((k, v) -> ex.getResponseHeaders().set(k, v));
        boolean head = "HEAD".equals(ex.getRequestMethod());
        if (status == 304 || head) {
            ex.sendResponseHeaders(status, -1);
        } else {
            ex.sendResponseHeaders(status, body.length == 0 ? -1 : body.length);
            if (body.length > 0) {
                try (OutputStream os = ex.getResponseBody()) {
                    os.write(body);
                }
            }
        }
        ex.close();
    }

    public static void json(HttpExchange ex, int status, Object obj) throws IOException {
        send(ex, status, Json.stringify(obj).getBytes(StandardCharsets.UTF_8), "application/json; charset=utf-8",
                Map.of("Cache-Control", "no-store"));
    }

    public static void html(HttpExchange ex, int status, String html) throws IOException {
        send(ex, status, html.getBytes(StandardCharsets.UTF_8), "text/html; charset=utf-8", Map.of("Cache-Control", "no-cache"));
    }
}
