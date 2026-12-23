package com.practice.likelionhackathoncesco.global.filter;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
@RequiredArgsConstructor
public class AnalysisConnectionUsageFilter extends OncePerRequestFilter {

    private final MeterRegistry meterRegistry;

    // 등기부등본 분석 URL 요청일때만 이 filter 적용
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().equals("/api/analysis-reports/analysis-result");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        // 요청 전 usage 기록
        double usageBefore = getConnectionUsage();
        long startTime = System.currentTimeMillis();

        // 이 안에서 요청이 애플리케이션을 돈다.
        filterChain.doFilter(request, response);

        // 요청 후 usage 기록
        long totalTime = System.currentTimeMillis() - startTime;
        double usageAfter = getConnectionUsage();

        log.info(
                "[커넥션 측정] 요청 전체 시간={}ms, hikaricp.connections.usage 증가량={}ms",
                totalTime,
                usageAfter - usageBefore);
    }

    // usage 지표 수집
    private double getConnectionUsage() {
        Timer timer = meterRegistry.find("hikaricp.connections.usage").timer();
        return timer != null ? timer.totalTime(TimeUnit.MILLISECONDS) : 0.0;
    }
}
