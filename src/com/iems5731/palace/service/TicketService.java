package com.iems5731.palace.service;

import com.iems5731.palace.http.HttpError;
import com.iems5731.palace.repo.ContentRepository;
import com.iems5731.palace.repo.JsonFileStore;

import java.io.IOException;
import java.security.SecureRandom;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static com.iems5731.palace.http.Request.str;

/**
 * Demo ticket booking with the museum's real rules: closed on Mondays (except holidays) and on
 * listed days, no same-day sales, a 7-day booking window, 40,000 visitors per day, up to 5
 * visitors per order and one ticket per passport per day.
 */
public class TicketService {
    public static final int DAILY_QUOTA = 40000;
    public static final int MAX_PER_ORDER = 5;
    public static final int WINDOW_DAYS = 7;
    private static final List<String> KINDS = List.of("adult", "concession", "child");

    private final JsonFileStore store;
    private final CaptchaService captcha;
    private final Set<String> openDays = new HashSet<>(), closedDays = new HashSet<>();
    private final SecureRandom rnd = new SecureRandom();
    private final Object bookingLock = new Object();

    public TicketService(ContentRepository repo, JsonFileStore store, CaptchaService captcha) {
        this.store = store;
        this.captcha = captcha;
        for (Map<String, Object> c : repo.list("calendar")) {
            ("open".equals(c.get("kind")) ? openDays : closedDays).add(str(c, "day"));
        }
    }

    public boolean isClosed(LocalDate d) {
        if (closedDays.contains(d.toString())) return true;
        return d.getDayOfWeek() == DayOfWeek.MONDAY && !openDays.contains(d.toString());
    }

    public static int price(LocalDate d, String kind) {
        int base = d.getMonthValue() >= 4 && d.getMonthValue() <= 10 ? 60 : 40;
        return switch (kind) {
            case "concession" -> base / 2;
            case "child" -> 0;
            default -> base;
        };
    }

    private int sold(LocalDate d) {
        int n = 0;
        for (Map<String, Object> b : store.all()) {
            if (d.toString().equals(b.get("visit_date")) && "paid".equals(b.get("status"))) n += ((Number) b.get("quantity")).intValue();
        }
        return n;
    }

