package com.example.ricceta_mia.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.convert.DurationStyle;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

@Configuration
@EnableCaching
public class CacheConfig {

    public static final String FEED_RECOMMENDATIONS = "feedRecommendations";

    private static final long FEED_CACHE_MAX_ENTRIES = 10_000;

    @Bean
    public CacheManager cacheManager(@Value("${app.feed.cache.ai-ttl:10m}") String aiTtl,
                                     @Value("${app.feed.cache.fallback-ttl:1m}") String fallbackTtl,
                                     ObjectProvider<Ticker> ticker) {
        CaffeineCacheManager manager = new CaffeineCacheManager();
        manager.setAllowNullValues(false);
        manager.registerCustomCache(FEED_RECOMMENDATIONS,
                feedCache(DurationStyle.detectAndParse(aiTtl), DurationStyle.detectAndParse(fallbackTtl),
                        ticker.getIfAvailable(Ticker::systemTicker)));
        return manager;
    }

    static Cache<Object, Object> feedCache(Duration aiTtl, Duration fallbackTtl, Ticker ticker) {
        return Caffeine.newBuilder()
                .maximumSize(FEED_CACHE_MAX_ENTRIES)
                .ticker(ticker)
                .expireAfter(new FeedCacheExpiry(aiTtl, fallbackTtl))
                .build();
    }
}
