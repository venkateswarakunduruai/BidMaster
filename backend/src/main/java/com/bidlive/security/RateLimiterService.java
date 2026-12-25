package com.bidlive.security;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;

import com.bidlive.exception.RateLimitExceededException;

@Service
public class RateLimiterService {

    private static final long WINDOW_MS = 60_000L;
    private static final int MAX_LOGIN_ATTEMPTS = 15;
    private static final int MAX_BID_REQUESTS = 40;

    private final ConcurrentHashMap<String, Deque<Long>> buckets = new ConcurrentHashMap<>();

    public void checkLoginLimit(String key) {
        enforce("login:" + key, MAX_LOGIN_ATTEMPTS,
                "Too many login attempts. Please wait a minute and try again.");
    }

    public void checkBidLimit(String key) {
        enforce("bid:" + key, MAX_BID_REQUESTS,
                "Bidding rate limit exceeded. Please slow down slightly.");
    }

    private void enforce(String bucketKey, int maxRequests, String message) {
        long now = Instant.now().toEpochMilli();
        Deque<Long> timestamps = buckets.computeIfAbsent(bucketKey, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && now - timestamps.peekFirst() > WINDOW_MS) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxRequests) {
                throw new RateLimitExceededException(message);
            }
            timestamps.addLast(now);
        }
    }
}
