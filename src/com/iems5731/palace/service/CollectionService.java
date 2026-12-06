package com.iems5731.palace.service;

import com.iems5731.palace.http.HttpError;
import com.iems5731.palace.repo.ContentRepository;
import com.iems5731.palace.repo.SqliteDatabase;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static com.iems5731.palace.repo.ContentRepository.num;

/**
 * Collection browsing: filter metadata with counts, multi-select filtering
 * (category OR category ...) AND (period ...) AND (colour ...), keyword search,
 * pagination, object detail with recommendations.
 */
public class CollectionService {
    private final ContentRepository repo;
    private final SqliteDatabase database;

    public CollectionService(ContentRepository repo, SqliteDatabase database) { this.repo = repo; this.database = database; }

    /** Filter options with the number of objects in each. */
    public Map<String, Object> filters() {
        Map<String, Integer> byCat = new LinkedHashMap<>(), byPeriod = new LinkedHashMap<>(), byColor = new LinkedHashMap<>();
        for (Map<String, Object> it : database.collectionItems()) {
            byCat.merge((String) it.get("category"), 1, Integer::sum);
            if (it.get("period") != null) byPeriod.merge((String) it.get("period"), 1, Integer::sum);
            for (String c : colors(it)) byColor.merge(c, 1, Integer::sum);
        }
        List<Map<String, Object>> cats = new ArrayList<>();
        for (Map<String, Object> c : repo.list("categories")) {
            Map<String, Object> m = new LinkedHashMap<>(c);
            m.put("count", byCat.getOrDefault((String) c.get("slug"), 0));
            cats.add(m);
        }
        List<Map<String, Object>> pers = new ArrayList<>();
        for (Map<String, Object> p : repo.list("periods")) {
            Map<String, Object> m = new LinkedHashMap<>(p);
            m.put("count", byPeriod.getOrDefault((String) p.get("slug"), 0));
            pers.add(m);
        }
        List<Map<String, Object>> cols = new ArrayList<>();
        int k = 0;
        for (String hex : repo.colors()) {
            cols.add(Map.of("hex", hex, "sort", k++, "count", byColor.getOrDefault(hex, 0)));
        }
        return Map.of("categories", cats, "periods", pers, "colors", cols, "total", database.collectionCount());
    }

    @SuppressWarnings("unchecked")
    static List<String> colors(Map<String, Object> it) {
        Object v = it.get("colors");
        return v == null ? List.of() : (List<String>) v;
    }

    /** Query object built by the controller from URL parameters. */
    public record Query(List<String> categories, List<String> periods, List<String> colors, String q, int page, int pageSize) {}

    public Map<String, Object> search(Query query) {
        Set<String> cats = new HashSet<>(query.categories());
        Set<String> pers = new HashSet<>(query.periods());
        Set<String> cols = query.colors().stream().map(c -> c.toLowerCase(Locale.ROOT).replace("#", "")).collect(Collectors.toSet());
        String q = query.q() == null ? "" : query.q().trim();
        if (q.length() > 60) q = q.substring(0, 60);
        String[] terms = q.isEmpty() ? new String[0] : q.toLowerCase(Locale.ROOT).split("\\s+");

        List<Map<String, Object>> hits = database.searchCollections(cats, pers, cols, terms);
        if (!q.isEmpty()) {   // titles containing the whole query first, then catalogue order
            String whole = q.toLowerCase(Locale.ROOT);
            hits.sort(Comparator.comparingInt((Map<String, Object> it) ->
                    str(it.get("title")).toLowerCase(Locale.ROOT).contains(whole) ? 0 : 1)
                    .thenComparingLong(it -> num(it.get("sort"))));
        }
        Page<Map<String, Object>> page = Page.of(hits, query.page(), query.pageSize());
        List<Map<String, Object>> out = page.items().stream().map(this::summary).collect(Collectors.toList());
        Map<String, Object> res = page.meta();
        res.put("items", out);
        res.put("query", Map.of("category", query.categories(), "period", query.periods(), "color", query.colors(), "q", q));
        return res;
    }

    /** Fields shown in list views. */
    public Map<String, Object> summary(Map<String, Object> it) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (String k : new String[]{"id", "title", "number", "category", "period", "thumb", "thumb_w", "thumb_h", "url_prefix"}) {
            m.put(k, it.get(k));
        }
        Map<String, Object> c = repo.category(str(it.get("category")));
        Map<String, Object> p = repo.period((String) it.get("period"));
        m.put("category_en", c == null ? null : c.get("name_en"));
        m.put("category_zh", c == null ? null : c.get("name_zh"));
        m.put("period_en", p == null ? null : p.get("name_en"));
        m.put("period_zh", p == null ? null : p.get("name_zh"));
        return m;
    }

    public Map<String, Object> highlights() {
        return Map.of("items", repo.list("highlights"));
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> detail(long id) {
        Map<String, Object> it = database.collectionItem(id);
        if (it == null) throw new HttpError(404, "Collection item not found");
        Map<String, Object> m = new LinkedHashMap<>(it);
        m.putAll(summary(it));
        long sort = num(it.get("sort"));

        List<Map<String, Object>> rec = new ArrayList<>();
        Set<Long> seen = new HashSet<>(List.of(id));
        for (Object rid : (List<Object>) it.getOrDefault("related", List.of())) {
            Map<String, Object> r = rid instanceof Number ? database.collectionItem(num(rid)) : null;
            if (r != null && seen.add(num(r.get("id")))) rec.add(brief(r));
        }
        if (rec.size() < 5) {   // top up with the nearest objects of the same category
            database.collectionItems().stream()
                    .filter(x -> x.get("category").equals(it.get("category")) && !seen.contains(num(x.get("id"))))
                    .sorted(Comparator.comparingLong(x -> Math.abs(num(x.get("sort")) - sort)))
                    .limit(5 - rec.size())
                    .forEach(x -> rec.add(brief(x)));
        }
        m.put("recommendations", rec.size() > 5 ? rec.subList(0, 5) : rec);
        m.put("prev", neighbour(sort - 1));
        m.put("next", neighbour(sort + 1));
        return m;
    }

    private Map<String, Object> brief(Map<String, Object> it) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (String k : new String[]{"id", "title", "thumb", "thumb_w", "thumb_h", "url_prefix"}) m.put(k, it.get(k));
        return m;
    }

    private Map<String, Object> neighbour(long sort) {
        for (Map<String, Object> x : database.collectionItems()) {
            if (num(x.get("sort")) == sort) {
                return Map.of("id", x.get("id"), "url_prefix", str(x.get("url_prefix")), "title", str(x.get("title")));
            }
        }
        return null;
    }

    static String str(Object o) { return o == null ? "" : String.valueOf(o); }
}
