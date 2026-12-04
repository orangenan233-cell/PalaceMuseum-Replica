package com.iems5731.palace.repo;

import com.iems5731.palace.json.Json;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Persists a list of JSON objects to one file. Writes go to a temporary file that is then
 * atomically moved into place, so a crash never leaves a half-written file.
 * All public methods are synchronized: one writer at a time.
 */
public class JsonFileStore {
    private final Path file;
    private final List<Map<String, Object>> rows = new ArrayList<>();

    @SuppressWarnings("unchecked")
    public JsonFileStore(Path file) throws IOException {
        this.file = file;
        Files.createDirectories(file.getParent());
        if (Files.exists(file)) {
            String text = Files.readString(file, StandardCharsets.UTF_8).trim();
            if (!text.isEmpty()) {
                for (Object o : (List<Object>) Json.parse(text)) rows.add((Map<String, Object>) o);
            }
        }
    }

    public synchronized List<Map<String, Object>> all() { return new ArrayList<>(rows); }

    public synchronized void add(Map<String, Object> row) throws IOException {
        rows.add(row);
        save();
    }

    /** Saves after the caller has changed rows obtained from {@link #all()} (they are the same objects). */
    public synchronized void save() throws IOException {
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(tmp, Json.stringify(rows), StandardCharsets.UTF_8);
        Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    public synchronized long nextId() {
        long max = 0;
        for (Map<String, Object> r : rows) {
            Object id = r.get("id");
            if (id instanceof Number n) max = Math.max(max, n.longValue());
        }
        return max + 1;
    }
}
