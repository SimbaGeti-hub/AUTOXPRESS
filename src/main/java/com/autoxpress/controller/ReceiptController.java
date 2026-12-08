package com.autoxpress.controller;

import com.autoxpress.security.AppUserDetails;
import com.autoxpress.service.ClinicService;
import com.autoxpress.service.ReceiptPdfService;
import com.autoxpress.service.SaleService;
import java.util.Map;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@Controller
public class ReceiptController {

    private final SaleService sales;
    private final ClinicService clinic;
    private final ReceiptPdfService pdf;

    public ReceiptController(SaleService sales, ClinicService clinic, ReceiptPdfService pdf) {
        this.sales = sales;
        this.clinic = clinic;
        this.pdf = pdf;
    }

    @GetMapping("/sales/{id}/receipt.pdf")
    public ResponseEntity<byte[]> saleReceipt(@PathVariable Long id) {
        Map<String, Object> sale = sales.header(id);
        byte[] bytes = pdf.sale(sale, sales.items(id), sales.payments(id));
        return response(bytes, "receipt-" + sale.get("receipt_no") + ".pdf");
    }

    @GetMapping("/clinic/{id}/receipt.pdf")
    public ResponseEntity<byte[]> jobCard(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails user) {
        Map<String, Object> job = clinic.header(id, user);
        byte[] bytes = pdf.job(job, clinic.items(id), clinic.payments(id));
        return response(bytes, "job-" + job.get("job_no") + ".pdf");
    }

    private ResponseEntity<byte[]> response(byte[] bytes, String filename) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(filename).build().toString())
                .body(bytes);
    }
}
