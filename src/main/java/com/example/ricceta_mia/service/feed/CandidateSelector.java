package com.example.ricceta_mia.service.feed;

import com.example.ricceta_mia.ai.dto.RecommendationCandidate;
import com.example.ricceta_mia.ai.dto.TasteProfile;
import com.example.ricceta_mia.entity.Post;
import com.example.ricceta_mia.enums.RecipeCategory;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

@Component
public class CandidateSelector {

    static final int MAIN_INGREDIENTS = 6;
    static final int EXPLORATION_EVERY = 5;

    private static final double CATEGORY_CAP = 1.5;
    private static final double INGREDIENT_WEIGHT = 0.6;
    private static final double POPULARITY_WEIGHT = 0.3;
    private static final double RECENCY_WEIGHT = 0.2;

    private final TasteProfileCalculator profileCalculator;

    public CandidateSelector(TasteProfileCalculator profileCalculator) {
        this.profileCalculator = profileCalculator;
    }

    public List<RecommendationCandidate> select(TasteProfile profile, List<Post> pool, Map<Long, Long> likeCounts,
                                                int count, double explorationRatio, LocalDateTime now) {
        long maxLikes = likeCounts.values().stream().mapToLong(Long::longValue).max().orElse(0);
        List<RecommendationCandidate> inProfile = new ArrayList<>();
        List<RecommendationCandidate> exploration = new ArrayList<>();
        for (Post post : pool) {
            RecommendationCandidate candidate = score(profile, post, likeCounts.getOrDefault(post.getId(), 0L), maxLikes, now);
            (candidate.exploration() ? exploration : inProfile).add(candidate);
        }
        Comparator<RecommendationCandidate> byScore = Comparator.comparingDouble(RecommendationCandidate::score)
                .reversed().thenComparing(RecommendationCandidate::postId, Comparator.reverseOrder());
        inProfile.sort(byScore);
        exploration.sort(byScore);

        int explorationSlots = Math.min(exploration.size(), (int) Math.round(count * explorationRatio));
        int profileSlots = Math.min(inProfile.size(), count - explorationSlots);
        explorationSlots = Math.min(exploration.size(), count - profileSlots);

        return interleave(inProfile.subList(0, profileSlots), exploration.subList(0, explorationSlots));
    }

    private RecommendationCandidate score(TasteProfile profile, Post post, long likes, long maxLikes,
                                          LocalDateTime now) {
        List<RecipeCategory> categories = List.of(post.getCategories());
        double maxCategory = profile.maxCategoryScore();
        List<RecipeCategory> matchedCategories = categories.stream()
                .filter(c -> profile.categoryScores().getOrDefault(c, 0.0) > 0)
                .sorted(Comparator.comparingDouble((RecipeCategory c) -> profile.categoryScores().get(c)).reversed())
                .toList();
        double categoryAffinity = maxCategory == 0 ? 0 : Math.min(CATEGORY_CAP,
                matchedCategories.stream().mapToDouble(c -> profile.categoryScores().get(c) / maxCategory).sum());

        double maxIngredient = profile.maxIngredientScore();
        List<String> matchedIngredients = IngredientExtractor.extractKeys(post.getIngredients()).stream()
                .filter(k -> profile.ingredientScores().getOrDefault(k, 0.0) > 0)
                .sorted(Comparator.comparingDouble((String k) -> profile.ingredientScores().get(k)).reversed())
                .toList();
        double ingredientAffinity = maxIngredient == 0 ? 0 : Math.min(1.0,
                matchedIngredients.stream().mapToDouble(k -> profile.ingredientScores().get(k) / maxIngredient).sum());

        double popularity = maxLikes == 0 ? 0 : Math.log1p(likes) / Math.log1p(maxLikes);
        double recency = profileCalculator.recencyFactor(post.getCreatedAt(), now);

        double score = categoryAffinity + INGREDIENT_WEIGHT * ingredientAffinity
                + POPULARITY_WEIGHT * popularity + RECENCY_WEIGHT * recency;
        List<String> mainIngredients = IngredientExtractor.extract(post.getIngredients()).stream()
                .limit(MAIN_INGREDIENTS).toList();
        boolean exploration = matchedCategories.isEmpty() && matchedIngredients.isEmpty();
        return new RecommendationCandidate(post.getId(), post.getTitle(), categories, mainIngredients, score,
                matchedCategories, matchedIngredients, exploration);
    }

    private static List<RecommendationCandidate> interleave(List<RecommendationCandidate> profile,
                                                            List<RecommendationCandidate> exploration) {
        List<RecommendationCandidate> result = new ArrayList<>(profile.size() + exploration.size());
        int p = 0;
        int e = 0;
        while (p < profile.size() || e < exploration.size()) {
            boolean explorationTurn = (result.size() + 1) % EXPLORATION_EVERY == 0;
            if (e < exploration.size() && (explorationTurn || p >= profile.size())) {
                result.add(exploration.get(e++));
            } else {
                result.add(profile.get(p++));
            }
        }
        return result;
    }
}
