package com.autoxpress.controller;

import com.autoxpress.dto.ChangePasswordForm;
import com.autoxpress.exception.InvalidPasswordException;
import com.autoxpress.security.AppUserDetails;
import com.autoxpress.security.Landing;
import com.autoxpress.service.UserService;
import jakarta.validation.Valid;
import java.util.Objects;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AuthController {

    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/login")
    public String login(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof AppUserDetails user) {
            return "redirect:" + Landing.pathFor(user.getRoleName());
        }
        return "auth/login";
    }

    @GetMapping("/change-password")
    public String changePasswordForm(@AuthenticationPrincipal AppUserDetails user, Model model) {
        model.addAttribute("form", new ChangePasswordForm());
        model.addAttribute("forced", user.isMustChangePassword());
        return "auth/change-password";
    }

    @PostMapping("/change-password")
    public String changePassword(@Valid @ModelAttribute("form") ChangePasswordForm form,
                                 BindingResult result,
                                 @AuthenticationPrincipal AppUserDetails user,
                                 Model model,
                                 RedirectAttributes redirect) {
        model.addAttribute("forced", user.isMustChangePassword());

        if (form.getNewPassword() != null && form.getConfirmPassword() != null
                && Objects.equals(form.getNewPassword(), form.getConfirmPassword()) == false) {
            result.rejectValue("confirmPassword", "mismatch", "The two passwords do not match");
        }
        if (result.hasErrors()) {
            return "auth/change-password";
        }
        try {
            userService.changePassword(user.getId(), form.getCurrentPassword(), form.getNewPassword());
        } catch (InvalidPasswordException e) {
            model.addAttribute("errorMessage", e.getMessage());
            return "auth/change-password";
        }
        user.setMustChangePassword(false);
        redirect.addFlashAttribute("successMessage", "Your password has been updated.");
        return "redirect:" + Landing.pathFor(user.getRoleName());
    }
}
