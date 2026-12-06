package com.iems5731.palace.service;

import com.iems5731.palace.http.HttpError;
import com.iems5731.palace.repo.SqliteDatabase;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import static com.iems5731.palace.http.Request.str;

/** "Suggestion Feedback" (object pages) and general feedback, validated and stored in SQLite. */
public class FeedbackService {
    public static final List<String> PARTS = List.of("Image", "Object", "Information", "Object Location", "Other");
    public static final List<String> TYPES = List.of("Factual Error", "Offensive Problematic Content", "Providing Additional Information", "Other");
    static final Pattern EMAIL = Pattern.compile("^[^@\\s]{1,64}@[^@\\s]{1,255}\\.[A-Za-z]{2,}$");

    private final SqliteDatabase database;
    private final CaptchaService captcha;

    public FeedbackService(SqliteDatabase database, CaptchaService captcha) {
        this.database = database;
        this.captcha = captcha;
    }

    public Map<String, Object> submit(Map<String, Object> body, String captchaToken, String ip) throws IOException {
        String kind = str(body, "kind").isEmpty() ? "suggestion" : str(body, "kind");
        String text = str(body, "text");
        Map<String, String> errors = new LinkedHashMap<>();
        if (kind.equals("suggestion")) {
            if (!PARTS.contains(str(body, "part"))) errors.put("part", "Please select which part of the page your feedback relates to.");
            if (!TYPES.contains(str(body, "type"))) errors.put("type", "Please select the type of feedback.");
        }
        if (text.length() < 5 || text.length() > 2000) errors.put("text", "Please enter your feedback (5–2000 characters).");
        String email = str(body, "email");
        if (!email.isEmpty() && !EMAIL.matcher(email).matches()) errors.put("email", "Please enter a valid email address.");
        if (!captcha.verify(captchaToken, str(body, "captcha"))) errors.put("captcha", "The verification code is incorrect or has expired.");
        if (!errors.isEmpty()) throw new HttpError(422, "Please check the form.", errors);

        Map<String, Object> row = new LinkedHashMap<>();
        row.put("kind", kind);
        row.put("part", str(body, "part"));
        row.put("type", str(body, "type"));
        row.put("text", text);
        row.put("name", truncate(str(body, "name"), 80));
        row.put("email", email);
        row.put("page", truncate(str(body, "page"), 300));
        row.put("item_id", str(body, "item_id"));
        row.put("created_at", LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS).toString());
        row.put("ip", ip);
        row.put("id", database.addFeedback(row));
        return Map.of("ok", true, "id", row.get("id"), "message", "Thank you for your feedback!");
    }

    public List<Map<String, Object>> all() { return database.allFeedback(); }

    private static String truncate(String s, int n) { return s.length() > n ? s.substring(0, n) : s; }
}
