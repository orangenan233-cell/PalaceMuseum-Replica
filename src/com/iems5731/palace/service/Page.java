package com.iems5731.palace.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** One page of a result list. The requested page number is clamped to [1, pages]. */
public record Page<T>(List<T> items, int total, int page, int pageSize, int pages) {

    public static <T> Page<T> of(List<T> all, int page, int pageSize) {
        int total = all.size();
        int pages = Math.max(1, (total + pageSize - 1) / pageSize);
        int p = Math.max(1, Math.min(page, pages));
        int from = Math.min(total, (p - 1) * pageSize);
        int to = Math.min(total, from + pageSize);
        return new Page<>(all.subList(from, to), total, p, pageSize, pages);
    }

    public Map<String, Object> meta() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("total", total);
        m.put("page", page);
        m.put("pagesize", pageSize);
        m.put("pages", pages);
        return m;
    }
}
