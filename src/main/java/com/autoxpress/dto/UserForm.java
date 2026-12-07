package com.autoxpress.dto;

import com.autoxpress.entity.User;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UserForm {

    private Long id;

    @NotBlank(message = "Enter the full name")
    @Size(max = 120, message = "Use at most 120 characters")
    private String fullName;

    @NotBlank(message = "Enter a username")
    @Size(min = 3, max = 50, message = "Use between 3 and 50 characters")
    @Pattern(regexp = "^[A-Za-z0-9._\\-]*$", message = "Use letters, digits, dot, dash and underscore only")
    private String username;

    @Email(message = "Enter a valid email address")
    @Size(max = 120, message = "Use at most 120 characters")
    private String email;

    @Pattern(regexp = "ADMIN|MANAGER|CASHIER|MECHANIC", message = "Choose a role")
    private String roleName;

    public static UserForm from(User u) {
        UserForm f = new UserForm();
        f.setId(u.getId());
        f.setFullName(u.getFullName());
        f.setUsername(u.getUsername());
        f.setEmail(u.getEmail());
        f.setRoleName(u.getRole().getName());
        return f;
    }
}
