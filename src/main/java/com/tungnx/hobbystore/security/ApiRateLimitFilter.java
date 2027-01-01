package com.tungnx.hobbystore.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class ApiRateLimitFilter extends OncePerRequestFilter {

    private static final int CLEANUP_THRESHOLD = 10_000;
    private static final Map<String, LimitRule> RULES = Map.of(
            "/api/auth/login", new LimitRule(10, Duration.ofMinutes(1)),
            "/api/auth/google", new LimitRule(10, Duration.ofMinutes(1)),
            "/api/auth/send-otp", new LimitRule(5, Duration.ofMinutes(10)),
            "/api/auth/forgot-password", new LimitRule(5, Duration.ofMinutes(10)),
            "/api/chat", new LimitRule(20, Duration.ofMinutes(1)),
            "/api/payment/vnpay/reconcile", new LimitRule(10, Duration.ofMinutes(1)));

    private final ConcurrentHashMap<RateKey, WindowCounter> counters = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        LimitRule rule = "POST".equalsIgnoreCase(request.getMethod())
                ? RULES.get(request.getRequestURI())
                : null;
        if (rule == null) {
            filterChain.doFilter(request, response);
            return;
        }

        Instant now = Instant.now();
        RateKey key = new RateKey(request.getRequestURI(), request.getRemoteAddr());
        WindowCounter counter = counters.compute(key, (ignored, current) -> {
            if (current == null || now.isAfter(current.windowStartedAt.plus(rule.window()))) {
                return new WindowCounter(now, 1);
            }
            return new WindowCounter(current.windowStartedAt, current.requests + 1);
        });

        if (counters.size() > CLEANUP_THRESHOLD) {
            counters.entrySet().removeIf(entry ->
                    now.isAfter(entry.getValue().windowStartedAt.plus(Duration.ofMinutes(10))));
        }

        if (counter.requests > rule.maxRequests()) {
            long retryAfter = Math.max(1,
                    Duration.between(now, counter.windowStartedAt.plus(rule.window())).toSeconds());
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(retryAfter));
            response.setContentType("text/plain;charset=UTF-8");
            response.getOutputStream().write(
                    "Bạn thao tác quá nhanh. Vui lòng thử lại sau".getBytes(StandardCharsets.UTF_8));
            return;
        }

        filterChain.doFilter(request, response);
    }

    private record RateKey(String path, String clientIp) {
    }

    private record LimitRule(int maxRequests, Duration window) {
    }

    private record WindowCounter(Instant windowStartedAt, int requests) {
    }
}
