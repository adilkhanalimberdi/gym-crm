package com.epam.gymcrm.web.logging;

import java.util.regex.Pattern;

/** Hides passwords and JWT tokens in JSON bodies and query strings before they are written to the log. */
final class SensitiveDataMasker {

    private static final String MASK = "***";
    private static final Pattern JSON_SENSITIVE =
            Pattern.compile("(\"\\w*(?:[Pp]assword|[Tt]oken)\"\\s*:\\s*)\"(?:\\\\.|[^\"\\\\])*\"");
    private static final Pattern QUERY_SENSITIVE =
            Pattern.compile("((?:^|[?&])\\w*(?:[Pp]assword|[Tt]oken)=)[^&]*");

    private SensitiveDataMasker() {
    }

    static String maskJson(String json) {
        return JSON_SENSITIVE.matcher(json).replaceAll("$1\"" + MASK + "\"");
    }

    static String maskQuery(String query) {
        return QUERY_SENSITIVE.matcher(query).replaceAll("$1" + MASK);
    }
}
