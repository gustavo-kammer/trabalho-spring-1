package com.example.ricceta_mia.service;

import com.example.ricceta_mia.ai.dto.RankedRecommendation;
import com.example.ricceta_mia.dto.response.PostResponse;
import com.example.ricceta_mia.dto.response.RecommendationResponse;
import com.example.ricceta_mia.entity.Post;
import com.example.ricceta_mia.enums.PostStatus;
import com.example.ricceta_mia.repository.PostRepository;
import com.example.ricceta_mia.service.feed.FeedRankingService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class FeedRecommendationService {

    private final FeedRankingService rankingService;
    private final PostRepository postRepository;
    private final PostService postService;

    public FeedRecommendationService(FeedRankingService rankingService, PostRepository postRepository,
                                     PostService postService) {
        this.rankingService = rankingService;
        this.postRepository = postRepository;
        this.postService = postService;
    }

    @Transactional(readOnly = true)
    public List<RecommendationResponse> getRecommendations(Long userId, int limit) {
        List<RankedRecommendation> ranking = rankingService.rank(userId, limit);
        if (ranking.isEmpty()) {
            return List.of();
        }
        Map<Long, Post> posts = postRepository.findAllById(ranking.stream().map(RankedRecommendation::postId).toList())
                .stream()
                .filter(post -> post.getStatus() == PostStatus.ACTIVE)
                .collect(Collectors.toMap(Post::getId, Function.identity()));

        List<RankedRecommendation> visible = ranking.stream().filter(r -> posts.containsKey(r.postId())).toList();
        List<PostResponse> recipes = postService.toResponses(
                visible.stream().map(r -> posts.get(r.postId())).toList(), userId);

        List<RecommendationResponse> result = new ArrayList<>(visible.size());
        for (int i = 0; i < visible.size(); i++) {
            result.add(new RecommendationResponse(recipes.get(i), visible.get(i).reason(), visible.get(i).aiGenerated()));
        }
        return result;
    }
}
