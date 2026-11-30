package com.example.ricceta_mia.ai;

import com.example.ricceta_mia.ai.dto.AiRecommendation;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Component
public class AiRecommendationParser {

    static final int MAX_REASON_LENGTH = 160;

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    public List<AiRecommendation> parse(String rawResponse, Set<Long> candidateIds) {
        if (rawResponse == null || rawResponse.isBlank()) {
            throw new AiResponseException("Resposta da IA vazia");
        }
        JsonNode root;
        try {
            root = jsonMapper.readTree(extractJsonObject(rawResponse));
        } catch (JacksonException e) {
            throw new AiResponseException("Resposta da IA não é um JSON válido", e);
        }
        JsonNode items = root.path("recomendacoes");
        if (!items.isArray()) {
            throw new AiResponseException("Resposta da IA sem a lista 'recomendacoes'");
        }

        List<AiRecommendation> result = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (JsonNode item : items) {
            Long id = readId(item.path("id"));
            if (id == null || !candidateIds.contains(id) || !seen.add(id)) {
                continue;
            }
            result.add(new AiRecommendation(id, cleanReason(item.path("motivo").asString(""))));
        }
        return result;
    }

    private static String extractJsonObject(String raw) {
        int start = raw.indexOf('{');
        int end = raw.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new AiResponseException("Resposta da IA não contém um objeto JSON");
        }
        return raw.substring(start, end + 1);
    }

    private static Long readId(JsonNode node) {
        if (node.isIntegralNumber()) {
            return node.asLong();
        }
        if (node.isString()) {
            try {
                return Long.parseLong(node.asString().trim());
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    private static String cleanReason(String reason) {
        String text = reason.replaceAll("\\s+", " ").trim();
        if (text.length() > MAX_REASON_LENGTH) {
            text = text.substring(0, MAX_REASON_LENGTH - 1).trim() + "…";
        }
        return text.isEmpty() ? null : text;
    }
}
