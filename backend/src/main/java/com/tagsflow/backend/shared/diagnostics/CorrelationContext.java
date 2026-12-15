package com.tagsflow.backend.shared.diagnostics;

import java.util.UUID;
import java.util.regex.Pattern;

public final class CorrelationContext {

    public static final String CORRELATION_ID_HEADER = "X-Correlation-Id";
    public static final String CORRELATION_ID_MDC_KEY = "correlationId";
    public static final String OUTCOME_MDC_KEY = "outcome";
    public static final String TRACE_ID_MDC_KEY = "traceId";
    public static final String SPAN_ID_MDC_KEY = "spanId";

    private static final Pattern SAFE_CORRELATION_ID_PATTERN = Pattern.compile("^[A-Za-z0-9._-]{1,64}$");

    private CorrelationContext() {
    }

    public static boolean isValidCorrelationId(String candidate) {
        return candidate != null && SAFE_CORRELATION_ID_PATTERN.matcher(candidate).matches();
    }

    public static String resolveCorrelationId(String candidate) {
        if (isValidCorrelationId(candidate)) {
            return candidate;
        }
        return UUID.randomUUID().toString();
    }
}
