package com.example.ricceta_mia.service.feed;

import com.example.ricceta_mia.ai.dto.RecommendationCandidate;
import com.example.ricceta_mia.enums.RecipeCategory;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class RecommendationReasons {

    public static final String EXPLORATION = "Para variar: uma receita fora do seu habitual";
    public static final String POPULAR = "Popular na comunidade";
    public static final String RECENT = "Receita recente na comunidade";

    private static final Map<RecipeCategory, String> LABELS = new EnumMap<>(Map.ofEntries(
            Map.entry(RecipeCategory.BRAZILIAN, "Brasileira"),
            Map.entry(RecipeCategory.ITALIAN, "Italiana"),
            Map.entry(RecipeCategory.JAPANESE, "Japonesa"),
            Map.entry(RecipeCategory.CHINESE, "Chinesa"),
            Map.entry(RecipeCategory.MEXICAN, "Mexicana"),
            Map.entry(RecipeCategory.FRENCH, "Francesa"),
            Map.entry(RecipeCategory.INDIAN, "Indiana"),
            Map.entry(RecipeCategory.THAI, "Tailandesa"),
            Map.entry(RecipeCategory.ARABIC, "Árabe"),
            Map.entry(RecipeCategory.PORTUGUESE, "Portuguesa"),
            Map.entry(RecipeCategory.GERMAN, "Alemã"),
            Map.entry(RecipeCategory.SPANISH, "Espanhola"),
            Map.entry(RecipeCategory.KOREAN, "Coreana"),
            Map.entry(RecipeCategory.PERUVIAN, "Peruana"),
            Map.entry(RecipeCategory.AMERICAN, "Americana"),
            Map.entry(RecipeCategory.ARGENTINE, "Argentina"),
            Map.entry(RecipeCategory.GREEK, "Grega"),
            Map.entry(RecipeCategory.TURKISH, "Turca"),
            Map.entry(RecipeCategory.VIETNAMESE, "Vietnamita"),
            Map.entry(RecipeCategory.MOROCCAN, "Marroquina"),
            Map.entry(RecipeCategory.CARIBBEAN, "Caribenha"),
            Map.entry(RecipeCategory.AFRICAN, "Africana"),
            Map.entry(RecipeCategory.MEDITERRANEAN, "Mediterrânea"),
            Map.entry(RecipeCategory.FUSION, "Fusion"),
            Map.entry(RecipeCategory.VEGETARIAN, "Vegetariana"),
            Map.entry(RecipeCategory.VEGAN, "Vegana"),
            Map.entry(RecipeCategory.GLUTEN_FREE, "Sem glúten"),
            Map.entry(RecipeCategory.LACTOSE_FREE, "Sem lactose"),
            Map.entry(RecipeCategory.LOW_CARB, "Low carb")));

    private RecommendationReasons() {
    }

    public static String label(RecipeCategory category) {
        return LABELS.getOrDefault(category, category.name());
    }

    public static String forCandidate(RecommendationCandidate candidate) {
        boolean hasCategory = !candidate.matchedCategories().isEmpty();
        boolean hasIngredient = !candidate.matchedIngredients().isEmpty();
        if (hasCategory && hasIngredient) {
            return "Da categoria " + label(candidate.matchedCategories().getFirst()) + " e leva "
                    + candidate.matchedIngredients().getFirst() + ", como as receitas que você curte";
        }
        if (hasCategory) {
            return "Da categoria " + label(candidate.matchedCategories().getFirst())
                    + ", que aparece bastante nas suas interações";
        }
        if (hasIngredient) {
            return "Leva " + candidate.matchedIngredients().getFirst() + ", ingrediente frequente nas receitas que você curte";
        }
        return EXPLORATION;
    }

    public static String forColdStart(List<RecipeCategory> postCategories, List<RecipeCategory> preferred, long likes) {
        for (RecipeCategory category : postCategories) {
            if (preferred.contains(category)) {
                return "Da categoria " + label(category) + ", uma das suas preferidas";
            }
        }
        return likes > 0 ? POPULAR : RECENT;
    }
}
