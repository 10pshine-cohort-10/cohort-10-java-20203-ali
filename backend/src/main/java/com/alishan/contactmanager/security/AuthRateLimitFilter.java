package com.alishan.contactmanager.security;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Expiry;
import com.github.benmanes.caffeine.cache.Ticker;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicBoolean;

public class AuthRateLimitFilter extends OncePerRequestFilter {

    private static final int LOGIN_LIMIT = 5;
    private static final int REGISTER_LIMIT = 3;
    private static final int WINDOW_SECONDS = 60;

    private static final String LOGIN_PATH = "/api/auth/login";
    private static final String REGISTER_PATH = "/api/auth/register";

    private final Cache<String, Integer> attempts;

    public AuthRateLimitFilter() {
        this(Ticker.systemTicker());
    }

    AuthRateLimitFilter(Ticker ticker) {

        this.attempts = Caffeine.newBuilder()
                .maximumSize(10_000)
                .ticker(ticker)
                .expireAfter(new Expiry<String, Integer>() {

                    @Override
                    public long expireAfterCreate(
                            String key,
                            Integer value,
                            long currentTime) {

                        return Duration.ofSeconds(
                                WINDOW_SECONDS).toNanos();
                    }

                    @Override
                    public long expireAfterUpdate(
                            String key,
                            Integer value,
                            long currentTime,
                            long currentDuration) {

                        return currentDuration;
                    }

                    @Override
                    public long expireAfterRead(
                            String key,
                            Integer value,
                            long currentTime,
                            long currentDuration) {

                        return currentDuration;
                    }
                })
                .build();
    }

    @Override
    protected boolean shouldNotFilter(
            HttpServletRequest request) {

        String path = request.getServletPath();

        return !"POST".equals(request.getMethod())
                || (!LOGIN_PATH.equals(path)
                && !REGISTER_PATH.equals(path));
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        String path = request.getServletPath();

        int limit = LOGIN_PATH.equals(path)
                ? LOGIN_LIMIT
                : REGISTER_LIMIT;

        String key = request.getRemoteAddr() + ":" + path;

        AtomicBoolean allowed = new AtomicBoolean(false);

        attempts.asMap().compute(key, (ignored, count) -> {

            int current = count == null ? 0 : count;

            if (current >= limit) {
                return count;
            }

            allowed.set(true);

            return current + 1;
        });

        if (!allowed.get()) {

            response.setStatus(429);

            response.setHeader(
                    HttpHeaders.RETRY_AFTER,
                    String.valueOf(WINDOW_SECONDS));

            response.setHeader(
                    HttpHeaders.CACHE_CONTROL,
                    "no-store");

            response.setContentType(
                    MediaType.APPLICATION_JSON_VALUE);

            response.setCharacterEncoding("UTF-8");

            response.getWriter().write("""
                    {
                        "status": 429,
                        "message": "Too many requests. Please try again later."
                    }
                    """);

            return;
        }

        filterChain.doFilter(request, response);
    }
}