package com.practice.likelionhackathoncesco.domain.post.entity;

import com.practice.likelionhackathoncesco.domain.comment.entity.Comment;
import com.practice.likelionhackathoncesco.domain.like.entity.Like;
import com.practice.likelionhackathoncesco.domain.user.entity.User;
import com.practice.likelionhackathoncesco.global.common.BaseTimeEntity;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Entity
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(
        name = "post",
        indexes = {
                @Index(
                        name = "idx_post_road_building_created",
                        columnList = "road_code, building_number, created_at"),
                @Index(
                        name = "idx_post_road_building_popular",
                        columnList = "road_code, building_number, popular_snapshot, post_id")
        })
public class Post extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long postId; // 게시글 고유 번호

    @Column(nullable = false)
    private String content; // 게시글 내용

    @Column(nullable = false)
    private String roadCode; // 도로명 코드

    @Column(nullable = false)
    private String buildingNumber; // 건물 본번

    @Builder.Default
    @Column(nullable = false)
    private Integer likeCount = 0; // 좋아요 수

    @Builder.Default
    @Column(nullable = false)
    private Integer popularSnapshot = 0; // 인기순 스냅샷

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user; // 사용자 ID(FK)

    @OneToMany(mappedBy = "post", cascade = CascadeType.REMOVE, orphanRemoval = true)
    private List<Like> likes = new ArrayList<>();

    @OneToMany(mappedBy = "post", cascade = CascadeType.REMOVE, orphanRemoval = true)
    private List<Comment> comments = new ArrayList<>();

    public void update(String content) {
        this.content = content;
    }
}
