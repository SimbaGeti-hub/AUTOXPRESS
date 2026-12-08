package com.autoxpress.service;

import com.autoxpress.service.ReportCatalog.Column;
import com.autoxpress.service.ReportCatalog.Def;
import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class ReportService {

    public static final int MAX_ROWS = 5000;

    private final JdbcTemplate jdbc;

    public ReportService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Map<String, Object>> run(Def def, LocalDate from, LocalDate to) {
        String sql = def.getSql() + " LIMIT " + MAX_ROWS;
        if (def.isDated()) {
            return jdbc.queryForList(sql, Date.valueOf(from), Date.valueOf(to));
        }
        return jdbc.queryForList(sql);
    }

    /** Sums the money and quantity columns. Returns null when there is nothing to total. */
    public Map<String, BigDecimal> totals(Def def, List<Map<String, Object>> rows) {
        if (rows.isEmpty()) {
            return null;
        }
        Map<String, BigDecimal> totals = new LinkedHashMap<>();
        for (Column col : def.getColumns()) {
            if ("m".equals(col.getType()) || "q".equals(col.getType())) {
                BigDecimal sum = BigDecimal.ZERO;
                for (Map<String, Object> row : rows) {
                    Object v = row.get(col.getName());
                    if (v instanceof Number n) {
                        sum = sum.add(new BigDecimal(n.toString()));
                    }
                }
                totals.put(col.getName(), sum);
            }
        }
        return totals;
    }
}
