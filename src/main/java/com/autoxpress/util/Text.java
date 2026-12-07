package com.autoxpress.util;

/** Small text helpers shared by the services. */
public final class Text {

    private Text() {
    }

    /** Trims the value and turns an empty result into null, so empty form fields are stored as NULL. */
    public static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
