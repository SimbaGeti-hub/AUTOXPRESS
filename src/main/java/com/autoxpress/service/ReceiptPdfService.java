package com.autoxpress.service;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;
import org.springframework.stereotype.Service;

@Service
public class ReceiptPdfService {

    private static final Color NAVY = new Color(0x0F, 0x17, 0x2A);
    private static final Color ORANGE = new Color(0xEA, 0x58, 0x0C);
    private static final Color GREY = new Color(0x64, 0x74, 0x8B);
    private static final Color LINE = new Color(0xE2, 0xE8, 0xF0);
    private static final Color RED = new Color(0xDC, 0x26, 0x26);

    private static final Font BRAND = new Font(Font.HELVETICA, 15, Font.BOLD, NAVY);
    private static final Font SMALL = new Font(Font.HELVETICA, 8, Font.NORMAL, GREY);
    private static final Font TITLE = new Font(Font.HELVETICA, 14, Font.BOLD, ORANGE);
    private static final Font LABEL = new Font(Font.HELVETICA, 8, Font.NORMAL, GREY);
    private static final Font VALUE = new Font(Font.HELVETICA, 9, Font.BOLD, NAVY);
    private static final Font BODY = new Font(Font.HELVETICA, 9, Font.NORMAL, NAVY);
    private static final Font HEAD = new Font(Font.HELVETICA, 8, Font.BOLD, Color.WHITE);
    private static final Font SECTION = new Font(Font.HELVETICA, 10, Font.BOLD, NAVY);

    public byte[] sale(Map<String, Object> sale, List<Map<String, Object>> items, List<Map<String, Object>> payments) {
        boolean cancelled = "CANCELLED".equals(sale.get("status"));
        List<String[]> info = new ArrayList<>();
        info.add(new String[]{"Receipt number", text(sale.get("receipt_no"))});
        info.add(new String[]{"Date", date(sale.get("sale_date"), "dd MMM yyyy HH:mm")});
        info.add(new String[]{"Customer", text(sale.get("customer_name"))});
        info.add(new String[]{"Served by", text(sale.get("cashier"))});
        info.add(new String[]{"Payment type", "CASH".equals(sale.get("payment_type")) ? "Cash" : "Deferred (credit)"});
        if (sale.get("due_date") != null) {
            info.add(new String[]{"Due date", date(sale.get("due_date"), "dd MMM yyyy")});
        }

        List<String[]> lines = new ArrayList<>();
        for (Map<String, Object> i : items) {
            lines.add(new String[]{text(i.get("name")), text(i.get("quantity")), money(i.get("unit_price")), money(i.get("line_total"))});
        }

        List<String[]> totals = new ArrayList<>();
        totals.add(new String[]{"Subtotal", money(sale.get("subtotal"))});
        totals.add(new String[]{"Discount", money(sale.get("discount"))});
        totals.add(new String[]{"TOTAL (UGX)", money(sale.get("total"))});
        totals.add(new String[]{"Paid", money(sale.get("amount_paid"))});
        totals.add(new String[]{"Balance", cancelled ? "0" : money(sale.get("balance"))});

        return render("RECEIPT", cancelled, info, new String[]{"Item", "Qty", "Price", "Total"}, lines, totals,
                payments, "Thank you for shopping with AutoXpress.");
    }

    public byte[] job(Map<String, Object> job, List<Map<String, Object>> items, List<Map<String, Object>> payments) {
        boolean cancelled = "CANCELLED".equals(job.get("status"));
        List<String[]> info = new ArrayList<>();
        info.add(new String[]{"Job number", text(job.get("job_no"))});
        info.add(new String[]{"Opened", date(job.get("opened_at"), "dd MMM yyyy HH:mm")});
        info.add(new String[]{"Customer", text(job.get("customer_name"))});
        if (job.get("plate_no") != null) {
            info.add(new String[]{"Vehicle", (text(job.get("plate_no")) + " " + text(job.get("make")) + " " + text(job.get("model"))).trim()});
        }
        info.add(new String[]{"Mechanic", text(job.get("mechanic"))});
        info.add(new String[]{"Status", text(job.get("status")).replace('_', ' ')});

        List<String[]> lines = new ArrayList<>();
        for (Map<String, Object> i : items) {
            String type = "SERVICE".equals(i.get("item_type")) ? "" : " (part)";
            lines.add(new String[]{text(i.get("description")) + type, text(i.get("quantity")), money(i.get("unit_price")), money(i.get("line_total"))});
        }

        List<String[]> totals = new ArrayList<>();
        totals.add(new String[]{"TOTAL (UGX)", money(job.get("total"))});
        totals.add(new String[]{"Paid", money(job.get("amount_paid"))});
        totals.add(new String[]{"Balance", cancelled ? "0" : money(job.get("balance"))});

        return render("JOB CARD", cancelled, info, new String[]{"Service or part", "Qty", "Price", "Total"}, lines, totals,
                payments, "Thank you for choosing the AutoXpress tire clinic.");
    }

