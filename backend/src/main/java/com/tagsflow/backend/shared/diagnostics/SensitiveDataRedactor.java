package com.tagsflow.backend.shared.diagnostics;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.core.StreamReadConstraints;
import tools.jackson.core.json.JsonFactory;
import tools.jackson.core.json.JsonReadFeature;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Central sanitizer that hides sensitive values (API keys, JWTs, passwords, cookies,
 * authorization headers, and raw AI prompts or responses) before they reach logs or HTTP responses.
 */
public final class SensitiveDataRedactor {

    public static final String REDACTED_PLACEHOLDER = "[REDACTED]";

    private static final String JSON_REDACTED_VALUE = '"' + REDACTED_PLACEHOLDER + '"';
    private static final int MAX_DIAGNOSTIC_JSON_DEPTH = 10_000;
    private static final String STRICT_KEY_BOUNDARY = "(?<![A-Za-z0-9_-])";
    private static final String PREFIXED_KEY_BOUNDARY = "(?<![A-Za-z0-9])";
    private static final String DOUBLE_QUOTED_VALUE = "\"[^\"\\\\]*+(?:\\\\[\\s\\S][^\"\\\\]*+)*+(?:\"|\\\\?$)";
    private static final String SINGLE_QUOTED_VALUE = "'[^'\\\\]*+(?:\\\\[\\s\\S][^'\\\\]*+)*+(?:'|\\\\?$)";
    private static final String UNQUOTED_LINE_VALUE = "[^\\r\\n]++";
    private static final String UNQUOTED_SCALAR_VALUE = "(?:\\[REDACTED\\]|[^\\s,;\"'&}\\]\\[]++|\\[(?!REDACTED\\]))++";

    private static final String SENSITIVE_HEADER_KEYS =
        STRICT_KEY_BOUNDARY + "(?:(?:proxy-)?authorization|(?:set-)?cookie)";

    private static final String UNAMBIGUOUS_AI_PAYLOAD_KEYS =
        "raw_prompt|raw-prompt|rawPrompt|"
            + "raw_response|raw-response|rawResponse|"
            + "system_prompt|system-prompt|systemPrompt|"
            + "user_prompt|user-prompt|userPrompt";

    private static final String CAMEL_CASE_AI_PAYLOAD_SUFFIXES =
        "RawPrompt|RawResponse|SystemPrompt|UserPrompt";

    private static final String AI_PAYLOAD_KEYS =
        "(?:" + PREFIXED_KEY_BOUNDARY + "(?:" + UNAMBIGUOUS_AI_PAYLOAD_KEYS + ")"
            + "|(?-i:(?<=[A-Za-z0-9])(?:" + CAMEL_CASE_AI_PAYLOAD_SUFFIXES + "))"
            + "|" + STRICT_KEY_BOUNDARY + "prompt)";

    private static final String UNAMBIGUOUS_SECRET_KEYS =
        "password|passwd|secret|token|"
            + "api_key|api-key|apiKey|"
            + "master_key|master-key|masterKey|"
            + "private_key|private-key|privateKey|"
            + "client_secret|client-secret|clientSecret|"
            + "session_secret|session-secret|sessionSecret|"
            + "session_id|session-id|sessionId|jsessionid|"
            + "authorization_code|authorization-code|authorizationCode|"
            + "auth_code|auth-code|authCode";

    private static final String CAMEL_CASE_SECRET_SUFFIXES =
        "Password|Passwd|Secret|Token|ApiKey|MasterKey|PrivateKey|"
            + "ClientSecret|SessionSecret|SessionId|AuthCode|AuthorizationCode";

    private static final String AMBIGUOUS_SECRET_KEYS = "code|pwd";

    private static final String SECRET_KEY_MATCHER =
        "(?:" + PREFIXED_KEY_BOUNDARY + "(?:" + UNAMBIGUOUS_SECRET_KEYS + ")"
            + "|(?-i:(?<=[A-Za-z0-9])(?:" + CAMEL_CASE_SECRET_SUFFIXES + "))"
            + "|" + STRICT_KEY_BOUNDARY + "(?:" + AMBIGUOUS_SECRET_KEYS + "))";

