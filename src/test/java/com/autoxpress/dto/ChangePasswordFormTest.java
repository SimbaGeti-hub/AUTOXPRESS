package com.autoxpress.dto;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

class ChangePasswordFormTest {

    private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

    private int violationsFor(String newPassword) {
        ChangePasswordForm form = new ChangePasswordForm();
        form.setCurrentPassword("current");
        form.setNewPassword(newPassword);
        form.setConfirmPassword(newPassword);
        return VALIDATOR.validate(form).size();
    }

    @Test
    void acceptsAStrongPassword() {
        assertThat(violationsFor("Strong123")).isZero();
    }

    @Test
    void rejectsAPasswordThatIsTooShort() {
        assertThat(violationsFor("Ab1")).isPositive();
    }

    @Test
    void rejectsAPasswordWithoutACapitalLetter() {
        assertThat(violationsFor("alllowercase1")).isPositive();
    }

    @Test
    void rejectsAPasswordWithoutANumber() {
        assertThat(violationsFor("NoDigitsHere")).isPositive();
    }
}
