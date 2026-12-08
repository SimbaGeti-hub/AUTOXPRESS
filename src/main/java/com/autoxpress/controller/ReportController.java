package com.autoxpress.controller;

import com.autoxpress.security.AppUserDetails;
import com.autoxpress.service.AuditService;
import com.autoxpress.service.ExcelExportService;
import com.autoxpress.service.ReportCatalog;
import com.autoxpress.service.ReportCatalog.Def;
import com.autoxpress.service.ReportService;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/reports")
public class ReportController {

    private static final int PREVIEW_ROWS = 300;
    private static final ZoneId KAMPALA = ZoneId.of("Africa/Kampala");

    private final ReportService reports;
    private final ExcelExportService excel;
    private final AuditService audit;

    public ReportController(ReportService reports, ExcelExportService excel, AuditService audit) {
        this.reports = reports;
        this.excel = excel;
        this.audit = audit;
    }

    @GetMapping
    public String index(@RequestParam(defaultValue = "") String r,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                        Model model) {
        Def def = ReportCatalog.get(r);
        LocalDate end = to != null ? to : LocalDate.now(KAMPALA);
        LocalDate start = from != null ? from : end.minusDays(30);
        if (start.isAfter(end)) {
            LocalDate swap = start;
            start = end;
            end = swap;
            model.addAttribute("warningMessage", "The start date was after the end date, so the two were swapped.");
        }
        List<Map<String, Object>> rows = reports.run(def, start, end);
        model.addAttribute("catalog", ReportCatalog.all().values());
        model.addAttribute("def", def);
        model.addAttribute("rows", rows.size() > PREVIEW_ROWS ? rows.subList(0, PREVIEW_ROWS) : rows);
        model.addAttribute("rowCount", rows.size());
        model.addAttribute("previewLimit", PREVIEW_ROWS);
        model.addAttribute("totals", reports.totals(def, rows));
        model.addAttribute("from", start);
        model.addAttribute("to", end);
        return "reports/index";
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@RequestParam String r,
                                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                         @AuthenticationPrincipal AppUserDetails user, HttpServletRequest request) {
        Def def = ReportCatalog.get(r);
        LocalDate end = to != null ? to : LocalDate.now(KAMPALA);
        LocalDate start = from != null ? from : end.minusDays(30);
        if (start.isAfter(end)) {
            LocalDate swap = start;
            start = end;
            end = swap;
        }
        List<Map<String, Object>> rows = reports.run(def, start, end);
        byte[] file = excel.build(def, rows, start, end);
        audit.log(user.getId(), user.getUsername(), "REPORT_EXPORTED", "reports", null,
                Map.of("report", def.getKey(), "rows", rows.size()), request.getRemoteAddr());

        String name = "autoxpress-" + def.getKey() + "-" + LocalDate.now(KAMPALA) + ".xlsx";
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString())
                .body(file);
    }
}
