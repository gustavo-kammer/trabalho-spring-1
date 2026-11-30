package com.example.ricceta_mia.ai;

import com.example.ricceta_mia.ai.dto.AiRecommendation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AiRecommendationParserTest {

    private static final Set<Long> CANDIDATES = Set.of(1L, 2L, 3L);

    private final AiRecommendationParser parser = new AiRecommendationParser();

    @Test
    void parsesValidResponseKeepingOrder() {
        List<AiRecommendation> result = parser.parse("""
                {"recomendacoes": [
                  {"id": 3, "motivo": "Porque você costuma preparar massas italianas"},
                  {"id": 1, "motivo": "Leva tomate, que você adora"}
                ]}""", CANDIDATES);

        assertThat(result).containsExactly(
                new AiRecommendation(3L, "Porque você costuma preparar massas italianas"),
                new AiRecommendation(1L, "Leva tomate, que você adora"));
    }

    @Test
    void discardsIdsOutsideCandidatesDuplicatesAndMissingIds() {
        List<AiRecommendation> result = parser.parse("""
                {"recomendacoes": [
                  {"id": 99, "motivo": "inventado"},
                  {"id": 2, "motivo": "ok"},
                  {"id": 2, "motivo": "repetido"},
                  {"motivo": "sem id"},
                  {"id": "abc", "motivo": "id inválido"},
                  {"id": "1", "motivo": "id como texto"}
                ]}""", CANDIDATES);

        assertThat(result).extracting(AiRecommendation::postId).containsExactly(2L, 1L);
        assertThat(result.getFirst().reason()).isEqualTo("ok");
    }

    @Test
    void acceptsJsonWrappedInMarkdownFence() {
        List<AiRecommendation> result = parser.parse("""
                Aqui está:
                ```json
                {"recomendacoes": [{"id": 1, "motivo": "x"}]}
                ```""", CANDIDATES);

        assertThat(result).extracting(AiRecommendation::postId).containsExactly(1L);
    }

    @Test
    void truncatesLongReasonAndTreatsBlankAsNull() {
        String longReason = "a".repeat(500);
        List<AiRecommendation> result = parser.parse(
                "{\"recomendacoes\":[{\"id\":1,\"motivo\":\"" + longReason + "\"},{\"id\":2,\"motivo\":\"  \"}]}",
                CANDIDATES);

        assertThat(result.get(0).reason()).hasSize(AiRecommendationParser.MAX_REASON_LENGTH).endsWith("…");
        assertThat(result.get(1).reason()).isNull();
    }

    @Test
    void rejectsInvalidJson() {
        assertThatThrownBy(() -> parser.parse("{recomendacoes: [", CANDIDATES))
                .isInstanceOf(AiResponseException.class);
        assertThatThrownBy(() -> parser.parse("não sei responder", CANDIDATES))
                .isInstanceOf(AiResponseException.class);
        assertThatThrownBy(() -> parser.parse("", CANDIDATES))
                .isInstanceOf(AiResponseException.class);
    }

    @Test
    void rejectsJsonWithoutExpectedList() {
        assertThatThrownBy(() -> parser.parse("{\"ids\": [1, 2]}", CANDIDATES))
                .isInstanceOf(AiResponseException.class);
    }
}
