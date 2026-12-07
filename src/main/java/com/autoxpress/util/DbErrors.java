package com.autoxpress.util;

import java.sql.SQLException;

/** Reads the friendly message from the AX001 to AX006 errors raised by the database rules. */
public final class DbErrors {

    private DbErrors() {
    }

    /** Returns the message for one of our business rule errors, or null for any other error. */
    public static String businessMessage(Throwable error) {
        Throwable current = error;
        int depth = 0;
        while (current != null && depth < 10) {
            if (current instanceof SQLException sql && sql.getSQLState() != null && sql.getSQLState().startsWith("AX")) {
                String message = sql.getMessage();
                if (message == null || message.isBlank()) {
                    return "The operation was refused by a business rule.";
                }
                int newLine = message.indexOf('\n');
                if (newLine > 0) {
                    message = message.substring(0, newLine);
                }
                if (message.startsWith("ERROR: ")) {
                    message = message.substring(7);
                }
                return message;
            }
            current = current.getCause();
            depth++;
        }
        return null;
    }
}
