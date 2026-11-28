package com.maybank.cards.config;

import java.util.Set;
import java.util.regex.Pattern;

final class LogMasker {

    private static final Pattern CARD_NUMBER = Pattern.compile("\\b(\\d{9,15})(\\d{4})\\b");
    private static final Set<String> SENSITIVE_HEADERS = Set.of("authorization", "cookie", "set-cookie", "x-api-key");

    private LogMasker() {
    }

    static String maskCardNumbers(String text) {
        return CARD_NUMBER.matcher(text).replaceAll(match -> "*".repeat(match.group(1).length()) + match.group(2));
    }

    static String headerValue(String name, String value) {
        return SENSITIVE_HEADERS.contains(name.toLowerCase()) ? "[REDACTED]" : value;
    }

    static String truncate(String text, int maxLength) {
        return text.length() <= maxLength ? text : text.substring(0, maxLength) + "...[truncated " + (text.length() - maxLength) + " chars]";
    }
}
