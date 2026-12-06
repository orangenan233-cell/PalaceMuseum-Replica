package com.iems5731.palace.controller;

import com.iems5731.palace.http.Request;
import com.iems5731.palace.http.Response;
import com.iems5731.palace.http.Router;
import com.iems5731.palace.web.TemplateEngine;

/**
 * HTML pages. URLs keep the original site's shape, e.g. /Jade/64014.html for a collection object
 * or /exhibition/details/148648.html. The page shell is rendered here; data is loaded by the
 * page's JavaScript from the JSON API.
 */
public class PageController {
    private static final String[][] PAGES = {
            // regex, template, active nav item
            {"/(index\\.html)?", "index.html", "home"},
            {"/visit\\.html", "visit.html", "visit"},
            {"/explore\\.html", "explore.html", "explore"},
            // FIX: implement the two original destinations used by the Explore More links.
            {"/explore/build_maps\\.html", "explore_build_maps.html", "explore"},
            {"/explore/culture(?:\\.html)?", "explore_culture.html", "explore"},
            {"/collection_list\\.html", "collection_list.html", "collection"},
            {"/exhibition/whats_on\\.html", "whats_on.html", "whatson"},
            {"/exhibition/list\\.html", "exhibition_list.html", "whatson"},
            {"/exhibition/details/\\d+\\.html", "exhibition_detail.html", "whatson"},
            {"/news\\.html", "news.html", "whatson"},
            {"/news/detail/\\d+\\.html", "news_detail.html", "whatson"},
            // FIX: split Gallery and Period Hall details so each can match its original layout.
            {"/galleries/details/\\d+\\.html", "gallery_detail.html", "whatson"},
            {"/hallsinfo/\\d+\\.html", "hall_detail.html", "whatson"},
            {"/article/halls/list\\.html", "halls.html", "whatson"},
            {"/about_us\\.html", "about_us.html", "about"},
            {"/about_us/departments\\.html", "about_departments.html", "about"},
            {"/about_us/academic\\.html", "about_academic.html", "about"},
            {"/about_us/(icom\\.html|101\\.html)", "about_icom.html", "about"},
            // FIX: preserve the original search-result URL used by the Palace Museum site.
            {"/searchs/keywords\\.html", "search.html", ""},
            {"/search\\.html", "search.html", ""},
            {"/sitemap\\.html", "sitemap.html", ""},
            {"/tickets\\.html", "tickets.html", "visit"},
            {"/detail/(304|326|327)\\.html", "info.html", ""},
            {"/admin\\.html", "admin.html", ""},
            // collection object detail: /<Category>/<id>.html (must stay last)
            {"/[A-Za-z_]+/\\d+\\.html", "collection_detail.html", "collection"},
    };

    private final TemplateEngine views;

    public PageController(TemplateEngine views) { this.views = views; }

    public void register(Router r) {
        for (String[] p : PAGES) {
            String template = p[1], nav = p[2];
            r.get(p[0], (Request req) -> {
                Response.html(req.exchange(), 200, views.render(template, nav, req.path()));
                return null;
            });
        }
    }

    public void notFound(Request req) throws java.io.IOException {
        Response.html(req.exchange(), 404, views.render("404.html", "", req.path()));
    }
}
