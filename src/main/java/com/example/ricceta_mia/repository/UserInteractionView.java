package com.example.ricceta_mia.repository;

import java.time.LocalDateTime;

public interface UserInteractionView {

    String getType();

    LocalDateTime getOccurredAt();

    String getCategories();

    String getIngredients();
}
