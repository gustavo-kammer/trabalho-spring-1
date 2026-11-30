package com.example.ricceta_mia.service.feed;

import com.example.ricceta_mia.ai.RecipeRecommendationAssistant;
import com.example.ricceta_mia.ai.dto.AiRecommendation;
import com.example.ricceta_mia.ai.dto.RankedRecommendation;
import com.example.ricceta_mia.config.CacheConfig;
import com.example.ricceta_mia.repository.LikeRepository;
import com.example.ricceta_mia.repository.PostRepository;
import com.example.ricceta_mia.service.UserService;
import com.github.benmanes.caffeine.cache.Ticker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static com.example.ricceta_mia.service.feed.FeedTestData.USER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringJUnitConfig({CacheConfig.class, FeedRankingService.class, TasteProfileCalculator.class,
        CandidateSelector.class, FeedRankingCacheTest.TickerConfig.class})
@TestPropertySource(properties = {"app.feed.cache.ai-ttl=10m", "app.feed.cache.fallback-ttl=1m"})
class FeedRankingCacheTest {

    @MockitoBean private PostRepository postRepository;
    @MockitoBean private LikeRepository likeRepository;
    @MockitoBean private UserService userService;
    @MockitoBean private RecipeRecommendationAssistant assistant;

    @Autowired private FeedRankingService service;
    @Autowired private CacheManager cacheManager;
    @Autowired private FakeTicker ticker;

    @BeforeEach
    void setUp() {
        cacheManager.getCache(CacheConfig.FEED_RECOMMENDATIONS).clear();
        reset(assistant);
        when(userService.getActiveUser(USER_ID)).thenReturn(FeedTestData.user());
        when(postRepository.findUserInteractions(eq(USER_ID), anyInt())).thenReturn(FeedTestData.italianInteractions());
        when(postRepository.findRecommendationPool(eq(USER_ID), anyString(), anyInt())).thenReturn(FeedTestData.pool());
        when(likeRepository.countActiveByPostIds(anyList())).thenReturn(List.of());
        when(assistant.isAvailable()).thenReturn(true);
    }

    @Test
    void cacheableIsAppliedThroughSpringProxy() {
        assertThat(AopUtils.isAopProxy(service)).isTrue();
    }

    @Test
    void aiRankingIsCachedForTheLongTtl() {
        when(assistant.rankRecipes(any(), anyList(), anyInt())).thenReturn(List.of(new AiRecommendation(1L, "IA")));

        List<RankedRecommendation> first = service.rank(USER_ID, 5);
        ticker.advance(Duration.ofMinutes(9));
        List<RankedRecommendation> cached = service.rank(USER_ID, 5);

        assertThat(cached).isEqualTo(first);
        assertThat(first.getFirst().aiGenerated()).isTrue();
        verify(assistant, times(1)).rankRecipes(any(), anyList(), anyInt());

        ticker.advance(Duration.ofMinutes(2));
        service.rank(USER_ID, 5);
        verify(assistant, times(2)).rankRecipes(any(), anyList(), anyInt());
    }

    @Test
    void fallbackRankingExpiresAfterTheShortTtlSoAiIsRetried() {
        when(assistant.rankRecipes(any(), anyList(), anyInt())).thenThrow(new RuntimeException("timeout"));

        List<RankedRecommendation> fallback = service.rank(USER_ID, 5);
        assertThat(fallback).noneMatch(RankedRecommendation::aiGenerated);

        ticker.advance(Duration.ofSeconds(30));
        service.rank(USER_ID, 5);
        verify(assistant, times(1)).rankRecipes(any(), anyList(), anyInt());

        reset(assistant);
        when(assistant.isAvailable()).thenReturn(true);
        when(assistant.rankRecipes(any(), anyList(), anyInt())).thenReturn(List.of(new AiRecommendation(2L, "IA voltou")));
        ticker.advance(Duration.ofSeconds(31));

        List<RankedRecommendation> recovered = service.rank(USER_ID, 5);
        assertThat(recovered.getFirst()).isEqualTo(new RankedRecommendation(2L, "IA voltou", true));
        verify(assistant, times(1)).rankRecipes(any(), anyList(), anyInt());
    }

    @Test
    void cacheKeyIncludesTheLimit() {
        when(assistant.rankRecipes(any(), anyList(), anyInt())).thenReturn(List.of(new AiRecommendation(1L, "IA")));

        assertThat(service.rank(USER_ID, 3)).hasSize(3);
        assertThat(service.rank(USER_ID, 6)).hasSize(6);
        verify(assistant, times(2)).rankRecipes(any(), anyList(), anyInt());
        clearInvocations(assistant);
    }

    @Configuration
    static class TickerConfig {
        @Bean
        FakeTicker ticker() {
            return new FakeTicker();
        }
    }

    static class FakeTicker implements Ticker {
        private final AtomicLong nanos = new AtomicLong();

        @Override
        public long read() {
            return nanos.get();
        }

        void advance(Duration duration) {
            nanos.addAndGet(duration.toNanos());
        }
    }
}