    public Map<String, Object> availability() {
        LocalDate today = LocalDate.now();
        List<Map<String, Object>> days = new ArrayList<>();
        for (int i = 1; i <= WINDOW_DAYS; i++) {
            LocalDate d = today.plusDays(i);
            boolean closed = isClosed(d);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("date", d.toString());
            m.put("weekday", d.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.ENGLISH));
            m.put("closed", closed);
            m.put("remaining", closed ? 0 : Math.max(0, DAILY_QUOTA - sold(d)));
            m.put("season", d.getMonthValue() >= 4 && d.getMonthValue() <= 10 ? "high" : "low");
            m.put("prices", Map.of("adult", price(d, "adult"), "concession", price(d, "concession"), "child", price(d, "child")));
            days.add(m);
        }
        return Map.of("quota", DAILY_QUOTA, "days", days, "max_per_order", MAX_PER_ORDER);
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> book(Map<String, Object> body, String captchaToken) throws IOException {
        Map<String, String> errors = new LinkedHashMap<>();
        LocalDate today = LocalDate.now(), d = null;
        try { d = LocalDate.parse(str(body, "date")); } catch (Exception ignored) { /* reported below */ }
        if (d == null) errors.put("date", "Please choose a visit date.");
        else if (!d.isAfter(today)) errors.put("date", "Tickets are not sold for the day of your visit. Please book in advance.");
        else if (d.isAfter(today.plusDays(WINDOW_DAYS))) errors.put("date", "Tickets can be booked up to " + WINDOW_DAYS + " days in advance.");
        else if (isClosed(d)) errors.put("date", "The Palace Museum is closed on this day.");

        List<Map<String, Object>> visitors = new ArrayList<>();
        Object vs = body.get("visitors");
        if (vs instanceof List<?> l && !l.isEmpty() && l.size() <= MAX_PER_ORDER) {
            for (Object o : l) visitors.add(o instanceof Map ? (Map<String, Object>) o : new LinkedHashMap<>());
        } else {
            errors.put("visitors", "Please add 1–" + MAX_PER_ORDER + " visitors.");
        }
        Set<String> passports = new HashSet<>();
        List<Map<String, Object>> clean = new ArrayList<>();
        for (int i = 0; i < visitors.size(); i++) {
            Map<String, Object> v = visitors.get(i);
            String name = str(v, "name"), doc = str(v, "passport").replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
            String kind = str(v, "type").isEmpty() ? "adult" : str(v, "type");
            if (name.isEmpty() || name.length() > 60) errors.put("visitors." + i + ".name", "Name is required.");
            if (!doc.matches("[A-Z0-9]{5,20}")) errors.put("visitors." + i + ".passport", "Passport / ID number: 5–20 letters or digits.");
            else if (!passports.add(doc)) errors.put("visitors." + i + ".passport", "Each visitor needs a different passport / ID number.");
            if (!KINDS.contains(kind)) errors.put("visitors." + i + ".type", "Unknown ticket type.");
            Map<String, Object> c = new LinkedHashMap<>();
            c.put("name", name);
            c.put("passport", doc);
            c.put("type", kind);
            clean.add(c);
        }
        String email = str(body, "email");
        if (!FeedbackService.EMAIL.matcher(email).matches()) errors.put("email", "Please enter a valid email address.");
        if (!captcha.verify(captchaToken, str(body, "captcha"))) errors.put("captcha", "The verification code is incorrect or has expired.");
        if (!errors.isEmpty()) throw new HttpError(422, "Please check the form.", errors);

        synchronized (bookingLock) {   // quota check and insert are one atomic step
            if (sold(d) + clean.size() > DAILY_QUOTA) throw new HttpError(409, "Tickets for this day are sold out.");
            for (Map<String, Object> b : store.all()) {
                if (!d.toString().equals(b.get("visit_date")) || !"paid".equals(b.get("status"))) continue;
                for (Map<String, Object> v : (List<Map<String, Object>>) b.get("visitors")) {
                    if (passports.contains(v.get("passport"))) throw new HttpError(409, "One of these visitors already has a ticket for this day.");
                }
            }
            int total = 0;
            for (Map<String, Object> v : clean) {
                int p = price(d, (String) v.get("type"));
                v.put("price", p);
                total += p;
            }
            String code = "PM" + d.format(DateTimeFormatter.ofPattern("MMdd")) + String.format("%06X", rnd.nextInt(0x1000000));
            Map<String, Object> b = new LinkedHashMap<>();
            b.put("code", code);
            b.put("visit_date", d.toString());
            b.put("quantity", clean.size());
            b.put("email", email);
            b.put("total", total);
            b.put("status", "paid");
            b.put("created_at", LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS).toString());
            b.put("visitors", clean);
            store.add(b);
            return publicView(b);
        }
    }

    private Map<String, Object> find(String code, String email) {
        for (Map<String, Object> b : store.all()) {
            if (code.equalsIgnoreCase(str(b, "code")) && email.trim().equalsIgnoreCase(str(b, "email"))) return b;
        }
        throw new HttpError(404, "No booking found for this code and email.");
    }

    public Map<String, Object> lookup(String code, String email) { return publicView(find(code, email)); }

    public Map<String, Object> cancel(String code, String email) throws IOException {
        synchronized (bookingLock) {
            Map<String, Object> b = find(code, email);
            if (!"paid".equals(b.get("status"))) throw new HttpError(409, "This booking has already been cancelled.");
            if (!LocalDate.parse(str(b, "visit_date")).isAfter(LocalDate.now())) {
                throw new HttpError(409, "Bookings can only be cancelled before the day of the visit.");
            }
            b.put("status", "cancelled");
            store.save();
            return Map.of("ok", true, "code", b.get("code"), "status", "cancelled");
        }
    }

    /** Copy of a booking with passport numbers masked (AB****89). */
    @SuppressWarnings("unchecked")
    private Map<String, Object> publicView(Map<String, Object> b) {
        Map<String, Object> m = new LinkedHashMap<>(b);
        List<Map<String, Object>> vs = new ArrayList<>();
        for (Map<String, Object> v : (List<Map<String, Object>>) b.get("visitors")) {
            Map<String, Object> c = new LinkedHashMap<>(v);
            String p = str(v, "passport");
            c.put("passport", p.length() >= 4 ? p.substring(0, 2) + "****" + p.substring(p.length() - 2) : "****");
            vs.add(c);
        }
        m.put("visitors", vs);
        return m;
    }

    public List<Map<String, Object>> all() { return store.all(); }
}
