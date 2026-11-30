package com.example.ricceta_mia.ai.dto;

import com.example.ricceta_mia.enums.RecipeCategory;

import java.util.List;

public record RecommendationCandidate(Long postId, String title, List<RecipeCategory> categories,
                                      List<String> mainIngredients, double score,
                                      List<RecipeCategory> matchedCategories, List<String> matchedIngredients,
                                      boolean exploration) {
}
