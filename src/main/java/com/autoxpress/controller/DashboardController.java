package com.autoxpress.controller;

import com.autoxpress.service.DashboardService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class DashboardController {

    private final DashboardService dashboard;

    public DashboardController(DashboardService dashboard) {
        this.dashboard = dashboard;
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        model.addAttribute("kpi", dashboard.kpis());
        model.addAttribute("lowStock", dashboard.lowStock());
        model.addAttribute("debtors", dashboard.topDebtors());
        model.addAttribute("aging", dashboard.agingSummary());
        model.addAttribute("recentSales", dashboard.recentSales());
        return "dashboard/index";
    }
}
