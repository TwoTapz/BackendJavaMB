package com.maybank.cards.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestResponseLoggingFilter extends OncePerRequestFilter {

    static final String REQUEST_ID_HEADER = "X-Request-Id";
    private static final String MDC_KEY = "requestId";
    private static final int MAX_BODY_CHARS = 2000;
    private static final int MAX_CACHED_BYTES = 8192;
    private static final Logger log = LoggerFactory.getLogger("api.traffic");

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String requestId = resolveRequestId(request);
        MDC.put(MDC_KEY, requestId);
        response.setHeader(REQUEST_ID_HEADER, requestId);

        ContentCachingRequestWrapper wrappedRequest = new ContentCachingRequestWrapper(request, MAX_CACHED_BYTES);
        ContentCachingResponseWrapper wrappedResponse = new ContentCachingResponseWrapper(response);
        long startedAt = System.nanoTime();
        try {
            chain.doFilter(wrappedRequest, wrappedResponse);
        } finally {
            long tookMs = (System.nanoTime() - startedAt) / 1_000_000;
            logRequest(wrappedRequest);
            logResponse(wrappedResponse, tookMs);
            wrappedResponse.copyBodyToResponse();
            MDC.remove(MDC_KEY);
        }
    }

    private void logRequest(ContentCachingRequestWrapper request) {
        String query = request.getQueryString() == null ? "" : "?" + request.getQueryString();
        log.info("REQUEST  {} {}{} headers={} body={}",
                request.getMethod(), request.getRequestURI(), query,
                headers(request), body(request.getContentAsByteArray(), request.getContentType(), request.getCharacterEncoding()));
    }

    private void logResponse(ContentCachingResponseWrapper response, long tookMs) {
        log.info("RESPONSE status={} took={}ms body={}",
                response.getStatus(), tookMs,
                body(response.getContentAsByteArray(), response.getContentType(), response.getCharacterEncoding()));
    }

    private static String resolveRequestId(HttpServletRequest request) {
        String incoming = request.getHeader(REQUEST_ID_HEADER);
        if (incoming != null && incoming.matches("[A-Za-z0-9-]{1,64}")) {
            return incoming;
        }
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private static Map<String, String> headers(HttpServletRequest request) {
        Map<String, String> headers = new LinkedHashMap<>();
        for (String name : Collections.list(request.getHeaderNames())) {
            headers.put(name, LogMasker.headerValue(name, request.getHeader(name)));
        }
        return headers;
    }

    private static String body(byte[] content, String contentType, String encoding) {
        if (content.length == 0) {
            return "-";
        }
        if (contentType != null && !(contentType.contains("json") || contentType.startsWith("text/") || contentType.contains("xml"))) {
            return "[" + contentType + " body omitted]";
        }
        Charset charset = StringUtils.hasText(encoding) ? Charset.forName(encoding) : StandardCharsets.UTF_8;
        String text = new String(content, charset).replaceAll("[\\r\\n]+", " ");
        return LogMasker.truncate(LogMasker.maskCardNumbers(text), MAX_BODY_CHARS);
    }
}
