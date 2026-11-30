package com.example.ricceta_mia.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

public record RecommendationResponse(
        @Schema(description = "Receita recomendada, com curtidas e favoritos atualizados") PostResponse recipe,
        @Schema(description = "Motivo da recomendação", example = "Porque você costuma preparar massas italianas")
        String reason,
        @Schema(description = "Se a ordem e o motivo vieram da IA. false indica ranking determinístico "
                + "(IA indisponível ou usuário sem interações)") boolean aiGenerated) {
}
