package com.autoxpress.controller;

import com.autoxpress.dto.ProductForm;
import com.autoxpress.entity.Product;
import com.autoxpress.exception.BusinessException;
import com.autoxpress.security.AppUserDetails;
import com.autoxpress.service.ProductService;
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
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/products")
public class ProductController {

    private final ProductService products;

    public ProductController(ProductService products) {
        this.products = products;
    }

    @GetMapping
    public String list(@RequestParam(defaultValue = "") String q,
                       @RequestParam(defaultValue = "0") int category,
                       @RequestParam(defaultValue = "all") String status,
                       @RequestParam(defaultValue = "0") int page,
                       Model model) {
        model.addAttribute("page", products.search(q, category, status, page));
        model.addAttribute("categories", products.categories());
        model.addAttribute("q", q);
        model.addAttribute("category", category);
        model.addAttribute("status", status);
        model.addAttribute("baseQuery", QueryString.of("q", q, "category", String.valueOf(category), "status", status));
        return "products/list";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("form", new ProductForm());
        return formView(model, null);
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("form") ProductForm form, BindingResult result,
                         @RequestParam(value = "image", required = false) MultipartFile image,
                         @AuthenticationPrincipal AppUserDetails user, Model model, RedirectAttributes redirect) {
        validate(form, null, result);
        if (result.hasErrors()) {
            return formView(model, null);
        }
        try {
            Product saved = products.create(form, image, user);
            redirect.addFlashAttribute("successMessage", "Product \"" + saved.getName() + "\" was added.");
            return "redirect:/products";
        } catch (BusinessException e) {
            model.addAttribute("errorMessage", e.getMessage());
            return formView(model, null);
        }
    }

    @GetMapping("/{id}/edit")
    public String edit(@PathVariable Long id, Model model) {
        Product p = products.get(id);
        model.addAttribute("form", ProductForm.from(p));
        return formView(model, p);
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") ProductForm form, BindingResult result,
                         @RequestParam(value = "image", required = false) MultipartFile image,
                         @AuthenticationPrincipal AppUserDetails user, Model model, RedirectAttributes redirect) {
        form.setId(id);
        validate(form, id, result);
        if (result.hasErrors()) {
            return formView(model, products.get(id));
        }
        try {
            Product saved = products.update(id, form, image, user);
            redirect.addFlashAttribute("successMessage", "Product \"" + saved.getName() + "\" was updated.");
            return "redirect:/products";
        } catch (BusinessException e) {
            model.addAttribute("errorMessage", e.getMessage());
            return formView(model, products.get(id));
        }
    }

    @PostMapping("/{id}/deactivate")
    public String deactivate(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails user,
                             RedirectAttributes redirect) {
        try {
            Product p = products.setActive(id, false, user);
            redirect.addFlashAttribute("successMessage", "\"" + p.getName() + "\" was deactivated.");
        } catch (BusinessException e) {
            redirect.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/products";
    }

    @PostMapping("/{id}/activate")
    public String activate(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails user,
                           RedirectAttributes redirect) {
        Product p = products.setActive(id, true, user);
        redirect.addFlashAttribute("successMessage", "\"" + p.getName() + "\" is active again.");
        return "redirect:/products";
    }

    private String formView(Model model, Product existing) {
        model.addAttribute("categories", products.categories());
        model.addAttribute("product", existing);
        model.addAttribute("editing", existing != null);
        return "products/form";
    }

    private void validate(ProductForm form, Long id, BindingResult result) {
        if (form.getSku() != null && result.hasFieldErrors("sku") == false && products.skuTaken(form.getSku(), id)) {
            result.rejectValue("sku", "duplicate", "A product with this SKU already exists");
        }
        if (result.hasFieldErrors("categoryId") == false && products.isTireCategory(form.getCategoryId())
                && (form.getTireSize() == null || form.getTireSize().isBlank())) {
            result.rejectValue("tireSize", "required", "Enter the tire size, for example 205/55 R16");
        }
    }
}