    private static final Pattern JSON_ROOT = Pattern.compile("[ \\t\\r\\n]*+(?=[{\\[])");
    private static final Pattern JSON_AI_FIELD = Pattern.compile("(?i)" + AI_PAYLOAD_KEYS + "\\z");
    private static final Pattern TEXT_AI_FIELD = Pattern.compile(
        "(?i)[\"']?" + AI_PAYLOAD_KEYS + "(?<keyQuote>[\"']?)\\s*+(?<separator>[:=])\\s*+"
    );
    private static final JsonFactory DIAGNOSTIC_JSON = JsonFactory.builder()
        // Existing diagnostics may include literal newlines in quoted values.
        .enable(JsonReadFeature.ALLOW_UNESCAPED_CONTROL_CHARS)
        .streamReadConstraints(StreamReadConstraints.builder().maxNestingDepth(MAX_DIAGNOSTIC_JSON_DEPTH).build())
        .build();

    private static final String CONTAINER_SENSITIVE_KEYS =
        "(?:" + SENSITIVE_HEADER_KEYS + "|" + SECRET_KEY_MATCHER + ")";

    private static final Pattern CONTAINER_KEY_PREFIX = Pattern.compile(
        "(?i)[\"']?" + CONTAINER_SENSITIVE_KEYS + "[\"']?\\s*+[:=]\\s*+(?=[\\[{])"
    );

    private static final List<RedactionRule> RULES = buildRules();

    private SensitiveDataRedactor() {
    }

    /**
     * Replaces any detected secret, credential, or raw AI payload in the input text with {@code [REDACTED]}.
     */
    public static String redact(String input) {
        if (input == null || input.isEmpty()) {
            return input;
        }
        String sanitized = redactContainerValues(redactAiPayloads(input));
        for (RedactionRule rule : RULES) {
            sanitized = rule.pattern().matcher(sanitized).replaceAll(rule.replacement());
        }
        return sanitized;
    }

    /**
     * Finds and redacts raw AI prompt or response fields in both JSON and plain text inputs.
     */
    private static String redactAiPayloads(String input) {
        boolean startsWithJson = JSON_ROOT.matcher(input).lookingAt();
        if (startsWithJson) {
            String redactedJson = redactJsonAiPayloads(input);
            if (redactedJson != null) {
                return redactedJson;
            }
        }

        Matcher field = TEXT_AI_FIELD.matcher(input);
        if (!field.find()) {
            return input;
        }
        // A free-text field can contain quotes and brackets without ending the payload.
        boolean incompleteJsonField = startsWithJson && "\"".equals(field.group("keyQuote"))
            && ":".equals(field.group("separator"));
        return input.substring(0, field.end()) + (incompleteJsonField ? JSON_REDACTED_VALUE : REDACTED_PLACEHOLDER);
    }

    /**
     * Walks through a JSON document using a streaming parser to redact AI payload values without breaking the JSON structure.
     */
    private static String redactJsonAiPayloads(String input) {
        int firstSensitiveValue = -1;
        try (JsonParser parser = DIAGNOSTIC_JSON.createParser(input)) {
            parser.nextToken(); // The caller identified the opening object or array.
            StringBuilder output = null;
            int cursor = 0;
            int depth = 1;
            JsonToken token;
            while ((token = parser.nextToken()) != null) {
                if (depth == 0) {
                    break; // A second root value is outside the JSON frame.
                }
                boolean sensitiveProperty = token == JsonToken.PROPERTY_NAME
                    && JSON_AI_FIELD.matcher(parser.currentName()).find();
                if (sensitiveProperty) {
                    token = parser.nextToken();
                }
                if (sensitiveProperty
                    || (token == JsonToken.VALUE_STRING && TEXT_AI_FIELD.matcher(parser.getString()).find())) {
                    int start = (int) parser.currentTokenLocation().getCharOffset();
                    if (firstSensitiveValue < 0) {
                        firstSensitiveValue = start;
                    }
                    if (token.isStructStart()) {
                        parser.skipChildren();
                    } else {
                        parser.finishToken();
                    }
                    if (output == null) {
                        output = new StringBuilder(input.length());
                    }
                    output.append(input, cursor, start).append(JSON_REDACTED_VALUE);
                    cursor = (int) parser.currentLocation().getCharOffset();
                } else if (token.isStructStart()) {
                    depth++;
                } else if (token.isStructEnd()) {
                    depth--;
                }
            }
            if (depth == 0 && token == null) {
                return output == null ? input : output.append(input, cursor, input.length()).toString();
            }
        } catch (JacksonException ignored) {
            // An invalid document cannot establish where the diagnostic payload ends.
        }
        return firstSensitiveValue < 0 ? null : input.substring(0, firstSensitiveValue) + JSON_REDACTED_VALUE;
    }

