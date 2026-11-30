package com.example.ricceta_mia.service.feed;

import com.example.ricceta_mia.ai.dto.TasteProfile;
import com.example.ricceta_mia.ai.dto.UserInteraction;
import com.example.ricceta_mia.enums.InteractionType;
import com.example.ricceta_mia.enums.RecipeCategory;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class TasteProfileCalculatorTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 30, 12, 0);

    private final TasteProfileCalculator calculator = new TasteProfileCalculator(30);

    @Test
    void weightsEachInteractionTypeDifferently() {
        TasteProfile profile = calculator.calculate(List.of(
                interaction(InteractionType.AUTHORED, NOW, RecipeCategory.ITALIAN, "espaguete"),
                interaction(InteractionType.FAVORITE, NOW, RecipeCategory.JAPANESE, "arroz"),
                interaction(InteractionType.LIKE, NOW, RecipeCategory.MEXICAN, "milho"),
                interaction(InteractionType.COMMENT, NOW, RecipeCategory.FRENCH, "creme")
        ), List.of(), NOW);

        assertThat(profile.categoryScores().get(RecipeCategory.ITALIAN)).isEqualTo(3.0);
        assertThat(profile.categoryScores().get(RecipeCategory.JAPANESE)).isEqualTo(2.5);
        assertThat(profile.categoryScores().get(RecipeCategory.MEXICAN)).isEqualTo(1.5);
        assertThat(profile.categoryScores().get(RecipeCategory.FRENCH)).isEqualTo(1.0);
        assertThat(profile.topCategories(2)).containsExactly(RecipeCategory.ITALIAN, RecipeCategory.JAPANESE);
        assertThat(profile.interactionCount()).isEqualTo(4);
    }

    @Test
    void olderInteractionsLoseWeightByHalfLife() {
        TasteProfile profile = calculator.calculate(List.of(
                interaction(InteractionType.LIKE, NOW.minusDays(30), RecipeCategory.ITALIAN, "tomate"),
                interaction(InteractionType.LIKE, NOW.minusDays(60), RecipeCategory.THAI, "coco")
        ), List.of(), NOW);

        assertThat(profile.categoryScores().get(RecipeCategory.ITALIAN)).isCloseTo(0.75, within(1e-9));
        assertThat(profile.categoryScores().get(RecipeCategory.THAI)).isCloseTo(0.375, within(1e-9));
    }

    @Test
    void recentLikeCanOutweighOldAuthoredRecipe() {
        TasteProfile profile = calculator.calculate(List.of(
                interaction(InteractionType.AUTHORED, NOW.minusDays(90), RecipeCategory.GERMAN, "batata"),
                interaction(InteractionType.LIKE, NOW, RecipeCategory.KOREAN, "kimchi")
        ), List.of(), NOW);

        assertThat(profile.topCategories(1)).containsExactly(RecipeCategory.KOREAN);
    }

    @Test
    void accumulatesIngredientKeysAcrossRecipes() {
        TasteProfile profile = calculator.calculate(List.of(
                interaction(InteractionType.LIKE, NOW, RecipeCategory.ITALIAN, "2 tomates\nmanjericão"),
                interaction(InteractionType.FAVORITE, NOW, RecipeCategory.ITALIAN, "1 tomate picado\nmussarela")
        ), List.of(), NOW);

        assertThat(profile.ingredientScores().get("tomate")).isEqualTo(4.0);
        assertThat(profile.topIngredients(1)).containsExactly("tomate");
    }

    @Test
    void preferredCategoriesAddWeightButDoNotCountAsInteractions() {
        TasteProfile profile = calculator.calculate(List.of(), List.of(RecipeCategory.VEGAN), NOW);

        assertThat(profile.categoryScores().get(RecipeCategory.VEGAN))
                .isEqualTo(TasteProfileCalculator.PREFERRED_CATEGORY_WEIGHT);
        assertThat(profile.isEmpty()).isTrue();
    }

    private static UserInteraction interaction(InteractionType type, LocalDateTime at, RecipeCategory category,
                                               String ingredients) {
        return new UserInteraction(type, at, List.of(category), ingredients);
    }
}
