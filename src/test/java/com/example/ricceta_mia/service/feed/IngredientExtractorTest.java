package com.example.ricceta_mia.service.feed;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class IngredientExtractorTest {

    @Test
    void removesQuantitiesUnitsAccentsAndDescriptors() {
        String text = """
                500g de espaguete
                2 tomates maduros picados
                1/2 xícara (chá) de leite
                2 colheres de sopa de manteiga
                Queijo parmesão ralado a gosto
                """;

        assertThat(IngredientExtractor.extract(text))
                .containsExactly("espaguete", "tomates", "leite", "manteiga", "queijo parmesao");
    }

    @Test
    void ignoresBasicIngredientsAndSplitsCommasAndAnd() {
        assertThat(IngredientExtractor.extract("sal e pimenta a gosto, 3 ovos, azeite, farinha de trigo"))
                .containsExactly("ovos", "farinha de trigo");
    }

    @Test
    void keyIsTheSingularFirstWord() {
        assertThat(IngredientExtractor.extractKeys("2 tomates\n200 g de farinha de trigo\n3 limões"))
                .containsExactly("tomate", "farinha", "limao");
    }

    @Test
    void handlesEmptyText() {
        assertThat(IngredientExtractor.extract(null)).isEmpty();
        assertThat(IngredientExtractor.extract("   ")).isEmpty();
    }
}