    private byte[] render(String title, boolean cancelled, List<String[]> info, String[] itemHeaders,
                          List<String[]> lines, List<String[]> totals, List<Map<String, Object>> payments, String thanks) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A5, 28, 28, 28, 28);
        try {
            PdfWriter.getInstance(doc, out);
            doc.open();

            PdfPTable head = new PdfPTable(new float[]{3f, 2f});
            head.setWidthPercentage(100);
            PdfPCell left = new PdfPCell();
            left.setBorder(Rectangle.NO_BORDER);
            left.addElement(new Paragraph("AutoXpress Uganda Limited", BRAND));
            left.addElement(new Paragraph("Tires, spare parts and tire clinic", SMALL));
            left.addElement(new Paragraph("Kisenyi, Kampala, Uganda", SMALL));
            head.addCell(left);
            PdfPCell right = new PdfPCell(new Phrase(title, TITLE));
            right.setBorder(Rectangle.NO_BORDER);
            right.setHorizontalAlignment(Element.ALIGN_RIGHT);
            right.setVerticalAlignment(Element.ALIGN_MIDDLE);
            head.addCell(right);
            doc.add(head);
            doc.add(space(6));

            if (cancelled) {
                Paragraph c = new Paragraph("CANCELLED", new Font(Font.HELVETICA, 12, Font.BOLD, RED));
                c.setAlignment(Element.ALIGN_CENTER);
                doc.add(c);
                doc.add(space(4));
            }

            PdfPTable infoTable = new PdfPTable(new float[]{1.2f, 3f});
            infoTable.setWidthPercentage(100);
            for (String[] row : info) {
                infoTable.addCell(cell(row[0], LABEL, Element.ALIGN_LEFT, null, true));
                infoTable.addCell(cell(row[1], VALUE, Element.ALIGN_LEFT, null, true));
            }
            doc.add(infoTable);
            doc.add(space(8));

            PdfPTable items = new PdfPTable(new float[]{3.2f, 0.8f, 1.4f, 1.5f});
            items.setWidthPercentage(100);
            for (int i = 0; i < itemHeaders.length; i++) {
                items.addCell(cell(itemHeaders[i], HEAD, i == 0 ? Element.ALIGN_LEFT : Element.ALIGN_RIGHT, NAVY, false));
            }
            for (String[] line : lines) {
                for (int i = 0; i < line.length; i++) {
                    items.addCell(cell(line[i], BODY, i == 0 ? Element.ALIGN_LEFT : Element.ALIGN_RIGHT, null, true));
                }
            }
            doc.add(items);
            doc.add(space(6));

            PdfPTable sums = new PdfPTable(new float[]{1.6f, 1.4f});
            sums.setWidthPercentage(55);
            sums.setHorizontalAlignment(Element.ALIGN_RIGHT);
            for (String[] row : totals) {
                boolean strong = row[0].startsWith("TOTAL");
                sums.addCell(cell(row[0], strong ? VALUE : LABEL, Element.ALIGN_LEFT, null, true));
                sums.addCell(cell(row[1], strong ? VALUE : BODY, Element.ALIGN_RIGHT, null, true));
            }
            doc.add(sums);

            if (payments.isEmpty() == false) {
                doc.add(space(10));
                doc.add(new Paragraph("Payments", SECTION));
                doc.add(space(3));
                PdfPTable pay = new PdfPTable(new float[]{2f, 1.5f, 1.5f});
                pay.setWidthPercentage(100);
                pay.addCell(cell("Date", HEAD, Element.ALIGN_LEFT, NAVY, false));
                pay.addCell(cell("Method", HEAD, Element.ALIGN_LEFT, NAVY, false));
                pay.addCell(cell("Amount", HEAD, Element.ALIGN_RIGHT, NAVY, false));
                for (Map<String, Object> p : payments) {
                    pay.addCell(cell(date(p.get("paid_at"), "dd MMM yyyy HH:mm"), BODY, Element.ALIGN_LEFT, null, true));
                    pay.addCell(cell(text(p.get("method")).replace('_', ' '), BODY, Element.ALIGN_LEFT, null, true));
                    pay.addCell(cell(money(p.get("amount")), BODY, Element.ALIGN_RIGHT, null, true));
                }
                doc.add(pay);
            }

            doc.add(space(16));
            Paragraph thank = new Paragraph(thanks, SMALL);
            thank.setAlignment(Element.ALIGN_CENTER);
            doc.add(thank);
            doc.close();
        } catch (DocumentException e) {
            throw new IllegalStateException("The PDF could not be created", e);
        }
        return out.toByteArray();
    }

    private PdfPCell cell(String value, Font font, int align, Color background, boolean underline) {
        PdfPCell c = new PdfPCell(new Phrase(value, font));
        c.setHorizontalAlignment(align);
        c.setPadding(4);
        if (background != null) {
            c.setBackgroundColor(background);
            c.setBorder(Rectangle.NO_BORDER);
        } else if (underline) {
            c.setBorder(Rectangle.BOTTOM);
            c.setBorderColor(LINE);
        } else {
            c.setBorder(Rectangle.NO_BORDER);
        }
        return c;
    }

    private Paragraph space(float height) {
        Paragraph p = new Paragraph(" ");
        p.setLeading(height);
        return p;
    }

    private String text(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private String money(Object value) {
        return value instanceof Number ? new DecimalFormat("#,##0").format(value) : "";
    }

    private String date(Object value, String pattern) {
        if (value instanceof java.util.Date d) {
            SimpleDateFormat f = new SimpleDateFormat(pattern);
            f.setTimeZone(TimeZone.getTimeZone("Africa/Kampala"));
            return f.format(d);
        }
        return "";
    }
}
