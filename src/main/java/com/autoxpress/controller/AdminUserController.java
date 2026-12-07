package com.autoxpress.controller;

import com.autoxpress.dto.UserForm;
import com.autoxpress.entity.User;
import com.autoxpress.exception.BusinessException;
import com.autoxpress.security.AppUserDetails;
import com.autoxpress.service.AdminUserService;
import com.autoxpress.util.QueryString;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/users")
public class AdminUserController {

    private final AdminUserService users;

    public AdminUserController(AdminUserService users) {
        this.users = users;
    }

    @GetMapping
    public String list(@RequestParam(defaultValue = "") String q,
                       @RequestParam(defaultValue = "all") String role,
                       @RequestParam(defaultValue = "0") int page,
                       @AuthenticationPrincipal AppUserDetails me, Model model) {
        model.addAttribute("page", users.search(q, role, page));
        model.addAttribute("q", q);
        model.addAttribute("role", role);
        model.addAttribute("meId", me.getId());
        model.addAttribute("baseQuery", QueryString.of("q", q, "role", role));
        return "admin/users/list";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("form", new UserForm());
        return formView(model, false, false);
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("form") UserForm form, BindingResult result,
                         @AuthenticationPrincipal AppUserDetails me, Model model, RedirectAttributes redirect) {
        if (result.hasFieldErrors("username") == false && users.usernameTaken(form.getUsername())) {
            result.rejectValue("username", "duplicate", "This username is already taken");
        }
        if (result.hasFieldErrors("email") == false && users.emailTaken(form.getEmail(), null)) {
            result.rejectValue("email", "duplicate", "This email is already used by another user");
        }
        if (result.hasErrors()) {
            return formView(model, false, false);
        }
        String temp = users.create(form, me);
        redirect.addFlashAttribute("successMessage", "User \"" + form.getUsername().trim() + "\" was created.");
        redirect.addFlashAttribute("tempFor", form.getUsername().trim());
        redirect.addFlashAttribute("tempPassword", temp);
        return "redirect:/admin/users";
    }

    @GetMapping("/{id}/edit")
    public String edit(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails me, Model model) {
        User u = users.get(id);
        model.addAttribute("form", UserForm.from(u));
        return formView(model, true, u.getId().equals(me.getId()));
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") UserForm form, BindingResult result,
                         @AuthenticationPrincipal AppUserDetails me, Model model, RedirectAttributes redirect) {
        form.setId(id);
        User existing = users.get(id);
        form.setUsername(existing.getUsername());
        if (result.hasFieldErrors("email") == false && users.emailTaken(form.getEmail(), id)) {
            result.rejectValue("email", "duplicate", "This email is already used by another user");
        }
        if (result.hasErrors()) {
            return formView(model, true, id.equals(me.getId()));
        }
        try {
            users.update(id, form, me);
            redirect.addFlashAttribute("successMessage", "User \"" + existing.getUsername() + "\" was updated. A new role applies at their next sign in.");
            return "redirect:/admin/users";
        } catch (BusinessException e) {
            model.addAttribute("errorMessage", e.getMessage());
            return formView(model, true, id.equals(me.getId()));
        }
    }

    @PostMapping("/{id}/deactivate")
    public String deactivate(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails me, RedirectAttributes redirect) {
        try {
            User u = users.setActive(id, false, me);
            redirect.addFlashAttribute("successMessage", "\"" + u.getUsername() + "\" was deactivated and can no longer sign in.");
        } catch (BusinessException e) {
            redirect.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/users";
    }

    @PostMapping("/{id}/activate")
    public String activate(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails me, RedirectAttributes redirect) {
        User u = users.setActive(id, true, me);
        redirect.addFlashAttribute("successMessage", "\"" + u.getUsername() + "\" is active again.");
        return "redirect:/admin/users";
    }

    @PostMapping("/{id}/reset-password")
    public String resetPassword(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails me, RedirectAttributes redirect) {
        String temp = users.resetPassword(id, me);
        User u = users.get(id);
        redirect.addFlashAttribute("successMessage", "Password reset for \"" + u.getUsername() + "\".");
        redirect.addFlashAttribute("tempFor", u.getUsername());
        redirect.addFlashAttribute("tempPassword", temp);
        return "redirect:/admin/users";
    }

    @PostMapping("/{id}/unlock")
    public String unlock(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails me, RedirectAttributes redirect) {
        User u = users.unlock(id, me);
        redirect.addFlashAttribute("successMessage", "\"" + u.getUsername() + "\" is unlocked.");
        return "redirect:/admin/users";
    }

    private String formView(Model model, boolean editing, boolean self) {
        model.addAttribute("roles", users.roles());
        model.addAttribute("editing", editing);
        model.addAttribute("self", self);
        return "admin/users/form";
    }
}
