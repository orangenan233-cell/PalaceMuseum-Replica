package com.iems5731.palace.http;

import com.iems5731.palace.json.Json;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.InputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;

/** Thin wrapper around HttpExchange: decoded path, query parameters, cookies and JSON body. */
public class Request {
    public static final int MAX_BODY = 64 * 1024;

    private final HttpExchange ex;
    private final String path;
    private final Map<String, List<String>> query = new LinkedHashMap<>();
    private Map<String, Object> body;
    private Matcher match;

    public Request(HttpExchange ex) {
        this.ex = ex;
        this.path = URLDecoder.decode(ex.getRequestURI().getRawPath().replace("+", "%2B"), StandardCharsets.UTF_8);
        String raw = ex.getRequestURI().getRawQuery();
        if (raw != null) {
            for (String pair : raw.split("&")) {
                if (pair.isEmpty()) continue;
                int eq = pair.indexOf('=');
                String k = URLDecoder.decode(eq < 0 ? pair : pair.substring(0, eq), StandardCharsets.UTF_8);
                String v = eq < 0 ? "" : URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
                query.computeIfAbsent(k, x -> new ArrayList<>()).add(v);
            }
        }
    }

    public HttpExchange exchange() { return ex; }
    public String method() { return ex.getRequestMethod(); }
    public String path() { return path; }
    public void setMatch(Matcher m) { this.match = m; }
    /** Regex group from the route pattern (1-based). */
    public String group(int n) { return match.group(n); }

    public String param(String name, String def) {
        List<String> v = query.get(name);
        return v == null || v.isEmpty() ? def : v.get(0);
    }

    public int intParam(String name, int def, int lo, int hi) {
        try {
            return Math.max(lo, Math.min(hi, Integer.parseInt(param(name, String.valueOf(def)).trim())));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    /** ?category=a&category=b, ?category=a,b and ?category[]=a are all accepted. */
    public List<String> listParam(String name) {
        List<String> out = new ArrayList<>();
        for (String key : new String[]{name, name + "[]"}) {
            for (String v : query.getOrDefault(key, List.of())) {
                Arrays.stream(v.split(",")).map(String::trim).filter(x -> !x.isEmpty()).forEach(out::add);
            }
        }
        return out;
    }

    public String header(String name) {
        String v = ex.getRequestHeaders().getFirst(name);
        return v == null ? "" : v;
    }

    public String cookie(String name) {
        Map<String, String> m = new HashMap<>();
        for (String h : ex.getRequestHeaders().getOrDefault("Cookie", List.of())) {
            for (String part : h.split(";")) {
                int eq = part.indexOf('=');
                if (eq <= 0) continue;
                String k = part.substring(0, eq).trim(), v = part.substring(eq + 1).trim();
                if (k.startsWith("$")) continue;                       // RFC 2965 attributes ($Version, $Path)
                if (v.length() >= 2 && v.startsWith("\"") && v.endsWith("\"")) v = v.substring(1, v.length() - 1);
                m.putIfAbsent(k, v);
            }
        }
        return m.get(name);
    }

    public String clientIp() {
        return ex.getRemoteAddress().getAddress().getHostAddress();
    }

    /** Parses the JSON body; only application/json is accepted for POST requests. */
    public Map<String, Object> json() throws IOException {
        if (body != null) return body;
        if (!header("Content-Type").contains("application/json")) {
            throw new HttpError(415, "Send JSON (Content-Type: application/json).");
        }
        byte[] buf;
        try (InputStream in = ex.getRequestBody()) {
            buf = in.readNBytes(MAX_BODY + 1);
        }
        if (buf.length > MAX_BODY) throw new HttpError(413, "Request body too large.");
        String text = new String(buf, StandardCharsets.UTF_8).trim();
        try {
            body = text.isEmpty() ? new LinkedHashMap<>() : Json.parseObject(text);
        } catch (IllegalArgumentException e) {
            throw new HttpError(400, "Invalid JSON body.");
        }
        return body;
    }

    public static String str(Map<String, Object> m, String key) {
        Object v = m.get(key);
        return v == null ? "" : String.valueOf(v).trim();
    }
}
