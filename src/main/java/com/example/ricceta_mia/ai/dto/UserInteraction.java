package com.example.ricceta_mia.ai.dto;

import com.example.ricceta_mia.enums.InteractionType;
import com.example.ricceta_mia.enums.RecipeCategory;

import java.time.LocalDateTime;
import java.util.List;

public record UserInteraction(InteractionType type, LocalDateTime occurredAt,
                              List<RecipeCategory> categories, String ingredients) {
}
