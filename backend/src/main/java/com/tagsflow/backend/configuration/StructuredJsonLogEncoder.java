package com.tagsflow.backend.configuration;

import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.IThrowableProxy;
import ch.qos.logback.core.encoder.EncoderBase;
import com.tagsflow.backend.shared.diagnostics.CorrelationContext;
import com.tagsflow.backend.shared.diagnostics.SensitiveDataRedactor;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Logback encoder that writes each log event as a single structured JSON line,
 * adding MDC fields ({@code correlationId}, {@code traceId}, {@code spanId}) and redacting secrets automatically.
 */
public class StructuredJsonLogEncoder extends EncoderBase<ILoggingEvent> {

    private static final byte[] EMPTY_BYTES = new byte[0];
    private static final String FALLBACK_JSON = "{\"level\":\"ERROR\",\"message\":\"[LOG_ENCODING_ERROR]\"}\n";

    private final ObjectMapper objectMapper = JsonMapper.builder().build();

    @Override
    public byte[] headerBytes() {
        return EMPTY_BYTES;
    }

    /**
     * Serializes a Logback event into UTF-8 JSON with message, MDC, and exception text sanitized via {@link SensitiveDataRedactor}.
     */
    @Override
    public byte[] encode(ILoggingEvent event) {
        if (event == null) {
            return EMPTY_BYTES;
        }
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("timestamp", Instant.ofEpochMilli(event.getTimeStamp()).toString());
            payload.put("level", event.getLevel() != null ? event.getLevel().toString() : "INFO");
            payload.put("logger", event.getLoggerName());
            payload.put("thread", event.getThreadName());

            Map<String, String> mdc = event.getMDCPropertyMap();
            if (mdc != null) {
                putRedactedIfPresent(payload, CorrelationContext.CORRELATION_ID_MDC_KEY, mdc);
                putRedactedIfPresent(payload, CorrelationContext.OUTCOME_MDC_KEY, mdc);
                putRedactedIfPresent(payload, CorrelationContext.TRACE_ID_MDC_KEY, mdc);
                putRedactedIfPresent(payload, CorrelationContext.SPAN_ID_MDC_KEY, mdc);
            }

            payload.put("message", SensitiveDataRedactor.redact(event.getFormattedMessage()));

            IThrowableProxy throwable = event.getThrowableProxy();
            if (throwable != null) {
                Map<String, String> exceptionPayload = new LinkedHashMap<>();
                exceptionPayload.put("type", throwable.getClassName());
                exceptionPayload.put("message", SensitiveDataRedactor.redact(throwable.getMessage()));
                payload.put("exception", exceptionPayload);
            }

            String serialized = objectMapper.writeValueAsString(payload) + "\n";
            return serialized.getBytes(StandardCharsets.UTF_8);
        } catch (RuntimeException | StackOverflowError ex) {
            return FALLBACK_JSON.getBytes(StandardCharsets.UTF_8);
        }
    }

    @Override
    public byte[] footerBytes() {
        return EMPTY_BYTES;
    }

    /**
     * Copies an MDC key into the JSON payload only when non-blank and after running the secret redactor.
     */
    private static void putRedactedIfPresent(
        Map<String, Object> payload,
        String key,
        Map<String, String> mdc
    ) {
        String value = mdc.get(key);
        if (value != null && !value.isBlank()) {
            payload.put(key, SensitiveDataRedactor.redact(value));
        }
    }
}
