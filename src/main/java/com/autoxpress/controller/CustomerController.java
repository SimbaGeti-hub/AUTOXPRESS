package com.autoxpress.controller;

import com.autoxpress.dto.CustomerForm;
import com.autoxpress.dto.VehicleForm;
import com.autoxpress.entity.Customer;
import com.autoxpress.exception.BusinessException;
import com.autoxpress.security.AppUserDetails;
import com.autoxpress.service.CustomerService;
import com.autoxpress.util.QueryString;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.util.Map;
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
@RequestMapping("/customers")
public class CustomerController {

    private final CustomerService customers;

    public CustomerController(CustomerService customers) {
        this.customers = customers;
    }

    @GetMapping
    public String list(@RequestParam(defaultValue = "") String q,
                       @RequestParam(defaultValue = "all") String type,
                       @RequestParam(defaultValue = "all") String status,
                       @RequestParam(defaultValue = "0") int page,
                       Model model) {
        model.addAttribute("page", customers.search(q, type, status, page));
        model.addAttribute("q", q);
        model.addAttribute("type", type);
        model.addAttribute("status", status);
        model.addAttribute("baseQuery", QueryString.of("q", q, "type", type, "status", status));
        return "customers/list";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("form", new CustomerForm());
        model.addAttribute("editing", false);
        return "customers/form";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("form") CustomerForm form, BindingResult result,
                         @AuthenticationPrincipal AppUserDetails user, Model model, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            model.addAttribute("editing", false);
            return "customers/form";
        }
        Customer saved = customers.create(form, user);
        redirect.addFlashAttribute("successMessage", "Customer \"" + saved.getName() + "\" was added.");
        return "redirect:/customers/" + saved.getId();
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model) {
        model.addAttribute("vehicleForm", new VehicleForm());
        return detailView(id, model);
    }

    @GetMapping("/{id}/edit")
    public String edit(@PathVariable Long id, Model model) {
        model.addAttribute("form", CustomerForm.from(customers.get(id)));
        model.addAttribute("editing", true);
        return "customers/form";
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") CustomerForm form, BindingResult result,
                         @AuthenticationPrincipal AppUserDetails user, Model model, RedirectAttributes redirect) {
        form.setId(id);
        if (result.hasErrors()) {
            model.addAttribute("editing", true);
            return "customers/form";
        }
        Customer saved = customers.update(id, form, user);
        redirect.addFlashAttribute("successMessage", "Customer \"" + saved.getName() + "\" was updated.");
        return "redirect:/customers/" + id;
    }

    @PostMapping("/{id}/deactivate")
    public String deactivate(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails user,
                             RedirectAttributes redirect) {
        try {
            Customer c = customers.setActive(id, false, user);
            redirect.addFlashAttribute("successMessage", "\"" + c.getName() + "\" was deactivated.");
        } catch (BusinessException e) {
            redirect.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/customers";
    }

    @PostMapping("/{id}/activate")
    public String activate(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails user,
                           RedirectAttributes redirect) {
        Customer c = customers.setActive(id, true, user);
        redirect.addFlashAttribute("successMessage", "\"" + c.getName() + "\" is active again.");
        return "redirect:/customers";
    }

    @PostMapping("/{id}/vehicles")
    public String addVehicle(@PathVariable Long id, @Valid @ModelAttribute("vehicleForm") VehicleForm form,
                             BindingResult result, @AuthenticationPrincipal AppUserDetails user,
                             Model model, RedirectAttributes redirect) {
        if (result.hasFieldErrors("plateNo") == false && customers.plateTaken(form.getPlateNo())) {
            result.rejectValue("plateNo", "duplicate", "A vehicle with this plate already exists");
        }
        if (result.hasErrors()) {
            return detailView(id, model);
        }
        customers.addVehicle(id, form, user);
        redirect.addFlashAttribute("successMessage", "Vehicle added.");
        return "redirect:/customers/" + id;
    }

    @PostMapping("/{id}/vehicles/{vehicleId}/delete")
    public String removeVehicle(@PathVariable Long id, @PathVariable Long vehicleId,
                                @AuthenticationPrincipal AppUserDetails user, RedirectAttributes redirect) {
        try {
            customers.removeVehicle(id, vehicleId, user);
            redirect.addFlashAttribute("successMessage", "Vehicle removed.");
        } catch (BusinessException e) {
            redirect.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/customers/" + id;
    }

    private String detailView(Long id, Model model) {
        Customer c = customers.get(id);
        Map<String, Object> position = customers.position(id);
        BigDecimal owed = (BigDecimal) position.get("owed");
        model.addAttribute("customer", c);
        model.addAttribute("position", position);
        model.addAttribute("available", c.getCreditLimit().subtract(owed).max(BigDecimal.ZERO));
        model.addAttribute("vehicles", customers.vehiclesOf(id));
        model.addAttribute("openSales", customers.openSales(id));
        return "customers/detail";
    }
}
