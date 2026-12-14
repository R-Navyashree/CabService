package com.lnt.ridedesk.admin;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class InMemoryRateLimiter {

    private static final int MAX_BUCKETS = 10000;
    private final Map<String, Bucket> buckets = new LinkedHashMap<>();

    public synchronized boolean allow(String key, int limit, Duration window) {
        Instant now = Instant.now();
        prune(now);
        Bucket bucket = buckets.get(key);
        if (bucket == null) {
            if (buckets.size() >= MAX_BUCKETS) return false;
            bucket = new Bucket(window);
            buckets.put(key, bucket);
        }

        Instant cutoff = now.minus(bucket.window);
        while (!bucket.hits.isEmpty() && !bucket.hits.peekFirst().isAfter(cutoff)) {
            bucket.hits.removeFirst();
        }
        if (bucket.hits.size() >= limit) return false;
        bucket.hits.addLast(now);
        return true;
    }

    private void prune(Instant now) {
        Iterator<Map.Entry<String, Bucket>> iterator = buckets.entrySet().iterator();
        while (iterator.hasNext()) {
            Bucket bucket = iterator.next().getValue();
            Instant cutoff = now.minus(bucket.window);
            while (!bucket.hits.isEmpty() && !bucket.hits.peekFirst().isAfter(cutoff)) {
                bucket.hits.removeFirst();
            }
            if (bucket.hits.isEmpty()) iterator.remove();
        }
    }

    private static final class Bucket {
        private final Duration window;
        private final ArrayDeque<Instant> hits = new ArrayDeque<>();

        private Bucket(Duration window) {
            this.window = window;
        }
    }
}
