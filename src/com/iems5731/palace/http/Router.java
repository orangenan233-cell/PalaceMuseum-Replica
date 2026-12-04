package com.iems5731.palace.http;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Maps (HTTP method, path regex) to a handler. The first matching route wins. */
public class Router {

    /** Returns an object to send as JSON, or {@code null} if the handler wrote the response itself. */
    @FunctionalInterface
    public interface Handler {
        Object handle(Request req) throws Exception;
    }

    public record Route(String method, Pattern pattern, Handler handler) {}

    public record Match(Route route, Matcher matcher) {}

    private final List<Route> routes = new ArrayList<>();

    public Router get(String regex, Handler h) { return add("GET", regex, h); }

    public Router post(String regex, Handler h) { return add("POST", regex, h); }

    public Router add(String method, String regex, Handler h) {
        routes.add(new Route(method, Pattern.compile("^" + regex + "/?$"), h));
        return this;
    }

    /**
     * Finds the route for a request. Throws 405 if the path exists for another method;
     * returns {@code null} if no route matches the path at all.
     */
    public Match find(String method, String path) {
        String m = "HEAD".equals(method) ? "GET" : method;
        boolean pathExists = false;
        for (Route r : routes) {
            Matcher mt = r.pattern().matcher(path);
            if (!mt.matches()) continue;
            pathExists = true;
            if (r.method().equals(m)) return new Match(r, mt);
        }
        if (pathExists) throw new HttpError(405, "Method not allowed");
        return null;
    }
}
