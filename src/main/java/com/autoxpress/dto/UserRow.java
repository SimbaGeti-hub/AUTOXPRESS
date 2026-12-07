package com.autoxpress.dto;

import com.autoxpress.entity.User;
import lombok.AllArgsConstructor;
import lombok.Getter;

/** One line of the users table, with values already prepared for display. */
@Getter
@AllArgsConstructor
public class UserRow {

    private final User user;
    private final boolean locked;
    private final String lastLogin;
}
