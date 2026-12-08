package com.autoxpress.controller;

import com.autoxpress.dto.PaymentForm;
import com.autoxpress.dto.SaleForm;
import com.autoxpress.exception.BusinessException;
import com.autoxpress.security.AppUserDetails;
import com.autoxpress.service.SaleService;
import com.autoxpress.util.QueryString;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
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
@RequestMapping("/sales")
public class SaleController {

    private final SaleService sales;

    public SaleController(SaleService sales) {
        this.sales = sales;
    }

    @GetMapping
    public String list(@RequestParam(defaultValue = "") String q,
                       @RequestParam(defaultValue = "all") String type,
                       @RequestParam(defaultValue = "all") String status,
                       @RequestParam(defaultValue = "0") int page,
                       Model model) {
        model.addAttribute("page", sales.search(q, type, status, page));
        model.addAttribute("q", q);
        model.addAttribute("type", type);
        model.addAttribute("status", status);
        model.addAttribute("baseQuery", QueryString.of("q", q, "type", type, "status", status));
        return "sales/list";
    }

    @GetMapping("/new")
    public String newSale(@AuthenticationPrincipal AppUserDetails user, Model model) {
        SaleForm form = new SaleForm();
        form.setToken(UUID.randomUUID().toString());
        model.addAttribute("form", form);
        return posView(model, user);
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("form") SaleForm form, BindingResult result,
                         @AuthenticationPrincipal AppUserDetails user, Model model, RedirectAttributes redirect) {
        if (form.getToken() == null || form.getToken().isBlank()) {
            form.setToken(UUID.randomUUID().toString());
        }
        if (result.hasErrors()) {
            return posView(model, user);
        }
        try {
            Long id = sales.create(form, user);
            redirect.addFlashAttribute("successMessage", "Sale completed.");
            return "redirect:/sales/" + id;
        } catch (BusinessException e) {
            model.addAttribute("errorMessage", e.getMessage());
            return posView(model, user);
        }
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model) {
        Map<String, Object> sale = sales.header(id);
        BigDecimal balance = (BigDecimal) sale.get("balance");
        model.addAttribute("sale", sale);
        model.addAttribute("items", sales.items(id));
        model.addAttribute("payments", sales.payments(id));
        model.addAttribute("canPay", "COMPLETED".equals(sale.get("status")) && balance.signum() > 0);
        model.addAttribute("paymentForm", new PaymentForm());
        return "sales/detail";
    }

    @PostMapping("/{id}/payments")
    public String pay(@PathVariable Long id, @Valid @ModelAttribute("paymentForm") PaymentForm form,
                      BindingResult result, @AuthenticationPrincipal AppUserDetails user,
                      RedirectAttributes redirect) {
        if (result.hasErrors()) {
            redirect.addFlashAttribute("errorMessage", result.getFieldErrors().get(0).getDefaultMessage());
            return "redirect:/sales/" + id;
        }
        try {
            sales.recordPayment(id, form, user);
            redirect.addFlashAttribute("successMessage", "Payment recorded.");
        } catch (BusinessException e) {
            redirect.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/sales/" + id;
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public String cancel(@PathVariable Long id, @RequestParam(defaultValue = "") String reason,
                         @AuthenticationPrincipal AppUserDetails user, RedirectAttributes redirect) {
        try {
            sales.cancel(id, reason, user);
            redirect.addFlashAttribute("successMessage", "Sale cancelled and the stock was returned.");
        } catch (BusinessException e) {
            redirect.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/sales/" + id;
    }

    private String posView(Model model, AppUserDetails user) {
        model.addAttribute("products", sales.productsForSale());
        model.addAttribute("customers", sales.customersForSale());
        model.addAttribute("canEditPrice", SaleService.canEditPrice(user));
        return "sales/pos";
    }
}
