package com.example.ricceta_mia.doc;

import com.example.ricceta_mia.config.JWTUserData;
import com.example.ricceta_mia.config.OpenAPIConfig;
import com.example.ricceta_mia.controller.FeedController;
import com.example.ricceta_mia.dto.response.RecommendationResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;

import java.util.List;

@Tag(name = "Feed", description = "Feed personalizado \"Para você\", com recomendações de receitas por IA.")
@SecurityRequirement(name = OpenAPIConfig.SECURITY_SCHEME_NAME)
@ApiResponses({
        @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado",
                content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))),
        @ApiResponse(responseCode = "500", description = "Erro interno inesperado",
                content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
})
public interface FeedControllerDoc {

    @Operation(summary = "Recomenda receitas para o usuário autenticado",
            description = "Monta o feed \"Para você\" a partir das receitas que o usuário publicou, curtiu, favoritou e "
                    + "comentou (interações recentes pesam mais). Receitas próprias e já curtidas, favoritadas ou "
                    + "comentadas ficam de fora. Uma pré-seleção feita no banco é ordenada pela IA, que também escreve "
                    + "o motivo de cada recomendação (aiGenerated = true). Se a IA estiver indisponível, demorar ou "
                    + "responder fora do formato, vale o ranking calculado pela API, com um motivo padrão "
                    + "(aiGenerated = false). Usuários sem interações recebem receitas populares e recentes, sem IA. "
                    + "O ranking fica em cache por alguns minutos; curtidas e contadores são sempre atuais.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Operação realizada com sucesso",
                    content = @Content(mediaType = "application/json",
                            array = @ArraySchema(schema = @Schema(implementation = RecommendationResponse.class)))),
            @ApiResponse(responseCode = "400", description = "Parâmetro limit fora do intervalo permitido",
                    content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Usuário não encontrado ou não visível",
                    content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    })
    ResponseEntity<List<RecommendationResponse>> recommendations(
            @Parameter(description = "Quantidade de receitas (1 a 30)", example = "10",
                    schema = @Schema(minimum = "1", maximum = "30", defaultValue = "10"))
            @Min(1) @Max(FeedController.MAX_LIMIT) int limit,
            @Parameter(hidden = true) JWTUserData currentUser);
}
