package com.tagsflow.backend.shared.diagnostics;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SensitiveDataRedactor {

    public static final String REDACTED_PLACEHOLDER = "[REDACTED]";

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

    private static final String ALL_SENSITIVE_KEYS =
        "(?:" + SENSITIVE_HEADER_KEYS + "|" + AI_PAYLOAD_KEYS + "|" + SECRET_KEY_MATCHER + ")";

    private static final Pattern CONTAINER_KEY_PREFIX = Pattern.compile(
        "(?i)[\"']?" + ALL_SENSITIVE_KEYS + "[\"']?\\s*+[:=]\\s*+(?=[\\[{])"
    );

    private static final List<RedactionRule> RULES = buildRules();

    private SensitiveDataRedactor() {
    }

    public static String redact(String input) {
        if (input == null || input.isEmpty()) {
            return input;
        }
        String sanitized = redactContainerValues(input);
        for (RedactionRule rule : RULES) {
            sanitized = rule.pattern().matcher(sanitized).replaceAll(rule.replacement());
        }
        return sanitized;
    }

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
            out.append('"').append(REDACTED_PLACEHOLDER).append('"');
            cursor = valueEnd;
            searchFrom = valueEnd;
        }
        if (cursor == 0) {
            return input;
        }
        out.append(input, cursor, input.length());
        return out.toString();
    }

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
        rules.addAll(keyValueRules(AI_PAYLOAD_KEYS, UNQUOTED_LINE_VALUE));
        rules.addAll(keyValueRules(SECRET_KEY_MATCHER, UNQUOTED_SCALAR_VALUE));
        return List.copyOf(rules);
    }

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
