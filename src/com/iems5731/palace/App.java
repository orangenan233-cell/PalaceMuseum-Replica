package com.iems5731.palace;

import com.iems5731.palace.controller.ArticleController;
import com.iems5731.palace.controller.CollectionController;
import com.iems5731.palace.controller.FormController;
import com.iems5731.palace.controller.PageController;
import com.iems5731.palace.http.HttpError;
import com.iems5731.palace.http.Request;
import com.iems5731.palace.http.Response;
import com.iems5731.palace.http.Router;
import com.iems5731.palace.repo.ContentRepository;
import com.iems5731.palace.repo.JsonFileStore;
import com.iems5731.palace.service.ArticleService;
import com.iems5731.palace.service.CaptchaService;
import com.iems5731.palace.service.CollectionService;
import com.iems5731.palace.service.FeedbackService;
import com.iems5731.palace.service.TicketService;
import com.iems5731.palace.web.StaticFiles;
import com.iems5731.palace.web.TemplateEngine;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.concurrent.Executors;

/**
 * The Palace Museum — high-fidelity replica (IEMS5731 group project).
 *
 * <p>Layered like a typical Java web application:
 * <ul>
 *   <li>controller — maps URLs to service calls (PageController, CollectionController, ...)</li>
 *   <li>service — business rules (filters and search, ticket quota, captcha, validation)</li>
 *   <li>repo — data access (read-only content from data/site-data.json, feedback and bookings in data/runtime/)</li>
 *   <li>http / web — the HTTP plumbing on top of the JDK's built-in com.sun.net.httpserver</li>
 * </ul>
 * No third-party libraries: run with {@code java -jar dpm-replica.jar} (Java 17+).
 */
public class App {
    public static final String VERSION = "1.0";

    private final HttpServer server;
    private final Router router = new Router();
    private final StaticFiles statics;
    private final PageController pages;
    private final CaptchaService captcha = new CaptchaService();

