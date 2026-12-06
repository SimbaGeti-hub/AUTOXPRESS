package com.autoxpress.controller;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Temporary pages for modules that are built in later phases.
 * Each real module controller replaces its line here.
 */
@Controller
public class ModuleController {

    private static final Map<String, String> TITLES = Map.ofEntries(
            Map.entry("/products", "Products"),
            Map.entry("/suppliers", "Suppliers"),
            Map.entry("/batches", "Import batches"),
            Map.entry("/sales", "Sales"),
            Map.entry("/customers", "Customers"),
            Map.entry("/debtors", "Debtors"),
            Map.entry("/clinic", "Tire clinic"),
            Map.entry("/reports", "Reports"),
            Map.entry("/admin/users", "User management"),
            Map.entry("/admin/audit", "Audit log"));

    @GetMapping({"/products", "/suppliers", "/batches", "/sales", "/customers", "/debtors",
            "/clinic", "/reports", "/admin/users", "/admin/audit"})
    public String placeholder(HttpServletRequest request, Model model) {
        model.addAttribute("moduleTitle", TITLES.getOrDefault(request.getRequestURI(), "This module"));
        return "placeholder";
    }
}
