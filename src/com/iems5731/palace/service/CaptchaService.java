package com.iems5731.palace.service;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-side verification codes. The browser only receives an SVG picture and an opaque
 * token (HttpOnly cookie); the answer stays in server memory, is single-use and expires
 * after 10 minutes.
 */
public class CaptchaService {
    public static final long TTL_MS = 10 * 60 * 1000;
    private static final String CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final String[] INK = {"#9d0e00", "#5b3a1e", "#333333", "#7a5a2f"};

    private record Entry(String code, long created) {}

    public record Captcha(String token, String svg) {}

    private final Map<String, Entry> store = new ConcurrentHashMap<>();
    private final SecureRandom rnd = new SecureRandom();

    public Captcha create() {
        long now = System.currentTimeMillis();
        store.entrySet().removeIf(e -> now - e.getValue().created() > TTL_MS);
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < 4; i++) code.append(CHARS.charAt(rnd.nextInt(CHARS.length())));
        byte[] t = new byte[16];
        rnd.nextBytes(t);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(t);
        store.put(token, new Entry(code.toString(), now));
        return new Captcha(token, svg(code.toString()));
    }

    private String svg(String code) {
        int w = 120, h = 44;
        StringBuilder b = new StringBuilder();
        b.append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"").append(w).append("\" height=\"").append(h)
                .append("\" viewBox=\"0 0 ").append(w).append(' ').append(h).append("\"><rect width=\"").append(w)
                .append("\" height=\"").append(h).append("\" fill=\"#f3efe6\"/>");
        for (int i = 0; i < 6; i++) {
            b.append(String.format("<line x1=\"%d\" y1=\"%d\" x2=\"%d\" y2=\"%d\" stroke=\"rgb(%d,%d,%d)\" stroke-width=\"1\"/>",
                    rnd.nextInt(w), rnd.nextInt(h), rnd.nextInt(w), rnd.nextInt(h),
                    120 + rnd.nextInt(80), 100 + rnd.nextInt(80), 90 + rnd.nextInt(70)));
        }
        for (int i = 0; i < code.length(); i++) {
            int x = 14 + i * 26 + rnd.nextInt(7) - 3, y = 31 + rnd.nextInt(9) - 4, rot = rnd.nextInt(51) - 25;
            b.append(String.format("<text x=\"%d\" y=\"%d\" font-family=\"Georgia,serif\" font-size=\"26\" font-weight=\"bold\" "
                    + "fill=\"%s\" transform=\"rotate(%d %d %d)\">%c</text>", x, y, INK[rnd.nextInt(INK.length)], rot, x + 8, y - 9, code.charAt(i)));
        }
        for (int i = 0; i < 25; i++) {
            b.append(String.format("<circle cx=\"%d\" cy=\"%d\" r=\"1\" fill=\"#8a7a60\"/>", rnd.nextInt(w), rnd.nextInt(h)));
        }
        return b.append("</svg>").toString();
    }

    /** Checks and consumes the code (a code can be used only once, right or wrong). */
    public boolean verify(String token, String answer) {
        if (token == null || answer == null || answer.isBlank()) return false;
        Entry e = store.remove(token);
        if (e == null || System.currentTimeMillis() - e.created() > TTL_MS) return false;
        return MessageDigest.isEqual(e.code().getBytes(StandardCharsets.UTF_8),
                answer.trim().toUpperCase().getBytes(StandardCharsets.UTF_8));
    }

    /** For automated tests only. */
    public String peek(String token) {
        Entry e = store.get(token);
        return e == null ? null : e.code();
    }
}
