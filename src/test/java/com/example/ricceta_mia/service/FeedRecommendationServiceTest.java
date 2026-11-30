package com.example.ricceta_mia.service;

import com.example.ricceta_mia.ai.dto.RankedRecommendation;
import com.example.ricceta_mia.dto.response.PostResponse;
import com.example.ricceta_mia.dto.response.RecommendationResponse;
import com.example.ricceta_mia.entity.Post;
import com.example.ricceta_mia.entity.User;
import com.example.ricceta_mia.enums.PostStatus;
import com.example.ricceta_mia.enums.RecipeCategory;
import com.example.ricceta_mia.repository.PostRepository;
import com.example.ricceta_mia.service.feed.FeedRankingService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FeedRecommendationServiceTest {

    @Mock private FeedRankingService rankingService;
    @Mock private PostRepository postRepository;
    @Mock private PostService postService;

    @InjectMocks private FeedRecommendationService service;

    @Test
    void loadsFreshPostsKeepingRankingOrderAndDroppingNoLongerActiveOnes() {
        when(rankingService.rank(1L, 3)).thenReturn(List.of(
                new RankedRecommendation(30L, "motivo 30", true),
                new RankedRecommendation(10L, "motivo 10", true),
                new RankedRecommendation(20L, "motivo 20", false)));
        Post p10 = post(10L, PostStatus.ACTIVE);
        Post p20 = post(20L, PostStatus.ARCHIVED);
        Post p30 = post(30L, PostStatus.ACTIVE);
        when(postRepository.findAllById(List.of(30L, 10L, 20L))).thenReturn(List.of(p10, p20, p30));
        when(postService.toResponses(eq(List.of(p30, p10)), eq(1L)))
                .thenReturn(List.of(PostResponse.from(p30, 4, true, false), PostResponse.from(p10, 0, false, false)));

        List<RecommendationResponse> result = service.getRecommendations(1L, 3);

        assertThat(result).hasSize(2);
        assertThat(result.get(0).recipe().id()).isEqualTo(30L);
        assertThat(result.get(0).recipe().totalLikes()).isEqualTo(4);
        assertThat(result.get(0).reason()).isEqualTo("motivo 30");
        assertThat(result.get(0).aiGenerated()).isTrue();
        assertThat(result.get(1).recipe().id()).isEqualTo(10L);
    }

    @Test
    void returnsEmptyListWithoutQueryingPostsWhenRankingIsEmpty() {
        when(rankingService.rank(1L, 10)).thenReturn(List.of());

        assertThat(service.getRecommendations(1L, 10)).isEmpty();
        verifyNoInteractions(postRepository, postService);
    }

    private static Post post(Long id, PostStatus status) {
        User author = new User();
        author.setId(99L);
        Post post = new Post();
        post.setId(id);
        post.setTitle("Receita " + id);
        post.setStatus(status);
        post.setCategories(new RecipeCategory[]{RecipeCategory.ITALIAN});
        post.setUser(author);
        return post;
    }
}
