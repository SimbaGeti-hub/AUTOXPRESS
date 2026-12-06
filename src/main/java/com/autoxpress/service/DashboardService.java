package com.autoxpress.service;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** Reads the report views created in V3 for the dashboard cards and tables. */
@Service
public class DashboardService {

    private static final String TODAY = "(now() AT TIME ZONE 'Africa/Kampala')::date";

    private final JdbcTemplate jdbc;

    public DashboardService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Map<String, Object> kpis() {
        Map<String, Object> k = new LinkedHashMap<>();
        k.put("salesToday", jdbc.queryForObject(
                "SELECT COALESCE(SUM(revenue), 0) FROM v_sale_profit WHERE sale_day = " + TODAY, BigDecimal.class));
        k.put("profitToday", jdbc.queryForObject(
                "SELECT COALESCE(SUM(profit), 0) FROM v_sale_profit WHERE sale_day = " + TODAY, BigDecimal.class));
        k.put("salesCountToday", jdbc.queryForObject(
                "SELECT COUNT(*) FROM v_sale_profit WHERE sale_day = " + TODAY, Long.class));
        k.put("outstanding", jdbc.queryForObject(
                "SELECT COALESCE(SUM(balance), 0) FROM v_open_sales_aging", BigDecimal.class));
        k.put("overdue", jdbc.queryForObject(
                "SELECT COALESCE(SUM(balance), 0) FROM v_open_sales_aging WHERE days_overdue > 0", BigDecimal.class));
        k.put("lowStockCount", jdbc.queryForObject("SELECT COUNT(*) FROM v_low_stock", Long.class));
        k.put("openJobs", jdbc.queryForObject(
                "SELECT COUNT(*) FROM clinic_jobs WHERE status IN ('OPEN', 'IN_PROGRESS')", Long.class));
        k.put("stockValue", jdbc.queryForObject(
                "SELECT COALESCE(SUM(stock_value), 0) FROM v_stock_status", BigDecimal.class));
        return k;
    }

    public List<Map<String, Object>> lowStock() {
        return jdbc.queryForList("SELECT name, quantity_on_hand, reorder_level, stock_status, suggested_order_qty "
                + "FROM v_low_stock ORDER BY quantity_on_hand, name LIMIT 6");
    }

    public List<Map<String, Object>> topDebtors() {
        return jdbc.queryForList("SELECT customer_name, total_owed, overdue_amount, max_days_overdue "
                + "FROM v_debtors ORDER BY total_owed DESC LIMIT 5");
    }

    public List<Map<String, Object>> agingSummary() {
        return jdbc.queryForList("SELECT aging_bucket, COUNT(*) AS invoices, SUM(balance) AS amount "
                + "FROM v_open_sales_aging GROUP BY aging_bucket "
                + "ORDER BY CASE aging_bucket WHEN 'NOT_DUE' THEN 0 WHEN '1-30' THEN 1 WHEN '31-60' THEN 2 ELSE 3 END");
    }

    public List<Map<String, Object>> recentSales() {
        return jdbc.queryForList("SELECT receipt_no, sale_day, payment_type, revenue "
                + "FROM v_sale_profit ORDER BY sale_id DESC LIMIT 6");
    }
}
