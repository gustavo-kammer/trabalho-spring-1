package com.example.ricceta_mia.service.feed;

import com.example.ricceta_mia.ai.RecipeRecommendationAssistant;
import com.example.ricceta_mia.ai.dto.AiRecommendation;
import com.example.ricceta_mia.ai.dto.RankedRecommendation;
import com.example.ricceta_mia.ai.dto.RecommendationCandidate;
import com.example.ricceta_mia.ai.dto.TasteProfile;
import com.example.ricceta_mia.ai.dto.UserInteraction;
import com.example.ricceta_mia.config.CacheConfig;
import com.example.ricceta_mia.entity.Post;
import com.example.ricceta_mia.enums.InteractionType;
import com.example.ricceta_mia.enums.RecipeCategory;
import com.example.ricceta_mia.repository.LikeRepository;
import com.example.ricceta_mia.repository.PostRepository;
import com.example.ricceta_mia.repository.UserInteractionView;
import com.example.ricceta_mia.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
public class FeedRankingService {

    static final int MAX_INTERACTIONS = 200;
    static final int POOL_FACTOR = 6;
    static final int PROFILE_CATEGORIES_FOR_QUERY = 5;
    static final int POPULAR_WINDOW_DAYS = 30;

    private final PostRepository postRepository;
    private final LikeRepository likeRepository;
    private final UserService userService;
    private final TasteProfileCalculator profileCalculator;
    private final CandidateSelector candidateSelector;
    private final RecipeRecommendationAssistant assistant;
    private final int candidateCount;
    private final double explorationRatio;

    public FeedRankingService(PostRepository postRepository, LikeRepository likeRepository, UserService userService,
                              TasteProfileCalculator profileCalculator, CandidateSelector candidateSelector,
                              RecipeRecommendationAssistant assistant,
                              @Value("${app.feed.candidate-count:25}") int candidateCount,
                              @Value("${app.feed.exploration-ratio:0.2}") double explorationRatio) {
        this.postRepository = postRepository;
        this.likeRepository = likeRepository;
        this.userService = userService;
        this.profileCalculator = profileCalculator;
        this.candidateSelector = candidateSelector;
        this.assistant = assistant;
        this.candidateCount = candidateCount;
        this.explorationRatio = explorationRatio;
    }

    @Cacheable(cacheNames = CacheConfig.FEED_RECOMMENDATIONS, key = "#userId + ':' + #limit")
    @Transactional(readOnly = true)
    public List<RankedRecommendation> rank(Long userId, int limit) {
        LocalDateTime now = LocalDateTime.now();
        List<RecipeCategory> preferred = List.of(userService.getActiveUser(userId).getPreferredCategories());
        List<UserInteraction> interactions = postRepository.findUserInteractions(userId, MAX_INTERACTIONS).stream()
                .map(FeedRankingService::toInteraction)
                .filter(Objects::nonNull)
                .toList();
        TasteProfile profile = profileCalculator.calculate(interactions, preferred, now);

        if (profile.isEmpty()) {
            return coldStart(userId, preferred, limit, now);
        }

        int count = Math.max(candidateCount, limit);
        List<Post> pool = postRepository.findRecommendationPool(userId,
                toPgArray(profile.topCategories(PROFILE_CATEGORIES_FOR_QUERY)), count * POOL_FACTOR);
        List<RecommendationCandidate> candidates = candidateSelector.select(profile, pool, likeCounts(pool),
                count, explorationRatio, now);
        if (candidates.isEmpty()) {
            return List.of();
        }

        List<RankedRecommendation> deterministic = candidates.stream()
                .map(c -> new RankedRecommendation(c.postId(), RecommendationReasons.forCandidate(c), false))
                .toList();
        if (!assistant.isAvailable()) {
            return deterministic.stream().limit(limit).toList();
        }
        return rankWithAi(userId, profile, candidates, deterministic, limit);
    }

    private List<RankedRecommendation> rankWithAi(Long userId, TasteProfile profile,
                                                  List<RecommendationCandidate> candidates,
                                                  List<RankedRecommendation> deterministic, int limit) {
        List<AiRecommendation> aiRanking;
        try {
            aiRanking = assistant.rankRecipes(profile, candidates, limit);
        } catch (RuntimeException e) {
            log.warn("Feed do usuário {}: IA indisponível ({}), usando ranking determinístico", userId, e.getMessage());
            return deterministic.stream().limit(limit).toList();
        }
        if (aiRanking.isEmpty()) {
            log.warn("Feed do usuário {}: IA não devolveu nenhum id válido, usando ranking determinístico", userId);
            return deterministic.stream().limit(limit).toList();
        }

        Map<Long, String> defaultReasons = deterministic.stream()
                .collect(Collectors.toMap(RankedRecommendation::postId, RankedRecommendation::reason));
        List<RankedRecommendation> result = new ArrayList<>(limit);
        Set<Long> used = new HashSet<>();
        for (AiRecommendation item : aiRanking) {
            if (result.size() == limit) {
                break;
            }
            String reason = item.reason() != null ? item.reason() : defaultReasons.get(item.postId());
            result.add(new RankedRecommendation(item.postId(), reason, true));
            used.add(item.postId());
        }
        for (RankedRecommendation item : deterministic) {
            if (result.size() == limit) {
                break;
            }
            if (!used.contains(item.postId())) {
                result.add(item);
            }
        }
        return result;
    }

    private List<RankedRecommendation> coldStart(Long userId, List<RecipeCategory> preferred, int limit,
                                                 LocalDateTime now) {
        List<Post> posts = postRepository.findPopularForColdStart(userId, toPgArray(preferred),
                now.minusDays(POPULAR_WINDOW_DAYS), limit);
        Map<Long, Long> likes = likeCounts(posts);
        return posts.stream()
                .map(p -> new RankedRecommendation(p.getId(), RecommendationReasons.forColdStart(
                        List.of(p.getCategories()), preferred, likes.getOrDefault(p.getId(), 0L)), false))
                .toList();
    }

    private Map<Long, Long> likeCounts(List<Post> posts) {
        if (posts.isEmpty()) {
            return Map.of();
        }
        Map<Long, Long> counts = new HashMap<>();
        for (Object[] row : likeRepository.countActiveByPostIds(posts.stream().map(Post::getId).toList())) {
            counts.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
        }
        return counts;
    }

    static String toPgArray(List<RecipeCategory> categories) {
        return categories.stream().map(Enum::name).collect(Collectors.joining(",", "{", "}"));
    }

    private static UserInteraction toInteraction(UserInteractionView view) {
        try {
            InteractionType type = InteractionType.valueOf(view.getType());
            List<RecipeCategory> categories = view.getCategories() == null || view.getCategories().isBlank()
                    ? List.of()
                    : Arrays.stream(view.getCategories().split(",")).map(String::trim).map(RecipeCategory::valueOf).toList();
            return new UserInteraction(type, view.getOccurredAt(), categories, view.getIngredients());
        } catch (IllegalArgumentException e) {
            log.warn("Interação ignorada no perfil de gosto: {}", e.getMessage());
            return null;
        }
    }
}
