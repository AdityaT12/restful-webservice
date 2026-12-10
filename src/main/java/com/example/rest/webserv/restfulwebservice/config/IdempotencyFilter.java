package com.example.rest.webserv.restfulwebservice.config;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Safe retries for POST, following the IETF draft "The Idempotency-Key HTTP Header Field".
 * <ul>
 *   <li>Same key + same body: the first response is replayed (header {@code Idempotent-Replayed: true}).</li>
 *   <li>Same key + different body: 422.</li>
 *   <li>Same key while the first request still runs: 409.</li>
 * </ul>
 * Keys are scoped to the caller's Authorization header, so one client never sees another's response.
 * The store is in memory with a 24-hour TTL; use Redis or a table when you run several instances.
 */
public class IdempotencyFilter extends OncePerRequestFilter {

    static final String HEADER = "Idempotency-Key";
    private static final Duration TTL = Duration.ofHours(24);
    private static final int MAX_ENTRIES = 50_000;

    private record Entry(String fingerprint, Instant createdAt, boolean done, int status, String contentType,
                         byte[] body, String location) {
    }

    private final Map<String, Entry> store = new ConcurrentHashMap<>();

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"POST".equals(request.getMethod()) || request.getHeader(HEADER) == null;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String key = request.getHeader(HEADER).trim();
        if (key.isEmpty() || key.length() > 255) {
            problem(response, 400, "Bad Request", "Idempotency-Key must have 1 to 255 characters");
            return;
        }
        byte[] body = request.getInputStream().readAllBytes();
        String scope = sha256(String.valueOf(request.getHeader("Authorization")).getBytes(StandardCharsets.UTF_8));
        String storeKey = scope + ":" + request.getRequestURI() + ":" + key;
        String fingerprint = sha256(body);
        Instant now = Instant.now();
        evictExpired(now);

        Entry fresh = new Entry(fingerprint, now, false, 0, null, null, null);
        Entry existing = store.putIfAbsent(storeKey, fresh);
        if (existing != null) {
            if (!existing.fingerprint().equals(fingerprint)) {
                problem(response, 422, "Unprocessable Content", "This Idempotency-Key was used with a different request body");
            } else if (!existing.done()) {
                problem(response, 409, "Conflict", "A request with this Idempotency-Key is still in progress");
            } else {
                response.setStatus(existing.status());
                response.setHeader("Idempotent-Replayed", "true");
                if (existing.location() != null) {
                    response.setHeader("Location", existing.location());
                }
                if (existing.contentType() != null) {
                    response.setContentType(existing.contentType());
                }
                response.getOutputStream().write(existing.body());
            }
            return;
        }

        ContentCachingResponseWrapper wrapped = new ContentCachingResponseWrapper(response);
        try {
            chain.doFilter(new CachedBodyRequest(request, body), wrapped);
        } catch (IOException | ServletException | RuntimeException e) {
            store.remove(storeKey);
            throw e;
        }
        int status = wrapped.getStatus();
        if (status >= 500) {
            store.remove(storeKey); // let the client retry a server failure
        } else {
            store.put(storeKey, new Entry(fingerprint, now, true, status, wrapped.getContentType(),
                wrapped.getContentAsByteArray(), wrapped.getHeader("Location")));
        }
        wrapped.copyBodyToResponse();
    }

    private void evictExpired(Instant now) {
        if (store.size() > MAX_ENTRIES / 2) {
            store.values().removeIf(e -> e.createdAt().plus(TTL).isBefore(now));
        }
    }

    private static void problem(HttpServletResponse response, int status, String title, String detail) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.getWriter().write("{\"type\":\"about:blank\",\"title\":\"" + title + "\",\"status\":" + status
            + ",\"detail\":\"" + detail + "\"}");
    }

    private static String sha256(byte[] data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Lets the controller read a body that this filter has already read. */
    private static final class CachedBodyRequest extends HttpServletRequestWrapper {
        private final byte[] body;

        CachedBodyRequest(HttpServletRequest request, byte[] body) {
            super(request);
            this.body = body;
        }

        @Override
        public ServletInputStream getInputStream() {
            InputStream in = new ByteArrayInputStream(body);
            return new ServletInputStream() {
                @Override public int read() throws IOException { return in.read(); }
                @Override public int read(byte[] b, int off, int len) throws IOException { return in.read(b, off, len); }
                @Override public boolean isFinished() { return body.length == 0 || available() == 0; }
                @Override public boolean isReady() { return true; }
                @Override public void setReadListener(ReadListener listener) { throw new UnsupportedOperationException(); }
                @Override public int available() { try { return in.available(); } catch (IOException e) { return 0; } }
            };
        }

        @Override
        public java.io.BufferedReader getReader() {
            return new java.io.BufferedReader(new java.io.InputStreamReader(getInputStream(), StandardCharsets.UTF_8));
        }
    }
}
