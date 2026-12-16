package com.example.hrm_demo_api.filter;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import com.example.hrm_demo_api.config.RequestLogContextConfig;
import com.example.hrm_demo_api.service.ApplicationLogService;
import com.example.hrm_demo_api.service.ApplicationLogService.Severity;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.cors.CorsUtils;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class RequestLoggingFilter extends OncePerRequestFilter {

    private static final List<String> ALLOWED_QUERY_PARAMETERS =
            List.of("page", "size", "sort","entityType","entityId","level");

    private final ApplicationLogService applicationLogService;

    public static final String REQUEST_ID_ATTRIBUTE = "requestId";

    public RequestLoggingFilter(ApplicationLogService applicationLogService) {
        this.applicationLogService = applicationLogService;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String apiPrefix = request.getContextPath() + "/api/";
        return !request.getRequestURI().startsWith(apiPrefix)
                || CorsUtils.isPreFlightRequest(request);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        long startedAt = System.nanoTime();
        String requestId = UUID.randomUUID().toString();

        request.setAttribute(REQUEST_ID_ATTRIBUTE, requestId);
        response.setHeader("X-Request-ID", requestId);

        try (var requestContext = MDC.putCloseable("requestId", requestId)) {
            applicationLogService.log(
                    Severity.INFO,
                    "HTTP_REQUEST_STARTED",
                    "requestId=%s method=%s query=%s"
                            .formatted(requestId, request.getMethod(), safeQuery(request)),
                    null
            );

            boolean exceptionEscaped = false;

            try {
                filterChain.doFilter(request, response);
            } catch (IOException | ServletException | RuntimeException exception) {
                exceptionEscaped = true;

                Long userId = (Long) request.getAttribute(
                        RequestLogContextConfig.USER_ID_ATTRIBUTE
                );

                applicationLogService.log(
                        Severity.ERROR,
                        "HTTP_REQUEST_FAILED",
                        "requestId=%s method=%s exception=%s"
                                .formatted(
                                        requestId,
                                        request.getMethod(),
                                        exception.getClass().getName()
                                ),
                        userId
                );

                throw exception;
            } finally {
                int status = exceptionEscaped && !response.isCommitted()
                        ? HttpServletResponse.SC_INTERNAL_SERVER_ERROR
                        : response.getStatus();

                long durationMs = TimeUnit.NANOSECONDS.toMillis(
                        System.nanoTime() - startedAt
                );

                Object matchedRoute = request.getAttribute(
                        HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE
                );
                String route = matchedRoute == null ? "(unmapped)" : matchedRoute.toString();

                Long userId = (Long) request.getAttribute(
                        RequestLogContextConfig.USER_ID_ATTRIBUTE
                );

                applicationLogService.log(
                        severityFor(status),
                        "HTTP_REQUEST_COMPLETED",
                        "requestId=%s route=%s status=%d durationMs=%d"
                                .formatted(requestId, route, status, durationMs),
                        userId
                );
            }
        }
    }

    private String safeQuery(HttpServletRequest request) {
        String rawQuery = request.getQueryString();

        if (rawQuery == null || rawQuery.isBlank()) {
            return "{}";
        }
        if (rawQuery.length() > 2048) {
            return "[omitted]";
        }

        var queryParameters = UriComponentsBuilder.fromPath("/")
                .query(rawQuery)
                .build()
                .getQueryParams();

        var safeParameters = new LinkedHashMap<String, String>();

        for (String name : ALLOWED_QUERY_PARAMETERS) {
            String value = queryParameters.getFirst(name);
            if (value != null && value.matches("[A-Za-z0-9_.%,-]{1,40}")) {
                safeParameters.put(name, value);
            }
        }

        return safeParameters.toString();
    }

    private Severity severityFor(int status) {
        if (status >= 500) {
            return Severity.ERROR;
        }
        if (status >= 400) {
            return Severity.WARN;
        }
        return Severity.INFO;
    }
}