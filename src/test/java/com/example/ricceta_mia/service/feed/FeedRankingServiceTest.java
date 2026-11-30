package com.example.ricceta_mia.service.feed;

import com.example.ricceta_mia.ai.AiResponseException;
import com.example.ricceta_mia.ai.RecipeRecommendationAssistant;
import com.example.ricceta_mia.ai.dto.AiRecommendation;
import com.example.ricceta_mia.ai.dto.RankedRecommendation;
import com.example.ricceta_mia.ai.dto.RecommendationCandidate;
import com.example.ricceta_mia.enums.RecipeCategory;
import com.example.ricceta_mia.repository.LikeRepository;
import com.example.ricceta_mia.repository.PostRepository;
import com.example.ricceta_mia.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static com.example.ricceta_mia.service.feed.FeedTestData.USER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FeedRankingServiceTest {

    @Mock private PostRepository postRepository;
    @Mock private LikeRepository likeRepository;
    @Mock private UserService userService;
    @Mock private RecipeRecommendationAssistant assistant;

    private FeedRankingService service;

    @BeforeEach
    void setUp() {
        TasteProfileCalculator calculator = new TasteProfileCalculator(30);
        service = new FeedRankingService(postRepository, likeRepository, userService, calculator,
                new CandidateSelector(calculator), assistant, 8, 0.25);
        when(userService.getActiveUser(USER_ID)).thenReturn(FeedTestData.user());
        lenient().when(likeRepository.countActiveByPostIds(anyList())).thenReturn(List.of());
    }

    private void givenUserWithInteractions() {
        when(postRepository.findUserInteractions(eq(USER_ID), anyInt())).thenReturn(FeedTestData.italianInteractions());
        when(postRepository.findRecommendationPool(eq(USER_ID), anyString(), anyInt())).thenReturn(FeedTestData.pool());
    }

    @Test
    void usesAiOrderAndReasonsAndFillsRemainingSlotsDeterministically() {
        givenUserWithInteractions();
        when(assistant.isAvailable()).thenReturn(true);
        when(assistant.rankRecipes(any(), anyList(), eq(5))).thenReturn(List.of(
                new AiRecommendation(102L, "Para sair da rotina com algo grego"),
                new AiRecommendation(4L, "Porque você costuma preparar massas italianas")));

        List<RankedRecommendation> result = service.rank(USER_ID, 5);

        assertThat(result).hasSize(5);
        assertThat(result.get(0)).isEqualTo(new RankedRecommendation(102L, "Para sair da rotina com algo grego", true));
        assertThat(result.get(1)).isEqualTo(new RankedRecommendation(4L, "Porque você costuma preparar massas italianas", true));
        assertThat(result.subList(2, 5)).allSatisfy(item -> {
            assertThat(item.aiGenerated()).isFalse();
            assertThat(item.reason()).isNotBlank();
            assertThat(item.postId()).isNotIn(102L, 4L);
        });
    }

    @Test
    void sendsOnlyPreselectedCandidatesIncludingSomeOutsideTheProfile() {
        givenUserWithInteractions();
        when(assistant.isAvailable()).thenReturn(true);
        when(assistant.rankRecipes(any(), anyList(), anyInt())).thenReturn(List.of(new AiRecommendation(1L, "x")));

        service.rank(USER_ID, 5);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<RecommendationCandidate>> captor = ArgumentCaptor.forClass(List.class);
        verify(assistant).rankRecipes(any(), captor.capture(), eq(5));
        List<RecommendationCandidate> candidates = captor.getValue();
        assertThat(candidates).hasSize(8);
        assertThat(candidates).filteredOn(RecommendationCandidate::exploration).hasSize(2);
    }

    @Test
    void fallsBackToDeterministicRankingWhenAiFails() {
        givenUserWithInteractions();
        when(assistant.isAvailable()).thenReturn(true);
        when(assistant.rankRecipes(any(), anyList(), anyInt())).thenThrow(new RuntimeException("timeout"));

        List<RankedRecommendation> result = service.rank(USER_ID, 5);

        assertDeterministic(result, 5);
        assertThat(result.getFirst().reason()).startsWith("Da categoria Italiana");
    }

    @Test
    void fallsBackWhenAiResponseIsInvalid() {
        givenUserWithInteractions();
        when(assistant.isAvailable()).thenReturn(true);
        when(assistant.rankRecipes(any(), anyList(), anyInt()))
                .thenThrow(new AiResponseException("Resposta da IA não é um JSON válido"));

        assertDeterministic(service.rank(USER_ID, 5), 5);
    }

    @Test
    void fallsBackWhenAiReturnsNoValidId() {
        givenUserWithInteractions();
        when(assistant.isAvailable()).thenReturn(true);
        when(assistant.rankRecipes(any(), anyList(), anyInt())).thenReturn(List.of());

        assertDeterministic(service.rank(USER_ID, 5), 5);
    }

    @Test
    void doesNotCallAiWhenItIsNotConfigured() {
        givenUserWithInteractions();
        when(assistant.isAvailable()).thenReturn(false);

        assertDeterministic(service.rank(USER_ID, 5), 5);
        verify(assistant, never()).rankRecipes(any(), anyList(), anyInt());
    }

    @Test
    void usesDefaultReasonWhenAiOmitsIt() {
        givenUserWithInteractions();
        when(assistant.isAvailable()).thenReturn(true);
        when(assistant.rankRecipes(any(), anyList(), anyInt())).thenReturn(List.of(new AiRecommendation(1L, null)));

        RankedRecommendation first = service.rank(USER_ID, 3).getFirst();

        assertThat(first.postId()).isEqualTo(1L);
        assertThat(first.aiGenerated()).isTrue();
        assertThat(first.reason()).startsWith("Da categoria Italiana");
    }

    @Test
    void neverReturnsMoreThanTheLimit() {
        givenUserWithInteractions();
        when(assistant.isAvailable()).thenReturn(true);
        when(assistant.rankRecipes(any(), anyList(), anyInt())).thenReturn(List.of(
                new AiRecommendation(1L, "a"), new AiRecommendation(2L, "b"), new AiRecommendation(3L, "c")));

        assertThat(service.rank(USER_ID, 2)).extracting(RankedRecommendation::postId).containsExactly(1L, 2L);
    }

    @Test
    void coldStartReturnsPopularRecipesWithoutCallingAi() {
        when(userService.getActiveUser(USER_ID)).thenReturn(FeedTestData.user(RecipeCategory.GREEK));
        when(postRepository.findUserInteractions(eq(USER_ID), anyInt())).thenReturn(List.of());
        when(postRepository.findPopularForColdStart(eq(USER_ID), eq("{GREEK}"), any(LocalDateTime.class), eq(3)))
                .thenReturn(List.of(
                        FeedTestData.post(101L, RecipeCategory.GREEK, "iogurte"),
                        FeedTestData.post(7L, RecipeCategory.ITALIAN, "massa"),
                        FeedTestData.post(8L, RecipeCategory.ITALIAN, "massa")));
        when(likeRepository.countActiveByPostIds(anyList())).thenReturn(List.<Object[]>of(new Object[]{7L, 12L}));

        List<RankedRecommendation> result = service.rank(USER_ID, 3);

        assertThat(result).containsExactly(
                new RankedRecommendation(101L, "Da categoria Grega, uma das suas preferidas", false),
                new RankedRecommendation(7L, RecommendationReasons.POPULAR, false),
                new RankedRecommendation(8L, RecommendationReasons.RECENT, false));
        verifyNoInteractions(assistant);
        verify(postRepository, never()).findRecommendationPool(any(), any(), anyInt());
    }

    @Test
    void returnsEmptyWhenThereIsNothingToRecommend() {
        when(postRepository.findUserInteractions(eq(USER_ID), anyInt())).thenReturn(FeedTestData.italianInteractions());
        when(postRepository.findRecommendationPool(eq(USER_ID), anyString(), anyInt())).thenReturn(List.of());

        assertThat(service.rank(USER_ID, 5)).isEmpty();
        verifyNoInteractions(assistant);
    }

    private static void assertDeterministic(List<RankedRecommendation> result, int limit) {
        assertThat(result).hasSize(limit);
        assertThat(result).allSatisfy(item -> {
            assertThat(item.aiGenerated()).isFalse();
            assertThat(item.reason()).isNotBlank();
        });
        assertThat(result.subList(0, 4)).extracting(RankedRecommendation::postId).allMatch(id -> id < 100);
        assertThat(result.get(4).postId()).isGreaterThan(100L);
        assertThat(result.get(4).reason()).isEqualTo(RecommendationReasons.EXPLORATION);
    }
}
