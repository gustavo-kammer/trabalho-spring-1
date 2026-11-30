package com.example.ricceta_mia.service.feed;

import com.example.ricceta_mia.ai.dto.TasteProfile;
import com.example.ricceta_mia.ai.dto.UserInteraction;
import com.example.ricceta_mia.enums.RecipeCategory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class TasteProfileCalculator {

    static final double PREFERRED_CATEGORY_WEIGHT = 2.0;

    private final double halfLifeDays;

    public TasteProfileCalculator(@Value("${app.feed.recency-half-life-days:30}") double halfLifeDays) {
        this.halfLifeDays = halfLifeDays;
    }

    public TasteProfile calculate(List<UserInteraction> interactions, List<RecipeCategory> preferredCategories,
                                  LocalDateTime now) {
        Map<RecipeCategory, Double> categories = new EnumMap<>(RecipeCategory.class);
        Map<String, Double> ingredients = new HashMap<>();

        for (UserInteraction interaction : interactions) {
            double weight = interaction.type().getWeight() * recencyFactor(interaction.occurredAt(), now);
            for (RecipeCategory category : interaction.categories()) {
                categories.merge(category, weight, Double::sum);
            }
            for (String key : IngredientExtractor.extractKeys(interaction.ingredients())) {
                ingredients.merge(key, weight, Double::sum);
            }
        }
        for (RecipeCategory category : preferredCategories) {
            categories.merge(category, PREFERRED_CATEGORY_WEIGHT, Double::sum);
        }
        return new TasteProfile(categories, ingredients, interactions.size());
    }

    public double recencyFactor(LocalDateTime occurredAt, LocalDateTime now) {
        if (occurredAt == null || halfLifeDays <= 0) {
            return 1.0;
        }
        double ageDays = Math.max(0, Duration.between(occurredAt, now).toHours() / 24.0);
        return Math.pow(0.5, ageDays / halfLifeDays);
    }
}
