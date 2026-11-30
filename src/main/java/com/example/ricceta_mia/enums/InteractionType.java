package com.example.ricceta_mia.enums;

import lombok.Getter;

@Getter
public enum InteractionType {
    AUTHORED(3.0),
    FAVORITE(2.5),
    LIKE(1.5),
    COMMENT(1.0);

    private final double weight;

    InteractionType(double weight) {
        this.weight = weight;
    }
}
