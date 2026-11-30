package com.example.ricceta_mia.config;

import com.example.ricceta_mia.ai.dto.RankedRecommendation;
import com.github.benmanes.caffeine.cache.Expiry;

import java.time.Duration;
import java.util.List;

public class FeedCacheExpiry implements Expiry<Object, Object> {

    private final long aiTtlNanos;
    private final long fallbackTtlNanos;

    public FeedCacheExpiry(Duration aiTtl, Duration fallbackTtl) {
        this.aiTtlNanos = aiTtl.toNanos();
        this.fallbackTtlNanos = fallbackTtl.toNanos();
    }

    @Override
    public long expireAfterCreate(Object key, Object value, long currentTime) {
        return ttlFor(value);
    }

    @Override
    public long expireAfterUpdate(Object key, Object value, long currentTime, long currentDuration) {
        return ttlFor(value);
    }

    @Override
    public long expireAfterRead(Object key, Object value, long currentTime, long currentDuration) {
        return currentDuration;
    }

    long ttlFor(Object value) {
        return isAiRanking(value) ? aiTtlNanos : fallbackTtlNanos;
    }

    static boolean isAiRanking(Object value) {
        return value instanceof List<?> list && list.stream()
                .anyMatch(item -> item instanceof RankedRecommendation r && r.aiGenerated());
    }
}
