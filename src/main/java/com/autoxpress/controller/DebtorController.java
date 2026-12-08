package com.autoxpress.controller;

import com.autoxpress.service.DebtorService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/debtors")
public class DebtorController {

    private final DebtorService debtors;

    public DebtorController(DebtorService debtors) {
        this.debtors = debtors;
    }

    @GetMapping
    public String index(@RequestParam(defaultValue = "all") String bucket, Model model) {
        model.addAttribute("totals", debtors.totals());
        model.addAttribute("aging", debtors.aging());
        model.addAttribute("debtors", debtors.debtors());
        model.addAttribute("invoices", debtors.invoices(bucket));
        model.addAttribute("bucket", bucket);
        return "debtors/index";
    }
}
