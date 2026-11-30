package com.example.ricceta_mia.ai;

import com.example.ricceta_mia.ai.dto.AiRecommendation;
import com.example.ricceta_mia.ai.dto.RecommendationCandidate;
import com.example.ricceta_mia.ai.dto.TasteProfile;
import com.example.ricceta_mia.enums.RecipeCategory;
import com.example.ricceta_mia.service.feed.RecommendationReasons;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.input.Prompt;
import dev.langchain4j.model.input.PromptTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class OpenAiRecipeRecommendationAssistant implements RecipeRecommendationAssistant {

    static final String PROMPT_FILE = "prompts/recomendar-receitas.st";
    private static final int MAX_TITLE_LENGTH = 120;

    private final ObjectProvider<ChatModel> chatModel;
    private final AiRecommendationParser parser;
    private final PromptTemplate template;
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    public OpenAiRecipeRecommendationAssistant(ObjectProvider<ChatModel> chatModel, AiRecommendationParser parser) {
        this.chatModel = chatModel;
        this.parser = parser;
        this.template = PromptTemplate.from(loadTemplate());
    }

    @Override
    public boolean isAvailable() {
        return chatModel.getIfAvailable() != null;
    }

    @Override
    public List<AiRecommendation> rankRecipes(TasteProfile profile, List<RecommendationCandidate> candidates, int limit) {
        ChatModel model = chatModel.getIfAvailable();
        if (model == null) {
            throw new AiResponseException("IA não configurada (OPENAI_API_KEY ausente)");
        }
        String response = model.chat(buildPrompt(profile, candidates, limit).text());
        Set<Long> ids = candidates.stream().map(RecommendationCandidate::postId).collect(Collectors.toSet());
        return parser.parse(response, ids);
    }

    Prompt buildPrompt(TasteProfile profile, List<RecommendationCandidate> candidates, int limit) {
        return template.apply(Map.of(
                "categorias", describeCategories(profile),
                "ingredientes", describeIngredients(profile),
                "candidatos", describeCandidates(candidates),
                "limite", Math.min(limit, candidates.size())));
    }

    private static String describeCategories(TasteProfile profile) {
        List<RecipeCategory> top = profile.topCategories(5);
        return top.isEmpty() ? "(nenhuma)" : top.stream().map(RecommendationReasons::label).collect(Collectors.joining(", "));
    }

    private static String describeIngredients(TasteProfile profile) {
        List<String> top = profile.topIngredients(8);
        return top.isEmpty() ? "(nenhum)" : String.join(", ", top);
    }

    private String describeCandidates(List<RecommendationCandidate> candidates) {
        List<Map<String, Object>> items = candidates.stream().map(c -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", c.postId());
            item.put("titulo", sanitize(c.title()));
            item.put("categorias", c.categories().stream().map(RecommendationReasons::label).toList());
            item.put("ingredientes", c.mainIngredients());
            return item;
        }).toList();
        return jsonMapper.writeValueAsString(items);
    }

    private static String sanitize(String title) {
        String text = title == null ? "" : title.replaceAll("[\\r\\n\\t]+", " ").trim();
        return text.length() > MAX_TITLE_LENGTH ? text.substring(0, MAX_TITLE_LENGTH) : text;
    }

    private static String loadTemplate() {
        try {
            return new ClassPathResource(PROMPT_FILE).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível ler " + PROMPT_FILE, e);
        }
    }
}
