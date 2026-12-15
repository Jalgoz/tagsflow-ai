package com.tagsflow.backend.configuration;

import com.tagsflow.backend.shared.diagnostics.CorrelationContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * HTTP filter that creates or propagates {@code X-Correlation-Id} on every request,
 * stores it in the logging MDC for traceability, and clears the context when the request finishes.
 */
public class CorrelationIdFilter extends OncePerRequestFilter {

    /**
     * Resolves the {@code correlationId} from the request header, sets it on MDC and the HTTP response,
     * and cleans up MDC entries in a {@code finally} block.
     */
    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain filterChain
    ) throws ServletException, IOException {
        String incomingHeader = request.getHeader(CorrelationContext.CORRELATION_ID_HEADER);
        String correlationId = CorrelationContext.resolveCorrelationId(incomingHeader);

        MDC.put(CorrelationContext.CORRELATION_ID_MDC_KEY, correlationId);
        response.setHeader(CorrelationContext.CORRELATION_ID_HEADER, correlationId);
        try {
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove(CorrelationContext.CORRELATION_ID_MDC_KEY);
            MDC.remove(CorrelationContext.OUTCOME_MDC_KEY);
        }
    }
}
