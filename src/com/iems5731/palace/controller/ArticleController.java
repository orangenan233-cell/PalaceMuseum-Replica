package com.iems5731.palace.controller;

import com.iems5731.palace.http.Router;
import com.iems5731.palace.service.ArticleService;
import com.iems5731.palace.service.CollectionService;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** News, exhibitions, galleries, period halls, shared site blocks and site-wide search. */
public class ArticleController {
    private final ArticleService articles;
    private final CollectionService collections;

    public ArticleController(ArticleService articles, CollectionService collections) {
        this.articles = articles;
        this.collections = collections;
    }

    public void register(Router r) {
        r.get("/api/news", req -> articles.newsList(req.intParam("page", 1, 1, 100000), req.intParam("pagesize", 6, 1, 30)));
        r.get("/api/news/(\\d+)", req -> articles.news(Long.parseLong(req.group(1))));
        r.get("/api/exhibitions", req -> articles.exhibitions(req.param("status", "current"),
                req.intParam("page", 1, 1, 100000), req.intParam("pagesize", 6, 1, 30)));
        r.get("/api/exhibitions/(\\d+)", req -> articles.exhibition(Long.parseLong(req.group(1))));
        r.get("/api/(galleries|halls)/(\\d+)", req -> articles.page(req.group(1), Long.parseLong(req.group(2))));
        r.get("/api/site", req -> articles.site());
        r.get("/api/search", req -> {
            String q = req.param("q", "").trim();
            if (q.length() > 60) q = q.substring(0, 60);
            String type = req.param("type", "all");
            Map<String, Object> res = new LinkedHashMap<>();
            res.put("q", q);
            if (q.isEmpty()) {
                res.put("collections", Map.of("total", 0, "items", List.of()));
                res.put("news", List.of());
                res.put("exhibitions", List.of());
                return res;
            }
            if (type.equals("all") || type.equals("collection")) {
                res.put("collections", collections.search(new CollectionService.Query(List.of(), List.of(), List.of(), q,
                        req.intParam("page", 1, 1, 100000), req.intParam("pagesize", 12, 1, 60))));
            }
            if (type.equals("all") || type.equals("news")) res.put("news", articles.searchNews(q));
            if (type.equals("all") || type.equals("exhibition")) res.put("exhibitions", articles.searchExhibitions(q));
            return res;
        });
    }
}
