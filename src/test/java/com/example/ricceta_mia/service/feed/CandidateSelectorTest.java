package com.example.ricceta_mia.service.feed;

import com.example.ricceta_mia.ai.dto.RecommendationCandidate;
import com.example.ricceta_mia.ai.dto.TasteProfile;
import com.example.ricceta_mia.entity.Post;
import com.example.ricceta_mia.enums.RecipeCategory;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CandidateSelectorTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 30, 12, 0);

    private final CandidateSelector selector = new CandidateSelector(new TasteProfileCalculator(30));

    private final TasteProfile profile = new TasteProfile(
            Map.of(RecipeCategory.ITALIAN, 6.0, RecipeCategory.JAPANESE, 2.0),
            Map.of("tomate", 4.0),
            5);

    @Test
    void ranksProfileMatchesAboveUnrelatedRecipes() {
        List<RecommendationCandidate> result = selector.select(profile, List.of(
                post(1L, RecipeCategory.MEXICAN, "feijão"),
                post(2L, RecipeCategory.JAPANESE, "arroz"),
                post(3L, RecipeCategory.ITALIAN, "2 tomates\nespaguete")
        ), Map.of(), 3, 0.0, NOW);

        assertThat(result).extracting(RecommendationCandidate::postId).containsExactly(3L, 2L, 1L);
        RecommendationCandidate best = result.getFirst();
        assertThat(best.matchedCategories()).containsExactly(RecipeCategory.ITALIAN);
        assertThat(best.matchedIngredients()).containsExactly("tomate");
        assertThat(best.mainIngredients()).containsExactly("tomates", "espaguete");
        assertThat(result.getLast().exploration()).isTrue();
    }

    @Test
    void reservesSlotsForExplorationAndInterleavesThem() {
        List<Post> pool = new ArrayList<>();
        for (long id = 1; id <= 20; id++) {
            pool.add(post(id, RecipeCategory.ITALIAN, "massa"));
        }
        for (long id = 101; id <= 110; id++) {
            pool.add(post(id, RecipeCategory.GREEK, "iogurte"));
        }

        List<RecommendationCandidate> result = selector.select(profile, pool, Map.of(), 10, 0.2, NOW);

        assertThat(result).hasSize(10);
        assertThat(result.stream().filter(RecommendationCandidate::exploration)).hasSize(2);
        assertThat(result.get(4).exploration()).isTrue();
        assertThat(result.get(9).exploration()).isTrue();
    }

    @Test
    void fillsWithProfileRecipesWhenThereIsNoExplorationOption() {
        List<Post> pool = List.of(post(1L, RecipeCategory.ITALIAN, "massa"), post(2L, RecipeCategory.ITALIAN, "molho"));

        assertThat(selector.select(profile, pool, Map.of(), 5, 0.5, NOW)).hasSize(2);
    }

    @Test
    void popularityBreaksTiesBetweenSimilarRecipes() {
        List<RecommendationCandidate> result = selector.select(profile, List.of(
                post(1L, RecipeCategory.ITALIAN, "massa"),
                post(2L, RecipeCategory.ITALIAN, "massa")
        ), Map.of(1L, 0L, 2L, 30L), 2, 0.0, NOW);

        assertThat(result).extracting(RecommendationCandidate::postId).containsExactly(2L, 1L);
    }

    static Post post(Long id, RecipeCategory category, String ingredients) {
        Post post = new Post();
        post.setId(id);
        post.setTitle("Receita " + id);
        post.setCategories(new RecipeCategory[]{category});
        post.setIngredients(ingredients);
        post.setCreatedAt(NOW.minusDays(1));
        return post;
    }
}
