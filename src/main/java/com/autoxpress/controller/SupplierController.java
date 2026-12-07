package com.autoxpress.controller;

import com.autoxpress.dto.SupplierForm;
import com.autoxpress.entity.Supplier;
import com.autoxpress.security.AppUserDetails;
import com.autoxpress.service.SupplierService;
import com.autoxpress.util.QueryString;
import jakarta.validation.Valid;
import java.util.List;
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
@RequestMapping("/suppliers")
public class SupplierController {

    private static final List<String> COUNTRIES = List.of("China", "Germany", "India", "Italy", "Japan",
            "Kenya", "South Africa", "Thailand", "United Arab Emirates", "United Kingdom", "Other");

    private final SupplierService suppliers;

    public SupplierController(SupplierService suppliers) {
        this.suppliers = suppliers;
    }

    @GetMapping
    public String list(@RequestParam(defaultValue = "") String q,
                       @RequestParam(defaultValue = "all") String status,
                       @RequestParam(defaultValue = "0") int page,
                       Model model) {
        model.addAttribute("page", suppliers.search(q, status, page));
        model.addAttribute("q", q);
        model.addAttribute("status", status);
        model.addAttribute("baseQuery", QueryString.of("q", q, "status", status));
        return "suppliers/list";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("form", new SupplierForm());
        return formView(model, false);
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("form") SupplierForm form, BindingResult result,
                         @AuthenticationPrincipal AppUserDetails user, Model model, RedirectAttributes redirect) {
        checkName(form, null, result);
        if (result.hasErrors()) {
            return formView(model, false);
        }
        Supplier saved = suppliers.create(form, user);
        redirect.addFlashAttribute("successMessage", "Supplier \"" + saved.getName() + "\" was added.");
        return "redirect:/suppliers";
    }

    @GetMapping("/{id}/edit")
    public String edit(@PathVariable Long id, Model model) {
        model.addAttribute("form", SupplierForm.from(suppliers.get(id)));
        return formView(model, true);
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") SupplierForm form, BindingResult result,
                         @AuthenticationPrincipal AppUserDetails user, Model model, RedirectAttributes redirect) {
        form.setId(id);
        checkName(form, id, result);
        if (result.hasErrors()) {
            return formView(model, true);
        }
        Supplier saved = suppliers.update(id, form, user);
        redirect.addFlashAttribute("successMessage", "Supplier \"" + saved.getName() + "\" was updated.");
        return "redirect:/suppliers";
    }

    @PostMapping("/{id}/deactivate")
    public String deactivate(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails user,
                             RedirectAttributes redirect) {
        Supplier s = suppliers.setActive(id, false, user);
        redirect.addFlashAttribute("successMessage",
                "\"" + s.getName() + "\" was deactivated. Its history is kept and you can activate it again.");
        return "redirect:/suppliers";
    }

    @PostMapping("/{id}/activate")
    public String activate(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails user,
                           RedirectAttributes redirect) {
        Supplier s = suppliers.setActive(id, true, user);
        redirect.addFlashAttribute("successMessage", "\"" + s.getName() + "\" is active again.");
        return "redirect:/suppliers";
    }

    private String formView(Model model, boolean editing) {
        model.addAttribute("countries", COUNTRIES);
        model.addAttribute("editing", editing);
        return "suppliers/form";
    }

    private void checkName(SupplierForm form, Long id, BindingResult result) {
        if (form.getName() != null && result.hasFieldErrors("name") == false
                && suppliers.nameTaken(form.getName(), id)) {
            result.rejectValue("name", "duplicate", "A supplier with this name already exists");
        }
    }
}
