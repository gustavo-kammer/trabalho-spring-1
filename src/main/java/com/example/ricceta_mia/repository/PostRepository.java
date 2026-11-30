package com.example.ricceta_mia.repository;

import com.example.ricceta_mia.entity.Post;
import com.example.ricceta_mia.enums.PostStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface PostRepository extends JpaRepository<Post, Long> {

    Optional<Post> findByIdAndStatusNot(Long id, PostStatus status);

    List<Post> findAllByStatusOrderByCreatedAtDesc(PostStatus status);

    List<Post> findAllByUserIdAndStatusOrderByCreatedAtDesc(Long userId, PostStatus status);

    @Query(value = "SELECT * FROM posts p " +
            "WHERE p.status = 'ACTIVE' AND CAST(:category AS recipe_category) = ANY (p.categories) " +
            "ORDER BY p.created_at DESC", nativeQuery = true)
    List<Post> findAllActiveByCategory(@Param("category") String category);

    @Query(value = "SELECT i.type AS \"type\", i.occurred_at AS \"occurredAt\", " +
            "array_to_string(p.categories, ',') AS \"categories\", p.ingredients AS \"ingredients\" " +
            "FROM (" +
            "  SELECT 'AUTHORED' AS type, p0.id AS post_id, p0.created_at AS occurred_at FROM posts p0 " +
            "    WHERE p0.user_id = :userId" +
            "  UNION ALL SELECT 'LIKE', l.post_id, l.created_at FROM likes l " +
            "    WHERE l.user_id = :userId AND l.deleted_at IS NULL" +
            "  UNION ALL SELECT 'FAVORITE', f.post_id, f.created_at FROM favorites f " +
            "    WHERE f.user_id = :userId AND f.deleted_at IS NULL" +
            "  UNION ALL SELECT 'COMMENT', c.post_id, MAX(c.created_at) FROM comments c " +
            "    WHERE c.user_id = :userId AND c.deleted_at IS NULL GROUP BY c.post_id" +
            ") i JOIN posts p ON p.id = i.post_id " +
            "WHERE p.status <> 'DELETED' " +
            "ORDER BY i.occurred_at DESC LIMIT :max", nativeQuery = true)
    List<UserInteractionView> findUserInteractions(@Param("userId") Long userId, @Param("max") int max);

    @Query(value = "SELECT p.* FROM posts p " +
            "WHERE p.status = 'ACTIVE' AND p.user_id <> :userId " +
            "AND NOT EXISTS (SELECT 1 FROM likes l WHERE l.post_id = p.id AND l.user_id = :userId AND l.deleted_at IS NULL) " +
            "AND NOT EXISTS (SELECT 1 FROM favorites f WHERE f.post_id = p.id AND f.user_id = :userId AND f.deleted_at IS NULL) " +
            "AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.post_id = p.id AND c.user_id = :userId AND c.deleted_at IS NULL) " +
            "ORDER BY (p.categories && CAST(:categories AS recipe_category[])) DESC, p.created_at DESC " +
            "LIMIT :max", nativeQuery = true)
    List<Post> findRecommendationPool(@Param("userId") Long userId, @Param("categories") String categories,
                                      @Param("max") int max);

    @Query(value = "SELECT p.* FROM posts p " +
            "LEFT JOIN likes l ON l.post_id = p.id AND l.deleted_at IS NULL AND l.created_at >= :since " +
            "WHERE p.status = 'ACTIVE' AND p.user_id <> :userId " +
            "GROUP BY p.id " +
            "ORDER BY (p.categories && CAST(:categories AS recipe_category[])) DESC, COUNT(l.id) DESC, p.created_at DESC " +
            "LIMIT :max", nativeQuery = true)
    List<Post> findPopularForColdStart(@Param("userId") Long userId, @Param("categories") String categories,
                                       @Param("since") LocalDateTime since, @Param("max") int max);

}
