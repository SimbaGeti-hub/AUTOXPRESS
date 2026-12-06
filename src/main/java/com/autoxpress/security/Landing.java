package com.autoxpress.security;

/** Where each role lands after signing in. */
public final class Landing {

    private Landing() {
    }

    public static String pathFor(String roleName) {
        if ("CASHIER".equals(roleName)) {
            return "/sales";
        }
        if ("MECHANIC".equals(roleName)) {
            return "/clinic";
        }
        return "/dashboard";
    }
}
