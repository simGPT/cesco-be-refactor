package com.practice.likelionhackathoncesco.domain.post.repository;

import com.practice.likelionhackathoncesco.domain.post.entity.Post;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface PostRepository extends JpaRepository<Post, Long> {

    // 모든 게시글의 popular_snapshot 을 like_count 에 동기화 하는 메서드
    @Modifying
    @Query("UPDATE Post p SET p.popularSnapshot = p.likeCount WHERE p.popularSnapshot <> p.likeCount")
    int syncAllPopularSnapshot();

    // 좋아요 수 + 1 메서드
    @Modifying
    @Query("UPDATE Post p SET p.likeCount = p.likeCount+1 where p.postId = :postId")
    void increaseLikeCount(@Param("postId") Long postId);

    // 좋아요 수 - 1 메서드
    @Modifying
    @Query("UPDATE Post p SET p.likeCount = p.likeCount-1 where p.postId = :postId AND p.likeCount>0")
    void decreaseLikeCount(@Param("postId") Long postId);

    // 도로명코드+건물본번 별 게시글 최신순 커서 페이지네이션 조회
    @Query(
            """
                    SELECT p FROM Post p
                    WHERE p.roadCode = :roadCode AND p.buildingNumber = :buildingNumber
                      AND (p.createdAt < :createdAt OR (p.createdAt = :createdAt AND p.postId < :postId))
                    ORDER BY p.createdAt DESC, p.postId DESC
                    """)
    List<Post> findAllByLatestCursor(
            @Param("roadCode") String roadCode,
            @Param("buildingNumber") String buildingNumber,
            @Param("createdAt") LocalDateTime createdAt,
            @Param("postId") Long postId,
            Pageable pageable);

    // 도로명코드+건물본번 별 게시글 인기순 커서 페이지네이션 조회
    @Query(
            """
                    SELECT p FROM Post p
                    WHERE p.roadCode = :roadCode AND p.buildingNumber = :buildingNumber
                      AND (p.popularSnapshot < :popularSnapshot OR (p.popularSnapshot = :popularSnapshot AND p.postId < :postId))
                    ORDER BY p.popularSnapshot DESC, p.postId DESC
                    """)
    List<Post> findAllByPopularCursor(
            @Param("roadCode") String roadCode,
            @Param("buildingNumber") String buildingNumber,
            @Param("popularSnapshot") Integer popularSnapshot,
            @Param("postId") Long postId,
            Pageable pageable);
}
