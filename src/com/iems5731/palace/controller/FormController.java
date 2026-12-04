package com.iems5731.palace.controller;

import com.iems5731.palace.http.HttpError;
import com.iems5731.palace.http.Request;
import com.iems5731.palace.http.Response;
import com.iems5731.palace.http.Router;
import com.iems5731.palace.service.CaptchaService;
import com.iems5731.palace.service.FeedbackService;
import com.iems5731.palace.service.TicketService;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;

/** Verification codes, feedback, ticket booking and the token-protected admin view. */
public class FormController {
    private final CaptchaService captcha;
    private final FeedbackService feedback;
    private final TicketService tickets;
    private final String adminToken;

    public FormController(CaptchaService captcha, FeedbackService feedback, TicketService tickets, String adminToken) {
        this.captcha = captcha;
        this.feedback = feedback;
        this.tickets = tickets;
        this.adminToken = adminToken;
    }

    public void register(Router r) {
        r.get("/api/captcha", req -> {
            CaptchaService.Captcha c = captcha.create();
            Response.send(req.exchange(), 200, c.svg().getBytes(StandardCharsets.UTF_8), "image/svg+xml; charset=utf-8", Map.of(
                    "Cache-Control", "no-store",
                    "Set-Cookie", "cap=" + c.token() + "; Path=/; HttpOnly; SameSite=Lax; Max-Age=600"));
            return null;
        });
        r.post("/api/feedback", req -> feedback.submit(req.json(), req.cookie("cap"), req.clientIp()));

        r.get("/api/tickets/availability", req -> tickets.availability());
        r.post("/api/bookings", req -> tickets.book(req.json(), req.cookie("cap")));
        r.get("/api/bookings/([A-Za-z0-9]+)", req -> tickets.lookup(req.group(1), req.param("email", "")));
        r.post("/api/bookings/([A-Za-z0-9]+)/cancel", req -> tickets.cancel(req.group(1), Request.str(req.json(), "email")));

        r.get("/api/admin", req -> {
            String tok = req.param("token", req.header("X-Admin-Token"));
            if (!MessageDigest.isEqual(tok.getBytes(StandardCharsets.UTF_8), adminToken.getBytes(StandardCharsets.UTF_8))) {
                throw new HttpError(401, "Admin token required.");
            }
            var bookings = tickets.all();
            Map<String, Integer> perDay = new java.util.TreeMap<>();
            for (var b : bookings) {
                if ("paid".equals(b.get("status"))) perDay.merge(String.valueOf(b.get("visit_date")), ((Number) b.get("quantity")).intValue(), Integer::sum);
            }
            var stats = perDay.entrySet().stream().map(e -> Map.of("visit_date", e.getKey(), "sold", e.getValue())).toList();
            var fb = new java.util.ArrayList<>(feedback.all());
            java.util.Collections.reverse(fb);
            var bk = new java.util.ArrayList<>(bookings);
            java.util.Collections.reverse(bk);
            return Map.of("feedback", fb, "bookings", bk, "stats", stats);
        });
    }
}