    public App(Path root, Path runtimeDir, int port, String adminToken) throws IOException {
        ContentRepository content = new ContentRepository(root.resolve("data/site-data.json"));
        JsonFileStore feedbackStore = new JsonFileStore(runtimeDir.resolve("feedback.json"));
        JsonFileStore bookingStore = new JsonFileStore(runtimeDir.resolve("bookings.json"));

        CollectionService collections = new CollectionService(content);
        ArticleService articles = new ArticleService(content);
        FeedbackService feedback = new FeedbackService(feedbackStore, captcha);
        TicketService tickets = new TicketService(content, bookingStore, captcha);

        TemplateEngine views = new TemplateEngine(root.resolve("templates"), root.resolve("static"));
        statics = new StaticFiles(root.resolve("static"));
        pages = new PageController(views);

        new CollectionController(collections).register(router);
        new ArticleController(articles, collections).register(router);
        new FormController(captcha, feedback, tickets, adminToken).register(router);
        pages.register(router);

        server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 64);
        server.setExecutor(Executors.newFixedThreadPool(16));
        server.createContext("/", this::handle);
    }

    public CaptchaService captcha() { return captcha; }

    public int port() { return server.getAddress().getPort(); }

    public void start() { server.start(); }

    public void stop() { server.stop(0); }

    private void handle(HttpExchange ex) {
        Request req = null;
        boolean api = ex.getRequestURI().getRawPath().startsWith("/api/");
        try {
            req = new Request(ex);
            Router.Match m = router.find(req.method(), req.path());
            if (m != null) {
                req.setMatch(m.matcher());
                Object result = m.route().handler().handle(req);
                if (result != null) Response.json(ex, 200, result);
            } else if (api) {
                throw new HttpError(404, "Unknown API endpoint");
            } else if (!("GET".equals(req.method()) || "HEAD".equals(req.method()))) {
                throw new HttpError(405, "Method not allowed");
            } else if (!statics.serve(ex, req.path())) {
                pages.notFound(req);
            }
            log(ex, req.path());
        } catch (HttpError e) {
            try {
                Response.json(ex, e.status(), Map.of("error", e.getMessage(), "errors", e.errors()));
            } catch (IOException ignored) { /* client went away */ }
            log(ex, req == null ? "?" : req.path());
        } catch (Exception e) {
            e.printStackTrace();
            try {
                Response.json(ex, 500, Map.of("error", "Internal server error", "detail", String.valueOf(e.getMessage())));
            } catch (IOException ignored) { /* client went away */ }
        }
    }

    private static boolean quiet = false;

    private static void log(HttpExchange ex, String path) {
        if (quiet || path.matches(".*\\.(css|js|png|jpe?g|svg|ttf|ico|gif|woff2?)$")) return;
        System.out.printf("%s  %s %s -> %d%n", LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")),
                ex.getRequestMethod(), path, ex.getResponseCode());
    }

    public static void setQuiet(boolean q) { quiet = q; }

    /** The project folder: the working directory, or the folder that contains the jar. */
    static Path findRoot(String explicit) {
        if (explicit != null) return Path.of(explicit).toAbsolutePath().normalize();
        Path cwd = Path.of("").toAbsolutePath();
        if (Files.isDirectory(cwd.resolve("templates"))) return cwd;
        try {
            Path jar = Path.of(App.class.getProtectionDomain().getCodeSource().getLocation().toURI()).getParent();
            for (Path p = jar; p != null; p = p.getParent()) {
                if (Files.isDirectory(p.resolve("templates"))) return p;
            }
        } catch (Exception ignored) { /* fall through */ }
        return cwd;
    }

    public static void main(String[] args) throws Exception {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8000"));
        boolean portGiven = System.getenv("PORT") != null, open = false;
        String rootArg = null;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--port" -> { port = Integer.parseInt(args[++i]); portGiven = true; }
                case "--root" -> rootArg = args[++i];
                case "--open" -> open = true;
                case "--help", "-h" -> {
                    System.out.println("Usage: java -jar dpm-replica.jar [--port 8000] [--open] [--root <project folder>]");
                    return;
                }
                default -> { /* ignore */ }
            }
        }
        Path root = findRoot(rootArg);
        if (!Files.isRegularFile(root.resolve("data/site-data.json"))) {
            System.err.println("Cannot find data/site-data.json under " + root);
            System.err.println("Run the jar from the project folder, or pass --root <project folder>.");
            System.exit(1);
        }
        String token = System.getenv().getOrDefault("DPM_ADMIN_TOKEN", "iems5731");
        App app = null;
        // If 8000 is busy (another program, or the site is already running) try the next ports.
        for (int p = port; app == null && p < port + (portGiven ? 1 : 20); p++) {
            try {
                app = new App(root, root.resolve("data/runtime"), p, token);
            } catch (java.net.BindException e) {
                System.out.println("Port " + p + " is in use" + (portGiven ? "." : ", trying " + (p + 1) + " ..."));
            }
        }
        if (app == null) {
            System.err.println("No free port. Try: java -jar dpm-replica.jar --port 9000");
            System.exit(1);
        }
        app.start();
        String url = "http://127.0.0.1:" + app.port() + "/";
        System.out.println();
        System.out.println("The Palace Museum replica " + VERSION + " (Java " + Runtime.version().feature() + ")");
        System.out.println("Running at " + url + "   (close this window or press Ctrl+C to stop)");
        System.out.println("Admin view: " + url + "admin.html  (token: " + token + ")");
        System.out.println("Project folder: " + root);
        System.out.println();
        if (open) openBrowser(url);
    }

    /** Opens the default browser on Windows, macOS or Linux; prints the URL if that is not possible. */
    static void openBrowser(String url) {
        String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
        String[] cmd = os.contains("win") ? new String[]{"rundll32", "url.dll,FileProtocolHandler", url}
                : os.contains("mac") ? new String[]{"open", url}
                : new String[]{"xdg-open", url};
        try {
            new ProcessBuilder(cmd).inheritIO().start();
        } catch (IOException e) {
            System.out.println("Open " + url + " in your browser.");
        }
    }
}
