package com.iems5731.palace;

import com.iems5731.palace.json.Json;

import java.lang.reflect.Method;
import java.net.CookieManager;
import java.net.HttpCookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * API tests. No JUnit needed: every public method whose name starts with "test" is run.
 *
 * <pre>
 *   ./build.sh test      (or: java -cp out:out-test com.iems5731.palace.ApiTest)
 * </pre>
 * The server is started in-process on a free port with a temporary runtime folder,
 * so the tests never touch data/runtime/.
 */
@SuppressWarnings("unchecked")
public class ApiTest {
    private static App app;
    private static String base;
    private HttpClient http;
    private CookieManager cookies;

    record Res(int status, Object body, String raw) {
        Map<String, Object> map() { return (Map<String, Object>) body; }
    }

    // ------------------------------------------------------------------ helpers
    Res req(String method, String path, Object body) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(base + path));
        if (body != null) {
            b.header("Content-Type", "application/json").method(method, HttpRequest.BodyPublishers.ofString(
                    body instanceof String s ? s : Json.stringify(body)));
        } else {
            b.method(method, HttpRequest.BodyPublishers.noBody());
        }
        HttpResponse<String> r = http.send(b.build(), HttpResponse.BodyHandlers.ofString());
        String ct = r.headers().firstValue("Content-Type").orElse("");
        return new Res(r.statusCode(), ct.contains("json") ? Json.parse(r.body()) : r.body(), r.body());
    }

    Res get(String path) throws Exception { return req("GET", path, null); }

    Res post(String path, Object body) throws Exception { return req("POST", path, body); }

    String solveCaptcha() throws Exception {
        Res r = get("/api/captcha");
        check(r.status() == 200 && r.raw().contains("<svg"), "captcha svg");
        String token = cookies.getCookieStore().getCookies().stream().filter(c -> c.getName().equals("cap"))
                .map(HttpCookie::getValue).findFirst().orElseThrow();
        return app.captcha().peek(token);
    }

    static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }

    static void eq(Object expected, Object actual, String what) {
        if (expected == null ? actual != null : !String.valueOf(expected).equals(String.valueOf(actual))) {
            throw new AssertionError(what + ": expected " + expected + " but was " + actual);
        }
    }

    static long n(Object o) { return ((Number) o).longValue(); }

    // ------------------------------------------------------------------ pages
    public void testPagesRender() throws Exception {
        for (String p : List.of("/", "/visit.html", "/explore.html", "/collection_list.html", "/exhibition/whats_on.html",
                "/exhibition/list.html", "/news.html", "/about_us.html", "/about_us/departments.html",
                "/about_us/academic.html", "/about_us/icom.html", "/explore/culture", "/explore/culture.html",
                "/search.html?q=jade", "/sitemap.html",
                "/tickets.html", "/detail/326.html")) {
            Res r = get(p);
            eq(200, r.status(), p);
            check(r.raw().contains("class=\"x-header\"") && r.raw().contains("class=\"x-footer\""), p + " has header and footer");
            check(!r.raw().contains("<!--#include"), p + " includes resolved");
        }
    }

    public void test404() throws Exception {
        eq(404, get("/does-not-exist.html").status(), "unknown page");
        eq(404, get("/api/nothing").status(), "unknown api");
    }

    public void testPathTraversalBlocked() throws Exception {
        eq(404, get("/..%2fbuild.sh").status(), "encoded ../");
        eq(404, get("/css/..%2f..%2fbuild.sh").status(), "nested ../");
    }

    // ------------------------------------------------------------------ collection
    public void testFilters() throws Exception {
        Map<String, Object> f = get("/api/filters").map();
        List<Map<String, Object>> cats = (List<Map<String, Object>>) f.get("categories");
        eq(25, cats.size(), "categories");
        eq(21, ((List<?>) f.get("periods")).size(), "periods");
        eq(f.get("total"), cats.stream().mapToLong(c -> n(c.get("count"))).sum(), "category counts add up to total");
    }

    public void testCollectionsPagingAndFilter() throws Exception {
        Map<String, Object> d = get("/api/collections?pagesize=5").map();
        eq(5, ((List<?>) d.get("items")).size(), "page size");
        eq((n(d.get("total")) + 4) / 5, d.get("pages"), "page count");
        Map<String, Object> jade = get("/api/collections?category=jade&pagesize=60").map();
        check(n(jade.get("total")) > 0, "has jade");
        for (Object o : (List<?>) jade.get("items")) eq("jade", ((Map<?, ?>) o).get("category"), "jade filter");
        Map<String, Object> both = get("/api/collections?category=jade,enamels&period=qing-dynasty&pagesize=60").map();
        for (Object o : (List<?>) both.get("items")) {
            Map<?, ?> it = (Map<?, ?>) o;
            check(List.of("jade", "enamels").contains(it.get("category")) && "qing-dynasty".equals(it.get("period")), "OR within, AND across");
        }
        Map<String, Object> last = get("/api/collections?page=9999&pagesize=12").map();
        eq(last.get("pages"), last.get("page"), "page number clamped");
    }

    public void testCollectionsSearch() throws Exception {
        check(n(get("/api/collections?q=%E7%8E%89&pagesize=60").map().get("total")) > 0, "search 玉");
        eq(0, get("/api/collections?q=zzzzqqqq").map().get("total"), "no match");
        eq(0, get("/api/collections?q=%25_%27%22").map().get("total"), "wildcards are literal");
    }

    public void testColorFilter() throws Exception {
        List<Map<String, Object>> used = ((List<Map<String, Object>>) get("/api/filters").map().get("colors"))
                .stream().filter(c -> n(c.get("count")) > 0).toList();
        if (used.isEmpty()) return;
        Map<String, Object> d = get("/api/collections?color=" + used.get(0).get("hex") + "&pagesize=60").map();
        eq(used.get(0).get("count"), d.get("total"), "colour count = colour filter result");
    }

    public void testItemDetail() throws Exception {
        long id = n(((Map<?, ?>) ((List<?>) get("/api/collections?pagesize=1").map().get("items")).get(0)).get("id"));
        Res r = get("/api/collections/" + id);
        eq(200, r.status(), "detail");
        List<Map<String, Object>> rec = (List<Map<String, Object>>) r.map().get("recommendations");
        check(!rec.isEmpty() && rec.size() <= 5, "1-5 recommendations");
        check(rec.stream().noneMatch(x -> n(x.get("id")) == id), "object does not recommend itself");
        eq(404, get("/api/collections/1").status(), "missing object");
    }

    // ------------------------------------------------------------------ articles
    public void testNewsAndExhibitions() throws Exception {
        List<Map<String, Object>> news = (List<Map<String, Object>>) get("/api/news?pagesize=3").map().get("items");
        check(!news.isEmpty(), "has news");
        for (int i = 1; i < news.size(); i++) {
            check(String.valueOf(news.get(i - 1).get("date")).compareTo(String.valueOf(news.get(i).get("date"))) >= 0, "newest first");
        }
        eq(200, get("/api/news/" + news.get(0).get("id")).status(), "news detail");
        String today = LocalDate.now().toString();
        for (Object o : (List<?>) get("/api/exhibitions?status=previous&pagesize=30").map().get("items")) {
            Object end = ((Map<?, ?>) o).get("end_date");
            check(end == null || String.valueOf(end).compareTo(today) < 0, "previous ended before today");
        }
        for (Object o : (List<?>) get("/api/exhibitions?status=current&pagesize=30").map().get("items")) {
            Object end = ((Map<?, ?>) o).get("end_date");
            check(end == null || String.valueOf(end).compareTo(today) >= 0, "current has not ended");
        }
        eq(400, get("/api/exhibitions?status=bogus").status(), "bad status");
    }

    public void testSearch() throws Exception {
        Map<String, Object> r = get("/api/search?q=Palace").map();
        check(r.containsKey("collections") && r.containsKey("news") && r.containsKey("exhibitions"), "all groups");
    }

    // ------------------------------------------------------------------ feedback
    public void testFeedbackValidationAndCaptcha() throws Exception {
        Res bad = post("/api/feedback", Map.of("kind", "suggestion", "text", "hi"));
        eq(422, bad.status(), "invalid feedback");
        Map<String, Object> errs = (Map<String, Object>) bad.map().get("errors");
        check(errs.containsKey("part") && errs.containsKey("captcha"), "field errors");
        String code = solveCaptcha();
        Res ok = post("/api/feedback", Map.of("kind", "suggestion", "part", "Image", "type", "Factual Error",
                "text", "The image is upside down.", "email", "a@b.co", "captcha", code));
        eq(200, ok.status(), "valid feedback " + ok.raw());
        Res again = post("/api/feedback", Map.of("kind", "general", "text", "Second try with same code", "captcha", code));
        eq(422, again.status(), "captcha is single-use");
    }

    public void testPostRequiresJson() throws Exception {
        HttpRequest r = HttpRequest.newBuilder(URI.create(base + "/api/feedback"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("text=hi")).build();
        eq(415, http.send(r, HttpResponse.BodyHandlers.ofString()).statusCode(), "form post rejected");
        eq(400, post("/api/feedback", "{not json").status(), "broken json");
        eq(405, get("/api/feedback").status(), "GET on POST-only route");
    }

    // ------------------------------------------------------------------ tickets
    Map<String, Object> nextOpenDay() throws Exception {
        return ((List<Map<String, Object>>) get("/api/tickets/availability").map().get("days")).stream()
                .filter(d -> !Boolean.TRUE.equals(d.get("closed"))).findFirst().orElseThrow();
    }

    public void testBookingFlow() throws Exception {
        Map<String, Object> day = nextOpenDay();
        Map<String, Object> body = new java.util.HashMap<>(Map.of("date", day.get("date"), "email", "visitor@example.com",
                "captcha", solveCaptcha(), "visitors", List.of(
                        Map.of("name", "Ada Lovelace", "passport", "E1234567", "type", "adult"),
                        Map.of("name", "Tom", "passport", "E7654321", "type", "child"))));
        Res r = post("/api/bookings", body);
        eq(200, r.status(), "booking " + r.raw());
        Map<String, Object> b = r.map();
        eq(2, b.get("quantity"), "quantity");
        eq(((Map<?, ?>) day.get("prices")).get("adult"), b.get("total"), "adult pays, child free");
        String masked = String.valueOf(((Map<?, ?>) ((List<?>) b.get("visitors")).get(0)).get("passport"));
        check(masked.matches("\\w\\w\\*{4}\\w\\w"), "passport masked: " + masked);

        body.put("captcha", solveCaptcha());
        body.put("visitors", List.of(Map.of("name", "Ada again", "passport", "E1234567", "type", "adult")));
        eq(409, post("/api/bookings", body).status(), "same passport same day");

        String code = (String) b.get("code");
        eq(404, get("/api/bookings/" + code + "?email=wrong@example.com").status(), "lookup needs right email");
        eq(200, get("/api/bookings/" + code + "?email=visitor@example.com").status(), "lookup");
        eq(200, post("/api/bookings/" + code + "/cancel", Map.of("email", "visitor@example.com")).status(), "cancel");
        eq(409, post("/api/bookings/" + code + "/cancel", Map.of("email", "visitor@example.com")).status(), "cancel twice");
    }

    public void testBookingRules() throws Exception {
        Res r = post("/api/bookings", Map.of("date", LocalDate.now().toString(), "email", "x@y.com", "captcha", solveCaptcha(),
                "visitors", List.of(Map.of("name", "A", "passport", "P12345", "type", "adult"))));
        eq(422, r.status(), "same-day booking");
        check(((Map<?, ?>) r.map().get("errors")).containsKey("date"), "date error");
        List<Map<String, Object>> closed = ((List<Map<String, Object>>) get("/api/tickets/availability").map().get("days"))
                .stream().filter(d -> Boolean.TRUE.equals(d.get("closed"))).toList();
        if (!closed.isEmpty()) {
            Res c = post("/api/bookings", Map.of("date", closed.get(0).get("date"), "email", "x@y.com", "captcha", "XXXX",
                    "visitors", List.of(Map.of("name", "A", "passport", "P12345", "type", "adult"))));
            check(String.valueOf(((Map<?, ?>) c.map().get("errors")).get("date")).contains("closed"), "closed day");
        }
        List<Object> six = new ArrayList<>();
        for (int i = 0; i < 6; i++) six.add(Map.of("name", "", "passport", "1", "type", "vip"));
        Res t = post("/api/bookings", Map.of("date", nextOpenDay().get("date"), "email", "bad", "captcha", "XXXX", "visitors", six));
        eq(422, t.status(), "too many visitors");
        Map<?, ?> e = (Map<?, ?>) t.map().get("errors");
        check(e.containsKey("visitors") && e.containsKey("email"), "visitors + email errors");
    }

    public void testQuota() throws Exception {
        String date = String.valueOf(nextOpenDay().get("date"));
        stopServer();
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + runtime.resolve("palace-museum.sqlite3"));
             PreparedStatement p = c.prepareStatement("INSERT INTO bookings(code,visit_date,quantity,email,total,status,created_at) VALUES(?,?,?,?,?,?,?)")) {
            p.setString(1, "FULLDAY"); p.setString(2, date); p.setInt(3, 40000); p.setString(4, "q@q.com");
            p.setInt(5, 0); p.setString(6, "paid"); p.setString(7, ""); p.executeUpdate();
        }
        startServer();
        Res r = post("/api/bookings", Map.of("date", date, "email", "z@z.com", "captcha", solveCaptcha(),
                "visitors", List.of(Map.of("name", "Late", "passport", "LATE12345", "type", "adult"))));
        eq(409, r.status(), "sold out");
        check(String.valueOf(r.map().get("error")).contains("sold out"), "sold-out message");
    }

    public void testAdminRequiresToken() throws Exception {
        eq(401, get("/api/admin").status(), "no token");
        Res r = get("/api/admin?token=test-token");
        eq(200, r.status(), "token");
        check(r.map().containsKey("feedback"), "feedback listed");
    }

    // ------------------------------------------------------------------ runner
    private static Path root, runtime;

    static void startServer() throws Exception {
        app = new App(root, runtime, 0, "test-token");
        app.start();
        base = "http://127.0.0.1:" + app.port();
    }

    static void stopServer() { app.stop(); }

    public static void main(String[] args) throws Exception {
        root = App.findRoot(args.length > 0 ? args[0] : null);
        runtime = Files.createTempDirectory("dpm-test");
        App.setQuiet(true);
        startServer();
        int pass = 0, fail = 0;
        for (Method m : ApiTest.class.getDeclaredMethods()) {
            if (!m.getName().startsWith("test")) continue;
            ApiTest t = new ApiTest();
            t.cookies = new CookieManager();
            t.http = HttpClient.newBuilder().cookieHandler(t.cookies).build();
            try {
                m.invoke(t);
                pass++;
                System.out.println("  ok    " + m.getName());
            } catch (java.lang.reflect.InvocationTargetException e) {
                fail++;
                System.out.println("  FAIL  " + m.getName() + ": " + e.getCause());
            }
        }
        stopServer();
        System.out.println((fail == 0 ? "OK" : "FAILED") + " — " + pass + " passed, " + fail + " failed");
        System.exit(fail == 0 ? 0 : 1);
    }
}