    /**
     * Redacts entire JSON objects or arrays assigned to sensitive keys (such as nested headers or secrets).
     */
    private static String redactContainerValues(String input) {
        Matcher matcher = CONTAINER_KEY_PREFIX.matcher(input);
        if (!matcher.find()) {
            return input;
        }
        StringBuilder out = new StringBuilder(input.length());
        int cursor = 0;
        int searchFrom = 0;
        while (searchFrom < input.length() && matcher.find(searchFrom)) {
            int valueStart = matcher.end();
            if (input.startsWith(REDACTED_PLACEHOLDER, valueStart)) {
                searchFrom = valueStart + REDACTED_PLACEHOLDER.length();
                continue;
            }
            int valueEnd = findContainerEnd(input, valueStart);
            out.append(input, cursor, valueStart);
            out.append(JSON_REDACTED_VALUE);
            cursor = valueEnd;
            searchFrom = valueEnd;
        }
        if (cursor == 0) {
            return input;
        }
        out.append(input, cursor, input.length());
        return out.toString();
    }

    /**
     * Finds the closing index of a JSON object ({@code {...}}) or array ({@code [...]}) while respecting escaped strings.
     */
    private static int findContainerEnd(String input, int start) {
        int braceDepth = 0;
        int bracketDepth = 0;
        boolean inString = false;
        for (int i = start; i < input.length(); i++) {
            char c = input.charAt(i);
            if (inString) {
                if (c == '\\') {
                    i++;
                } else if (c == '"') {
                    inString = false;
                }
                continue;
            }
            if (c == '"') {
                inString = true;
            } else if (c == '{') {
                braceDepth++;
            } else if (c == '}') {
                if (braceDepth > 0) {
                    braceDepth--;
                }
            } else if (c == '[') {
                bracketDepth++;
            } else if (c == ']') {
                if (bracketDepth > 0) {
                    bracketDepth--;
                }
            }
            if (braceDepth == 0 && bracketDepth == 0) {
                return i + 1;
            }
        }
        return input.length();
    }

    /**
     * Builds the immutable list of regex rules for private keys, Groq/JWT tokens, sensitive headers, and key-value secrets.
     */
    private static List<RedactionRule> buildRules() {
        List<RedactionRule> rules = new ArrayList<>();
        rules.add(new RedactionRule(
            Pattern.compile("-----BEGIN [A-Z ]*PRIVATE KEY-----[\\s\\S]*?(?:-----END [A-Z ]*PRIVATE KEY-----|$)"),
            REDACTED_PLACEHOLDER
        ));
        rules.add(new RedactionRule(
            Pattern.compile("(?<![A-Za-z0-9])gsk_[A-Za-z0-9_-]{4,}"),
            REDACTED_PLACEHOLDER
        ));
        rules.add(new RedactionRule(
            Pattern.compile("\\beyJ[A-Za-z0-9_-]{4,}\\.eyJ[A-Za-z0-9_-]{4,}\\.[A-Za-z0-9_-]{4,}\\b"),
            REDACTED_PLACEHOLDER
        ));
        rules.addAll(keyValueRules(SENSITIVE_HEADER_KEYS, UNQUOTED_LINE_VALUE));
        rules.add(new RedactionRule(
            Pattern.compile("(?i)\\b((?:bearer|basic)\\s+)([A-Za-z0-9._~+/=-]{8,})"),
            "$1" + REDACTED_PLACEHOLDER
        ));
        rules.addAll(keyValueRules(SECRET_KEY_MATCHER, UNQUOTED_SCALAR_VALUE));
        return List.copyOf(rules);
    }

    /**
     * Creates double-quoted, single-quoted, and unquoted redaction rules for a group of sensitive key names.
     */
    private static List<RedactionRule> keyValueRules(String keyMatcher, String unquotedValuePattern) {
        String keyPrefix = "(?i)([\"']?" + keyMatcher + "[\"']?\\s*+[:=]\\s*+)";
        return List.of(
            new RedactionRule(
                Pattern.compile(keyPrefix + DOUBLE_QUOTED_VALUE),
                "$1\"" + REDACTED_PLACEHOLDER + "\""
            ),
            new RedactionRule(
                Pattern.compile(keyPrefix + SINGLE_QUOTED_VALUE),
                "$1'" + REDACTED_PLACEHOLDER + "'"
            ),
            new RedactionRule(
                Pattern.compile(keyPrefix + "(?![\"'])" + unquotedValuePattern),
                "$1" + REDACTED_PLACEHOLDER
            )
        );
    }

    private record RedactionRule(Pattern pattern, String replacement) {
    }
}
