package com.iems5731.palace.http;

import java.util.LinkedHashMap;
import java.util.Map;

/** An error that becomes a JSON response: {"error": message, "errors": {field: message}}. */
public class HttpError extends RuntimeException {
    private final int status;
    private final Map<String, String> errors;

    public HttpError(int status, String message) {
        this(status, message, new LinkedHashMap<>());
    }

    public HttpError(int status, String message, Map<String, String> errors) {
        super(message);
        this.status = status;
        this.errors = errors;
    }

    public int status() { return status; }

    public Map<String, String> errors() { return errors; }
}
