package com.iems5731.palace.controller;

import com.iems5731.palace.http.Router;
import com.iems5731.palace.service.CollectionService;

/** /api/filters, /api/collections, /api/collections/highlights, /api/collections/{id} */
public class CollectionController {
    private final CollectionService service;

    public CollectionController(CollectionService service) { this.service = service; }

    public void register(Router r) {
        r.get("/api/filters", req -> service.filters());
        r.get("/api/collections/highlights", req -> service.highlights());
        r.get("/api/collections/(\\d+)", req -> service.detail(Long.parseLong(req.group(1))));
        r.get("/api/collections", req -> service.search(new CollectionService.Query(
                req.listParam("category"), req.listParam("period"), req.listParam("color"),
                req.param("q", req.param("keyword", "")),
                req.intParam("page", req.intParam("p", 1, 1, 100000), 1, 100000),
                req.intParam("pagesize", 12, 1, 60))));
    }
}
