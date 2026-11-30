package com.example.ricceta_mia.controller;

import com.example.ricceta_mia.doc.FeedControllerDoc;

import com.example.ricceta_mia.config.JWTUserData;
import com.example.ricceta_mia.dto.response.RecommendationResponse;
import com.example.ricceta_mia.service.FeedRecommendationService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/feed")
public class FeedController implements FeedControllerDoc {

    public static final int MAX_LIMIT = 30;

    private final FeedRecommendationService feedRecommendationService;

    public FeedController(FeedRecommendationService feedRecommendationService) {
        this.feedRecommendationService = feedRecommendationService;
    }

    @GetMapping("/recommendations")
    public ResponseEntity<List<RecommendationResponse>> recommendations(
            @RequestParam(defaultValue = "10") int limit,
            @AuthenticationPrincipal JWTUserData currentUser) {
        return ResponseEntity.ok(feedRecommendationService.getRecommendations(currentUser.userId(), limit));
    }
}
