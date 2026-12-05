package com.practice.likelionhackathoncesco.domain.post.service;

import com.practice.likelionhackathoncesco.domain.post.repository.PostRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class PopularSnapshotScheduler {

    private final PostRepository postRepository;

    @Scheduled(fixedDelayString = "${post.popular-snapshot.sync-interval-ms}")
    @Transactional
    public void syncPopularSnapshot() {
        log.info("[PopularSnapshotScheduler] popularSnapshot 동기화 시작");
        try {
            postRepository.syncAllPopularSnapshot();
            log.info("[PopularSnapshotScheduler] popularSnapshot 동기화 완료");
        } catch (Exception e) {
            log.error("[PopularSnapshotScheduler] popularSnapshot 동기화 실패: {}", e.getMessage());
        }
    }
}
