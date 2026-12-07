package com.autoxpress.controller;

import com.autoxpress.dto.BatchForm;
import com.autoxpress.dto.BatchItemForm;
import com.autoxpress.exception.BusinessException;
import com.autoxpress.security.AppUserDetails;
import com.autoxpress.service.BatchService;
import com.autoxpress.util.QueryString;
import jakarta.validation.Valid;
import java.time.LocalDate;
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
@RequestMapping("/batches")
public class BatchController {

    private final BatchService batches;

    public BatchController(BatchService batches) {
        this.batches = batches;
    }

    @GetMapping
    public String list(@RequestParam(defaultValue = "") String q,
                       @RequestParam(defaultValue = "all") String status,
                       @RequestParam(defaultValue = "0") int page,
                       Model model) {
        model.addAttribute("page", batches.search(q, status, page));
        model.addAttribute("q", q);
        model.addAttribute("status", status);
        model.addAttribute("baseQuery", QueryString.of("q", q, "status", status));
        return "batches/list";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("form", new BatchForm());
        return formView(model, false);
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("form") BatchForm form, BindingResult result,
                         @AuthenticationPrincipal AppUserDetails user, Model model, RedirectAttributes redirect) {
        checkDate(form, result);
        if (result.hasErrors()) {
            return formView(model, false);
        }
        try {
            Long id = batches.create(form, user);
            redirect.addFlashAttribute("successMessage", "Batch created. Now add the items you imported.");
            return "redirect:/batches/" + id;
        } catch (BusinessException e) {
            model.addAttribute("errorMessage", e.getMessage());
            return formView(model, false);
        }
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model) {
        model.addAttribute("itemForm", new BatchItemForm());
        return detailView(id, model);
    }

    @GetMapping("/{id}/edit")
    public String edit(@PathVariable Long id, Model model, RedirectAttributes redirect) {
        try {
            model.addAttribute("form", batches.editableForm(id));
            return formView(model, true);
        } catch (BusinessException e) {
            redirect.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/batches/" + id;
        }
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") BatchForm form, BindingResult result,
                         @AuthenticationPrincipal AppUserDetails user, Model model, RedirectAttributes redirect) {
        form.setId(id);
        checkDate(form, result);
        if (result.hasErrors()) {
            return formView(model, true);
        }
        try {
            batches.update(id, form, user);
            redirect.addFlashAttribute("successMessage", "Batch updated and landed costs recalculated.");
            return "redirect:/batches/" + id;
        } catch (BusinessException e) {
            model.addAttribute("errorMessage", e.getMessage());
            return formView(model, true);
        }
    }

    @PostMapping("/{id}/items")
    public String addItem(@PathVariable Long id, @Valid @ModelAttribute("itemForm") BatchItemForm form,
                          BindingResult result, @AuthenticationPrincipal AppUserDetails user,
                          Model model, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            return detailView(id, model);
        }
        try {
            batches.addItem(id, form, user);
            redirect.addFlashAttribute("successMessage", "Item added. Landed costs were recalculated.");
        } catch (BusinessException e) {
            redirect.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/batches/" + id;
    }

    @PostMapping("/{id}/items/{itemId}/delete")
    public String removeItem(@PathVariable Long id, @PathVariable Long itemId,
                             @AuthenticationPrincipal AppUserDetails user, RedirectAttributes redirect) {
        try {
            batches.removeItem(id, itemId, user);
            redirect.addFlashAttribute("successMessage", "Item removed. Landed costs were recalculated.");
        } catch (BusinessException e) {
            redirect.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/batches/" + id;
    }

    @PostMapping("/{id}/receive")
    public String receive(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails user,
                          RedirectAttributes redirect) {
        try {
            batches.receive(id, user);
            redirect.addFlashAttribute("successMessage", "Batch received. Stock and average costs are updated.");
        } catch (BusinessException e) {
            redirect.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/batches/" + id;
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails user,
                         RedirectAttributes redirect) {
        try {
            batches.deleteDraft(id, user);
            redirect.addFlashAttribute("successMessage", "Draft batch deleted.");
            return "redirect:/batches";
        } catch (BusinessException e) {
            redirect.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/batches/" + id;
        }
    }

    private String formView(Model model, boolean editing) {
        model.addAttribute("suppliers", batches.suppliers());
        model.addAttribute("editing", editing);
        return "batches/form";
    }

    private String detailView(Long id, Model model) {
        Map<String, Object> header = batches.header(id);
        model.addAttribute("batch", header);
        model.addAttribute("draft", "DRAFT".equals(header.get("status")));
        model.addAttribute("items", batches.items(id));
        model.addAttribute("products", batches.products());
        return "batches/detail";
    }

    private void checkDate(BatchForm form, BindingResult result) {
        if (form.getImportDate() != null && form.getImportDate().isAfter(LocalDate.now())) {
            result.rejectValue("importDate", "future", "The import date cannot be in the future");
        }
    }
}
