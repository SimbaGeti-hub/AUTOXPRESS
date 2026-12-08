package com.autoxpress.controller;

import com.autoxpress.dto.ClinicItemForm;
import com.autoxpress.dto.ClinicJobForm;
import com.autoxpress.dto.PaymentForm;
import com.autoxpress.exception.BusinessException;
import com.autoxpress.security.AppUserDetails;
import com.autoxpress.service.ClinicService;
import com.autoxpress.util.QueryString;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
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
@RequestMapping("/clinic")
public class ClinicController {

    private final ClinicService clinic;

    public ClinicController(ClinicService clinic) {
        this.clinic = clinic;
    }

    @GetMapping
    public String list(@RequestParam(defaultValue = "") String q,
                       @RequestParam(defaultValue = "all") String status,
                       @RequestParam(defaultValue = "0") int page,
                       @AuthenticationPrincipal AppUserDetails user, Model model) {
        model.addAttribute("page", clinic.search(q, status, page, user));
        model.addAttribute("q", q);
        model.addAttribute("status", status);
        model.addAttribute("baseQuery", QueryString.of("q", q, "status", status));
        model.addAttribute("isMechanic", ClinicService.isMechanic(user));
        return "clinic/list";
    }

    @GetMapping("/new")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','CASHIER')")
    public String newForm(Model model) {
        model.addAttribute("form", new ClinicJobForm());
        return formView(model);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','CASHIER')")
    public String create(@Valid @ModelAttribute("form") ClinicJobForm form, BindingResult result,
                         @AuthenticationPrincipal AppUserDetails user, Model model, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            return formView(model);
        }
        try {
            Long id = clinic.create(form, user);
            redirect.addFlashAttribute("successMessage", "Job opened. Now add the services and parts.");
            return "redirect:/clinic/" + id;
        } catch (BusinessException e) {
            model.addAttribute("errorMessage", e.getMessage());
            return formView(model);
        }
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails user, Model model) {
        Map<String, Object> job = clinic.header(id, user);
        String status = (String) job.get("status");
        String role = user.getRoleName();
        boolean workable = "OPEN".equals(status) || "IN_PROGRESS".equals(status);
        BigDecimal balance = (BigDecimal) job.get("balance");
        model.addAttribute("job", job);
        model.addAttribute("items", clinic.items(id));
        model.addAttribute("payments", clinic.payments(id));
        model.addAttribute("workable", workable);
        model.addAttribute("canStart", "OPEN".equals(status));
        model.addAttribute("canPay", ClinicService.isMechanic(user) == false
                && "CANCELLED".equals(status) == false && balance.signum() > 0);
        model.addAttribute("canCancel", workable && ("ADMIN".equals(role) || "MANAGER".equals(role)));
        if (workable) {
            model.addAttribute("services", clinic.services());
            model.addAttribute("parts", clinic.parts());
        }
        model.addAttribute("paymentForm", new PaymentForm());
        return "clinic/detail";
    }

    @PostMapping("/{id}/items")
    public String addItem(@PathVariable Long id, @Valid @ModelAttribute("itemForm") ClinicItemForm form,
                          BindingResult result, @AuthenticationPrincipal AppUserDetails user,
                          RedirectAttributes redirect) {
        if (result.hasErrors()) {
            redirect.addFlashAttribute("errorMessage", result.getFieldErrors().get(0).getDefaultMessage());
            return "redirect:/clinic/" + id;
        }
        try {
            clinic.addItem(id, form, user);
            redirect.addFlashAttribute("successMessage", "Item added to the job.");
        } catch (BusinessException e) {
            redirect.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/clinic/" + id;
    }

    @PostMapping("/{id}/items/{itemId}/delete")
    public String removeItem(@PathVariable Long id, @PathVariable Long itemId,
                             @AuthenticationPrincipal AppUserDetails user, RedirectAttributes redirect) {
        try {
            clinic.removeItem(id, itemId, user);
            redirect.addFlashAttribute("successMessage", "Item removed. Any part went back to stock.");
        } catch (BusinessException e) {
            redirect.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/clinic/" + id;
    }

    @PostMapping("/{id}/start")
    public String start(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails user, RedirectAttributes redirect) {
        try {
            clinic.start(id, user);
            redirect.addFlashAttribute("successMessage", "Job started.");
        } catch (BusinessException e) {
            redirect.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/clinic/" + id;
    }

    @PostMapping("/{id}/complete")
    public String complete(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails user, RedirectAttributes redirect) {
        try {
            clinic.complete(id, user);
            redirect.addFlashAttribute("successMessage", "Job completed.");
        } catch (BusinessException e) {
            redirect.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/clinic/" + id;
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public String cancel(@PathVariable Long id, @RequestParam(defaultValue = "") String reason,
                         @AuthenticationPrincipal AppUserDetails user, RedirectAttributes redirect) {
        try {
            clinic.cancel(id, reason, user);
            redirect.addFlashAttribute("successMessage", "Job cancelled and the parts went back to stock.");
        } catch (BusinessException e) {
            redirect.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/clinic/" + id;
    }

    @PostMapping("/{id}/payments")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','CASHIER')")
    public String pay(@PathVariable Long id, @Valid @ModelAttribute("paymentForm") PaymentForm form,
                      BindingResult result, @AuthenticationPrincipal AppUserDetails user, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            redirect.addFlashAttribute("errorMessage", result.getFieldErrors().get(0).getDefaultMessage());
            return "redirect:/clinic/" + id;
        }
        try {
            clinic.recordPayment(id, form, user);
            redirect.addFlashAttribute("successMessage", "Payment recorded.");
        } catch (BusinessException e) {
            redirect.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/clinic/" + id;
    }

    private String formView(Model model) {
        model.addAttribute("customers", clinic.customers());
        model.addAttribute("vehicles", clinic.vehicles());
        model.addAttribute("mechanics", clinic.mechanics());
        return "clinic/form";
    }
}
