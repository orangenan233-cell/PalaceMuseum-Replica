package com.iems5731.palace.repo;

import com.iems5731.palace.json.Json;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Read-only museum content (collection, categories, news, exhibitions, ...), loaded once from
 * data/site-data.json, which tools/build_db.py generates from the scraped data.
 * Rows are kept as maps because the JSON is passed straight through to the browser.
 */
@SuppressWarnings("unchecked")
public class ContentRepository {
    private final Map<String, Object> data;
    private final Map<Long, Map<String, Object>> itemsById = new HashMap<>();
    private final Map<String, Map<String, Object>> categoriesBySlug = new HashMap<>();
    private final Map<String, Map<String, Object>> periodsBySlug = new HashMap<>();

    public ContentRepository(Path file) throws IOException {
        if (!Files.exists(file)) {
            throw new IOException("Data file not found: " + file.toAbsolutePath()
                    + "\nRun the server from the dpm-replica folder (it must contain data/site-data.json).");
        }
        data = (Map<String, Object>) Json.parse(Files.readString(file, StandardCharsets.UTF_8));
        for (Map<String, Object> it : items()) itemsById.put(num(it.get("id")), it);
        for (Map<String, Object> c : list("categories")) categoriesBySlug.put((String) c.get("slug"), c);
        for (Map<String, Object> p : list("periods")) periodsBySlug.put((String) p.get("slug"), p);
    }

    public List<Map<String, Object>> list(String key) {
        Object v = data.get(key);
        return v == null ? Collections.emptyList() : (List<Map<String, Object>>) v;
    }

    public Object raw(String key) { return data.get(key); }

    public List<Map<String, Object>> items() { return list("items"); }

    public Map<String, Object> item(long id) { return itemsById.get(id); }

    public Map<String, Object> category(String slug) { return categoriesBySlug.get(slug); }

    public Map<String, Object> period(String slug) { return slug == null ? null : periodsBySlug.get(slug); }

    public List<String> colors() {
        List<String> out = new ArrayList<>();
        for (Object o : (List<Object>) data.getOrDefault("colors", List.of())) out.add((String) o);
        return out;
    }

    public static long num(Object o) {
        return o instanceof Number n ? n.longValue() : Long.parseLong(String.valueOf(o));
    }
}
