package com.autoxpress.controller;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class ModuleController {

    private static final Map<String, String> TITLES = Map.ofEntries(
            Map.entry("/batches", "Import batches"),
            Map.entry("/sales", "Sales"),
            Map.entry("/debtors", "Debtors"),
            Map.entry("/clinic", "Tire clinic"),
            Map.entry("/reports", "Reports"),
            Map.entry("/admin/audit", "Audit log"));

    @GetMapping({"/batches", "/sales", "/debtors",
            "/clinic", "/reports", "/admin/audit"})
    public String placeholder(HttpServletRequest request, Model model) {
        model.addAttribute("moduleTitle", TITLES.getOrDefault(request.getRequestURI(), "This module"));
        return "placeholder";
    }
}
