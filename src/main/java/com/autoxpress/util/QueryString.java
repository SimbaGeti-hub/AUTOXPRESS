package com.autoxpress.util;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** Builds "key=value&" pairs so pagination links keep the current search and filters. */
public final class QueryString {

    private QueryString() {
    }

    public static String of(String... keyValues) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            String value = keyValues[i + 1] == null ? "" : keyValues[i + 1];
            sb.append(URLEncoder.encode(keyValues[i], StandardCharsets.UTF_8))
              .append('=')
              .append(URLEncoder.encode(value, StandardCharsets.UTF_8))
              .append('&');
        }
        return sb.toString();
    }
}
