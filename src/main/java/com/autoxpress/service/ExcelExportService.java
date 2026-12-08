package com.autoxpress.service;

import com.autoxpress.service.ReportCatalog.Column;
import com.autoxpress.service.ReportCatalog.Def;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CreationHelper;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

@Service
public class ExcelExportService {

    public byte[] build(Def def, List<Map<String, Object>> rows, LocalDate from, LocalDate to) {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CreationHelper helper = wb.getCreationHelper();

            Font titleFont = wb.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 14);
            CellStyle title = wb.createCellStyle();
            title.setFont(titleFont);

            Font boldFont = wb.createFont();
            boldFont.setBold(true);

            Font whiteFont = wb.createFont();
            whiteFont.setBold(true);
            whiteFont.setColor(IndexedColors.WHITE.getIndex());
            CellStyle header = wb.createCellStyle();
            header.setFont(whiteFont);
            header.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
            header.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            header.setAlignment(HorizontalAlignment.CENTER);

            CellStyle number = wb.createCellStyle();
            number.setDataFormat(helper.createDataFormat().getFormat("#,##0"));
            CellStyle percent = wb.createCellStyle();
            percent.setDataFormat(helper.createDataFormat().getFormat("0.0\"%\""));
            CellStyle date = wb.createCellStyle();
            date.setDataFormat(helper.createDataFormat().getFormat("dd mmm yyyy"));
            CellStyle totalNumber = wb.createCellStyle();
            totalNumber.setFont(boldFont);
            totalNumber.setDataFormat(helper.createDataFormat().getFormat("#,##0"));
            totalNumber.setBorderTop(BorderStyle.THIN);
            CellStyle totalLabel = wb.createCellStyle();
            totalLabel.setFont(boldFont);
            totalLabel.setBorderTop(BorderStyle.THIN);

            Sheet sheet = wb.createSheet(def.getTitle().replaceAll("[\\\\/?*\\[\\]:]", " ").trim());

            Row r0 = sheet.createRow(0);
            Cell t = r0.createCell(0);
            t.setCellValue("AutoXpress Uganda Limited: " + def.getTitle());
            t.setCellStyle(title);

            Row r1 = sheet.createRow(1);
            String generated = java.time.ZonedDateTime.now(ZoneId.of("Africa/Kampala"))
                    .format(DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm"));
            r1.createCell(0).setCellValue((def.isDated() ? "Period: " + from + " to " + to + ". " : "")
                    + "Generated " + generated);

            int headerRow = 3;
            Row h = sheet.createRow(headerRow);
            List<Column> cols = def.getColumns();
            for (int i = 0; i < cols.size(); i++) {
                Cell c = h.createCell(i);
                c.setCellValue(cols.get(i).getLabel());
                c.setCellStyle(header);
                sheet.setColumnWidth(i, "t".equals(cols.get(i).getType()) ? 30 * 256 : 20 * 256);
            }

            int rowIndex = headerRow + 1;
            for (Map<String, Object> row : rows) {
                Row r = sheet.createRow(rowIndex++);
                for (int i = 0; i < cols.size(); i++) {
                    Column col = cols.get(i);
                    Object v = row.get(col.getName());
                    if (v == null) {
                        continue;
                    }
                    Cell c = r.createCell(i);
                    switch (col.getType()) {
                        case "d" -> {
                            c.setCellValue((java.util.Date) v);
                            c.setCellStyle(date);
                        }
                        case "p" -> {
                            c.setCellValue(((Number) v).doubleValue());
                            c.setCellStyle(percent);
                        }
                        case "t" -> c.setCellValue(String.valueOf(v).replace('_', ' '));
                        default -> {
                            c.setCellValue(((Number) v).doubleValue());
                            c.setCellStyle(number);
                        }
                    }
                }
            }

            if (rows.isEmpty() == false) {
                Row total = sheet.createRow(rowIndex);
                Cell label = total.createCell(0);
                label.setCellValue("Total");
                label.setCellStyle(totalLabel);
                int first = headerRow + 2;
                int last = rowIndex;
                for (int i = 1; i < cols.size(); i++) {
                    String type = cols.get(i).getType();
                    if ("m".equals(type) || "q".equals(type)) {
                        String letter = CellReference.convertNumToColString(i);
                        Cell c = total.createCell(i);
                        c.setCellFormula("SUM(" + letter + first + ":" + letter + last + ")");
                        c.setCellStyle(totalNumber);
                    }
                }
            }

            sheet.createFreezePane(0, headerRow + 1);
            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("The Excel file could not be created", e);
        }
    }
}
