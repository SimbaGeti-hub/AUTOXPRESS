package com.autoxpress.service;

import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class DebtorService {

    private final JdbcTemplate jdbc;

    public DebtorService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Map<String, Object> totals() {
        return jdbc.queryForMap("SELECT COALESCE(SUM(balance), 0) AS owed, "
                + "COALESCE(SUM(balance) FILTER (WHERE days_overdue > 0), 0) AS overdue, "
                + "COUNT(DISTINCT customer_id) AS customers FROM v_open_sales_aging");
    }

    public List<Map<String, Object>> aging() {
        return jdbc.queryForList("SELECT aging_bucket, COUNT(*) AS invoices, SUM(balance) AS amount "
                + "FROM v_open_sales_aging GROUP BY aging_bucket "
                + "ORDER BY CASE aging_bucket WHEN 'NOT_DUE' THEN 0 WHEN '1-30' THEN 1 WHEN '31-60' THEN 2 ELSE 3 END");
    }

    public List<Map<String, Object>> debtors() {
        return jdbc.queryForList("SELECT customer_id, customer_name, phone, open_sales, total_owed, "
                + "COALESCE(overdue_amount, 0) AS overdue_amount, max_days_overdue, earliest_due_date "
                + "FROM v_debtors ORDER BY total_owed DESC");
    }

    public List<Map<String, Object>> invoices(String bucket) {
        String clean = List.of("NOT_DUE", "1-30", "31-60", "60+").contains(bucket) ? bucket : "all";
        return jdbc.queryForList("SELECT sale_id, receipt_no, customer_id, customer_name, due_date, total, balance, "
                + "days_overdue, aging_bucket FROM v_open_sales_aging "
                + "WHERE CAST(? AS text) = 'all' OR aging_bucket = ? ORDER BY days_overdue DESC, due_date",
                clean, clean);
    }
}
