package com.autoxpress.controller;

import com.autoxpress.service.AuditViewService;
import com.autoxpress.util.QueryString;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/admin/audit")
public class AdminAuditController {

    private final AuditViewService audit;

    public AdminAuditController(AuditViewService audit) {
        this.audit = audit;
    }

    @GetMapping
    public String index(@RequestParam(defaultValue = "") String q,
                        @RequestParam(defaultValue = "all") String action,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                        @RequestParam(defaultValue = "0") int page,
                        Model model) {
        String fromText = from == null ? "" : from.toString();
        String toText = to == null ? "" : to.toString();
        model.addAttribute("page", audit.search(q, action, from, to, page));
        model.addAttribute("actions", audit.actions());
        model.addAttribute("q", q);
        model.addAttribute("action", action);
        model.addAttribute("from", fromText);
        model.addAttribute("to", toText);
        model.addAttribute("baseQuery", QueryString.of("q", q, "action", action, "from", fromText, "to", toText));
        return "admin/audit";
    }
}
