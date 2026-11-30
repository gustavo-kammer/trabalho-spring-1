package com.example.ricceta_mia.service.feed;

import com.example.ricceta_mia.entity.Post;
import com.example.ricceta_mia.entity.User;
import com.example.ricceta_mia.enums.RecipeCategory;
import com.example.ricceta_mia.repository.UserInteractionView;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

final class FeedTestData {

    static final Long USER_ID = 1L;

    private FeedTestData() {
    }

    record Row(String type, LocalDateTime occurredAt, String categories, String ingredients)
            implements UserInteractionView {
        @Override public String getType() { return type; }
        @Override public LocalDateTime getOccurredAt() { return occurredAt; }
        @Override public String getCategories() { return categories; }
        @Override public String getIngredients() { return ingredients; }
    }

    static User user(RecipeCategory... preferred) {
        User user = new User();
        user.setId(USER_ID);
        user.setPreferredCategories(preferred);
        return user;
    }

    static List<UserInteractionView> italianInteractions() {
        LocalDateTime now = LocalDateTime.now();
        return List.of(
                new Row("AUTHORED", now.minusDays(2), "ITALIAN", "2 tomates\nespaguete"),
                new Row("LIKE", now.minusDays(1), "ITALIAN,VEGETARIAN", "tomate\nmanjericão"));
    }

    static List<Post> pool() {
        List<Post> posts = new ArrayList<>();
        for (long id = 1; id <= 6; id++) {
            posts.add(post(id, RecipeCategory.ITALIAN, "tomate\nmassa"));
        }
        for (long id = 101; id <= 104; id++) {
            posts.add(post(id, RecipeCategory.GREEK, "iogurte\npepino"));
        }
        return posts;
    }

    static Post post(Long id, RecipeCategory category, String ingredients) {
        Post post = new Post();
        post.setId(id);
        post.setTitle("Receita " + id);
        post.setCategories(new RecipeCategory[]{category});
        post.setIngredients(ingredients);
        post.setCreatedAt(LocalDateTime.now().minusDays(id));
        post.setUser(user());
        return post;
    }
}
