package com.example.ricceta_mia.ai;

import com.example.ricceta_mia.ai.dto.AiRecommendation;
import com.example.ricceta_mia.ai.dto.RecommendationCandidate;
import com.example.ricceta_mia.ai.dto.TasteProfile;

import java.util.List;

public interface RecipeRecommendationAssistant {

    boolean isAvailable();

    List<AiRecommendation> rankRecipes(TasteProfile profile, List<RecommendationCandidate> candidates, int limit);
}
