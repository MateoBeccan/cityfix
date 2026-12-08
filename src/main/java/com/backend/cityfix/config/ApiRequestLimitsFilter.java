package com.backend.cityfix.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

public class ApiRequestLimitsFilter extends OncePerRequestFilter {
    private static final int MAX_BODY_BYTES = 16 * 1024;
    private static final int MAX_CLIENTS = 4096;
    private static final long WINDOW = TimeUnit.MINUTES.toNanos(1);

    private final Map<String, Integer> requests = new HashMap<>();
    private long windowStart = System.nanoTime();

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().substring(request.getContextPath().length()).startsWith("/api/") || "OPTIONS".equals(request.getMethod());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        boolean credentials = "POST".equals(request.getMethod())
                && (path.equals("/api/auth/login") || path.equals("/api/auth/register")
                    || path.equals("/api/demo/sessions"));
        long retryAfter = retryAfter(request.getRemoteAddr(), credentials);
        if (retryAfter > 0) {
            response.setHeader("Retry-After", Long.toString(retryAfter));
            ApiError.RATE_LIMITED.write(response);
        } else if (request.getContentLengthLong() > MAX_BODY_BYTES) {
            ApiError.INVALID_INPUT.write(response);
        } else {
            chain.doFilter(new LimitedBodyRequest(request), response);
        }
    }

    private synchronized long retryAfter(String address, boolean credentials) {
        long elapsed = System.nanoTime() - windowStart;
        if (elapsed >= WINDOW) {
            requests.clear();
            windowStart = System.nanoTime();
            elapsed = 0;
        }
        String key = credentials ? "auth:" + address : address;
        Integer count = requests.get(key);
        if ((count == null && requests.size() >= MAX_CLIENTS) || (count != null && count >= (credentials ? 20 : 100))) {
            return 1 + TimeUnit.NANOSECONDS.toSeconds(WINDOW - elapsed);
        }
        requests.put(key, count == null ? 1 : count + 1);
        return 0;
    }

    private static class LimitedBodyRequest extends HttpServletRequestWrapper {
        LimitedBodyRequest(HttpServletRequest request) {
            super(request);
        }

        @Override
        public ServletInputStream getInputStream() throws IOException {
            ServletInputStream input = super.getInputStream();
            return new ServletInputStream() {
                private int remaining = MAX_BODY_BYTES;

                @Override
                public int read() throws IOException {
                    int next = input.read();
                    if (next != -1 && remaining-- == 0) {
                        throw new IOException("Solicitud demasiado grande");
                    }
                    return next;
                }

                @Override
                public boolean isFinished() {
                    return input.isFinished();
                }

                @Override
                public boolean isReady() {
                    return input.isReady();
                }

                @Override
                public void setReadListener(ReadListener listener) {
                    input.setReadListener(listener);
                }

                @Override
                public void close() throws IOException {
                    input.close();
                }
            };
        }
    }
}
