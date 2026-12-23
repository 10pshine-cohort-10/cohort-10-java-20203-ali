package com.alishan.contactmanager.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class AuthRateLimitFilterTest {

    private static final String LOGIN = "/api/auth/login";
    private static final String REGISTER = "/api/auth/register";
    private static final String IP = "192.0.2.10";

    private AuthRateLimitFilter filter;

    @BeforeEach
    void setUp() {
        filter = new AuthRateLimitFilter();
    }

    private int sendRequest(
            String method,
            String path,
            String ip,
            String forwardedIp) throws Exception {

        MockHttpServletRequest request =
                new MockHttpServletRequest(method, path);

        request.setServletPath(path);
        request.setRemoteAddr(ip);

        if (forwardedIp != null) {
            request.addHeader("X-Forwarded-For", forwardedIp);
        }

        MockHttpServletResponse response =
                new MockHttpServletResponse();

        filter.doFilter(
                request,
                response,
                new MockFilterChain());

        return response.getStatus();
    }

    @Test
    void loginAndRegistrationLimitsAreIndependent()
            throws Exception {

        for (int i = 0; i < 5; i++) {
            assertEquals(200,
                    sendRequest("POST", LOGIN, IP, null));
        }

        assertEquals(429,
                sendRequest("POST", LOGIN, IP, null));

        for (int i = 0; i < 3; i++) {
            assertEquals(200,
                    sendRequest("POST", REGISTER, IP, null));
        }

        assertEquals(429,
                sendRequest("POST", REGISTER, IP, null));
    }

    @Test
    void differentIpsHaveIndependentLimits()
            throws Exception {

        for (int i = 0; i < 5; i++) {
            assertEquals(200,
                    sendRequest("POST", LOGIN, IP, null));
        }

        assertEquals(429,
                sendRequest("POST", LOGIN, IP, null));

        assertEquals(200,
                sendRequest(
                        "POST", LOGIN, "192.0.2.20", null));
    }

    @Test
    void forwardedHeadersCannotBypassRateLimit()
            throws Exception {

        for (int i = 0; i < 5; i++) {

            assertEquals(200,
                    sendRequest(
                            "POST",
                            LOGIN,
                            IP,
                            "198.51.100." + (i + 1)));
        }

        assertEquals(429,
                sendRequest(
                        "POST",
                        LOGIN,
                        IP,
                        "198.51.100.100"));
    }

    @Test
    void unrelatedEndpointsAreNotRateLimited()
            throws Exception {

        for (int i = 0; i < 20; i++) {

            assertEquals(200,
                    sendRequest(
                            "GET", "/api/contacts", IP, null));

            assertEquals(200,
                    sendRequest(
                            "POST", "/api/contacts", IP, null));
        }
    }

    @Test
    void nonPostRequestsDoNotConsumeAuthLimit()
            throws Exception {

        for (int i = 0; i < 10; i++) {

            assertEquals(200,
                    sendRequest("GET", LOGIN, IP, null));
        }

        for (int i = 0; i < 5; i++) {

            assertEquals(200,
                    sendRequest("POST", LOGIN, IP, null));
        }

        assertEquals(429,
                sendRequest("POST", LOGIN, IP, null));
    }

    @Test
    void concurrentRequestsCannotExceedLoginLimit()
            throws Exception {

        int totalRequests = 20;

        ExecutorService executor =
                Executors.newFixedThreadPool(totalRequests);

        CountDownLatch start = new CountDownLatch(1);

        List<Future<Integer>> results = new ArrayList<>();

        try {

            for (int i = 0; i < totalRequests; i++) {

                results.add(executor.submit(() -> {

                    start.await();

                    return sendRequest(
                            "POST", LOGIN, IP, null);
                }));
            }

            start.countDown();

            int allowed = 0;
            int rejected = 0;

            for (Future<Integer> result : results) {

                int status = result.get(10, TimeUnit.SECONDS);

                if (status == 200) {
                    allowed++;
                } else if (status == 429) {
                    rejected++;
                } else {
                    fail("Unexpected status: " + status);
                }
            }

            assertEquals(5, allowed);
            assertEquals(15, rejected);

        } finally {

            executor.shutdownNow();
        }
    }

    @Test
    void rateLimitResetsAfterExpiration()
            throws Exception {

        AtomicLong clock = new AtomicLong();

        filter = new AuthRateLimitFilter(clock::get);

        for (int i = 0; i < 5; i++) {

            assertEquals(200,
                    sendRequest("POST", LOGIN, IP, null));
        }

        assertEquals(429,
                sendRequest("POST", LOGIN, IP, null));

        clock.addAndGet(TimeUnit.SECONDS.toNanos(59));

        assertEquals(429,
                sendRequest("POST", LOGIN, IP, null));

        clock.addAndGet(TimeUnit.SECONDS.toNanos(1));

        assertEquals(200,
                sendRequest("POST", LOGIN, IP, null));
    }
}