package com.coinbootcamp.be.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * 모든 HTTP 요청(웹소켓 최초 핸드셰이크 포함)을 INFO로 로깅한다.
 * 앱인토스 심사 중 "실제 리뷰어가 언제 들어왔는지 / 얼마나 걸렸는지"를 서버 로그만으로
 * 확인할 수 있도록 하기 위한 관측성 강화용 필터 (2026-08-24).
 *
 * docker logs coin-bootcamp-be 로 바로 보인다 (application.yml의
 * logging.level.com.coinbootcamp: INFO 설정 그대로 사용, 별도 설정 불필요).
 */
@Slf4j
@Component
public class RequestLoggingFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        long startedAt = System.currentTimeMillis();
        try {
            filterChain.doFilter(request, response);
        } finally {
            long elapsedMs = System.currentTimeMillis() - startedAt;
            log.info(
                    "[HTTP] {} {} -> {} ({}ms) ip={} ua=\"{}\"",
                    request.getMethod(),
                    request.getRequestURI() + (request.getQueryString() != null ? "?" + request.getQueryString() : ""),
                    response.getStatus(),
                    elapsedMs,
                    resolveClientIp(request),
                    request.getHeader("User-Agent")
            );
        }
    }

    private String resolveClientIp(HttpServletRequest request) {
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            // nginx가 X-Forwarded-For에 원 클라이언트 IP를 첫 번째로 붙여준다.
            return forwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
