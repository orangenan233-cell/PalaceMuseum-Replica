package com.iems5731.palace.service;

import com.iems5731.palace.http.HttpError;
import com.iems5731.palace.repo.ContentRepository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import static com.iems5731.palace.repo.ContentRepository.num;
import static com.iems5731.palace.service.CollectionService.str;

/** News, exhibitions, galleries, period halls and the small content blocks used across pages. */
public class ArticleService {
    private final ContentRepository repo;

    public ArticleService(ContentRepository repo) { this.repo = repo; }

    // ------------------------------------------------------------------ news
    private List<Map<String, Object>> newsSorted() {
        List<Map<String, Object>> all = new ArrayList<>(repo.list("news"));
        all.sort(Comparator.comparing((Map<String, Object> n) -> str(n.get("date")))
                .thenComparingLong(n -> num(n.get("id"))).reversed());
        return all;
    }

    public Map<String, Object> newsList(int page, int pageSize) {
        Page<Map<String, Object>> p = Page.of(newsSorted(), page, pageSize);
        Map<String, Object> res = p.meta();
        res.put("items", p.items().stream().map(n -> pick(n, "id", "date", "title", "summary", "image")).collect(Collectors.toList()));
        return res;
    }

    public Map<String, Object> news(long id) {
        List<Map<String, Object>> all = newsSorted();   // newest first
        for (int i = 0; i < all.size(); i++) {
            if (num(all.get(i).get("id")) != id) continue;
            Map<String, Object> n = new LinkedHashMap<>(all.get(i));
            n.put("prev", i > 0 ? pick(all.get(i - 1), "id", "title") : null);              // newer
            n.put("next", i < all.size() - 1 ? pick(all.get(i + 1), "id", "title") : null);  // older
            return n;
        }
        throw new HttpError(404, "News not found");
    }

    // ------------------------------------------------------------------ exhibitions
    /** Status is recomputed from the end date every time, so it stays right as days pass. */
    static String status(Map<String, Object> e, LocalDate today) {
        String end = str(e.get("end_date"));
        if (!end.isEmpty()) return end.compareTo(today.toString()) < 0 ? "previous" : "current";
        return str(e.get("status")).isEmpty() ? "current" : str(e.get("status"));
    }

    private Map<String, Object> exOut(Map<String, Object> e, LocalDate today) {
        Map<String, Object> m = pick(e, "id", "title", "dates", "start_date", "end_date", "venue", "venue_html", "image");
        m.put("status", status(e, today));
        return m;
    }

    private static final Comparator<Map<String, Object>> BY_START_DESC =
            Comparator.comparing((Map<String, Object> e) -> str(e.get("start_date")), Comparator.reverseOrder())
                    .thenComparingLong(e -> num(e.get("sort")));

    public Map<String, Object> exhibitions(String status, int page, int pageSize) {
        if (!List.of("current", "previous", "all").contains(status)) {
            throw new HttpError(400, "status must be current, previous or all");
        }
        LocalDate today = LocalDate.now();
        List<Map<String, Object>> list = repo.list("exhibitions").stream()
                .filter(e -> status.equals("all") || status(e, today).equals(status))
                .sorted(BY_START_DESC)
                .map(e -> exOut(e, today))
                .collect(Collectors.toList());
        Page<Map<String, Object>> p = Page.of(list, page, pageSize);
        Map<String, Object> res = p.meta();
        res.put("status", status);
        res.put("items", p.items());
        return res;
    }

    public Map<String, Object> exhibition(long id) {
        LocalDate today = LocalDate.now();
        Map<String, Object> e = repo.list("exhibitions").stream().filter(x -> num(x.get("id")) == id).findFirst()
                .orElseThrow(() -> new HttpError(404, "Exhibition not found"));
        Map<String, Object> m = new LinkedHashMap<>(e);
        m.put("status", status(e, today));
        LocalDate start = parse(str(e.get("start_date")), LocalDate.of(2026, 1, 1));
        m.put("related", repo.list("exhibitions").stream()
                .filter(x -> num(x.get("id")) != id)
                .sorted(Comparator.comparingLong(x -> Math.abs(parse(str(x.get("start_date")), LocalDate.of(2026, 1, 1)).toEpochDay() - start.toEpochDay())))
                .limit(3)
                .map(x -> pick(x, "id", "title", "dates", "venue", "image"))
                .collect(Collectors.toList()));
        return m;
    }

    private static LocalDate parse(String s, LocalDate def) {
        try { return s.isEmpty() ? def : LocalDate.parse(s); } catch (Exception ex) { return def; }
    }

    // ------------------------------------------------------------------ galleries / halls / site blocks
    public Map<String, Object> page(String kind, long id) {
        List<Map<String, Object>> list = repo.list(kind);
        Map<String, Object> p = list.stream().filter(x -> num(x.get("id")) == id).findFirst()
                .orElseThrow(() -> new HttpError(404, "Page not found"));
        Map<String, Object> m = new LinkedHashMap<>(p);
        m.put("others", list.stream().filter(x -> num(x.get("id")) != id).map(x -> pick(x, "id", "title", "image")).collect(Collectors.toList()));
        return m;
    }

    public Map<String, Object> site() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("galleries", repo.list("galleries").stream().map(g -> pick(g, "id", "title", "image", "link")).collect(Collectors.toList()));
        m.put("halls", repo.list("halls").stream().map(h -> pick(h, "id", "title", "image")).collect(Collectors.toList()));
        m.put("admin", repo.list("admin"));
        m.put("videos", repo.list("videos"));
        m.put("servicemap", repo.raw("servicemap"));
        return m;
    }

    // ------------------------------------------------------------------ search helpers
    public List<Map<String, Object>> searchNews(String q) {
        String t = q.toLowerCase(Locale.ROOT);
        return newsSorted().stream()
                .filter(n -> (str(n.get("title")) + "\n" + str(n.get("summary")) + "\n" + str(n.get("body"))).toLowerCase(Locale.ROOT).contains(t))
                .limit(20).map(n -> pick(n, "id", "date", "title", "summary", "image")).collect(Collectors.toList());
    }

    public List<Map<String, Object>> searchExhibitions(String q) {
        String t = q.toLowerCase(Locale.ROOT);
        LocalDate today = LocalDate.now();
        return repo.list("exhibitions").stream()
                .filter(e -> (str(e.get("title")) + "\n" + str(e.get("venue")) + "\n" + str(e.get("body"))).toLowerCase(Locale.ROOT).contains(t))
                .sorted(BY_START_DESC).limit(20)
                .map(e -> { Map<String, Object> m = pick(e, "id", "title", "dates", "venue", "image"); m.put("status", status(e, today)); return m; })
                .collect(Collectors.toList());
    }

    static Map<String, Object> pick(Map<String, Object> src, String... keys) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (String k : keys) m.put(k, src.get(k));
        return m;
    }
}
