package com.example.ricceta_mia.ai.dto;

import com.example.ricceta_mia.enums.RecipeCategory;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

public record TasteProfile(Map<RecipeCategory, Double> categoryScores,
                           Map<String, Double> ingredientScores,
                           int interactionCount) {

    public boolean isEmpty() {
        return interactionCount == 0;
    }

    public List<RecipeCategory> topCategories(int n) {
        return top(categoryScores, n);
    }

    public List<String> topIngredients(int n) {
        return top(ingredientScores, n);
    }

    public double maxCategoryScore() {
        return categoryScores.values().stream().mapToDouble(Double::doubleValue).max().orElse(0);
    }

    public double maxIngredientScore() {
        return ingredientScores.values().stream().mapToDouble(Double::doubleValue).max().orElse(0);
    }

    private static <K extends Comparable<K>> List<K> top(Map<K, Double> scores, int n) {
        return scores.entrySet().stream()
                .sorted(Map.Entry.<K, Double>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.comparingByKey()))
                .limit(n)
                .map(Map.Entry::getKey)
                .toList();
    }
}
