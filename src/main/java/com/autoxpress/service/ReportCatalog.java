package com.autoxpress.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * The list of reports. Column types: t text, d date, m money (summed), q quantity (summed),
 * n number (not summed), p percent.
 */
public final class ReportCatalog {

    @Getter
    @AllArgsConstructor
    public static class Column {
        private final String name;
        private final String label;
        private final String type;
    }

    @Getter
    @AllArgsConstructor
    public static class Def {
        private final String key;
        private final String group;
        private final String title;
        private final String description;
        private final String sql;
        private final boolean dated;
        private final List<Column> columns;
    }

    private static final Map<String, Def> DEFS = new LinkedHashMap<>();

    private static Column c(String name, String label, String type) {
        return new Column(name, label, type);
    }

    private static void add(String key, String group, String title, String description, String sql,
                            boolean dated, Column... columns) {
        DEFS.put(key, new Def(key, group, title, description, sql, dated, List.of(columns)));
    }

    static {
        add("daily-sales", "Sales", "Daily sales and profit",
                "Revenue, cash and credit sales and profit for each day in the chosen period.",
                "SELECT sale_day, sales_count, revenue, cash_sales, deferred_sales, profit FROM v_daily_sales "
                        + "WHERE sale_day BETWEEN ? AND ? ORDER BY sale_day DESC",
                true,
                c("sale_day", "Day", "d"), c("sales_count", "Sales", "q"), c("revenue", "Revenue (UGX)", "m"),
                c("cash_sales", "Cash sales (UGX)", "m"), c("deferred_sales", "Deferred sales (UGX)", "m"),
                c("profit", "Profit (UGX)", "m"));

        add("profit-by-product", "Sales", "Profit by product",
                "Units sold, revenue, cost and gross profit for every product, all time.",
                "SELECT sku, name, category, units_sold, revenue, cost, gross_profit, margin_pct "
                        + "FROM v_profit_by_product ORDER BY gross_profit DESC",
                false,
                c("sku", "SKU", "t"), c("name", "Product", "t"), c("category", "Category", "t"),
                c("units_sold", "Units sold", "q"), c("revenue", "Revenue (UGX)", "m"), c("cost", "Cost (UGX)", "m"),
                c("gross_profit", "Gross profit (UGX)", "m"), c("margin_pct", "Margin", "p"));

        add("stock-status", "Stock", "Stock position",
                "Every active product with quantity, cost value, retail value and stock status.",
                "SELECT sku, name, category, quantity_on_hand, reorder_level, average_cost, resale_price, "
                        + "stock_value, retail_value, margin_pct, stock_status FROM v_stock_status ORDER BY name",
                false,
                c("sku", "SKU", "t"), c("name", "Product", "t"), c("category", "Category", "t"),
                c("quantity_on_hand", "In stock", "q"), c("reorder_level", "Reorder level", "n"),
                c("average_cost", "Average cost (UGX)", "n"), c("resale_price", "Price (UGX)", "n"),
                c("stock_value", "Stock value (UGX)", "m"), c("retail_value", "Retail value (UGX)", "m"),
                c("margin_pct", "Margin", "p"), c("stock_status", "Status", "t"));

        add("low-stock", "Stock", "Low stock and reorder list",
                "Products at or below their reorder level, with a suggested order quantity.",
                "SELECT sku, name, category, quantity_on_hand, reorder_level, suggested_order_qty, stock_status "
                        + "FROM v_low_stock ORDER BY quantity_on_hand, name",
                false,
                c("sku", "SKU", "t"), c("name", "Product", "t"), c("category", "Category", "t"),
                c("quantity_on_hand", "In stock", "q"), c("reorder_level", "Reorder level", "n"),
                c("suggested_order_qty", "Suggested order", "q"), c("stock_status", "Status", "t"));

        add("debtors", "Credit", "Unpaid credit invoices",
                "Every unpaid deferred sale with its balance and how many days it is overdue.",
                "SELECT receipt_no, customer_name, phone, due_date, total, amount_paid, balance, days_overdue, aging_bucket "
                        + "FROM v_open_sales_aging ORDER BY days_overdue DESC, due_date",
                false,
                c("receipt_no", "Receipt", "t"), c("customer_name", "Customer", "t"), c("phone", "Phone", "t"),
                c("due_date", "Due date", "d"), c("total", "Total (UGX)", "m"), c("amount_paid", "Paid (UGX)", "m"),
                c("balance", "Balance (UGX)", "m"), c("days_overdue", "Days overdue", "n"), c("aging_bucket", "Age group", "t"));

        add("imports-by-country", "Imports", "Imports by country of origin",
                "Which import country gives the best expected margin (received batches only).",
                "SELECT country_of_origin, batches, units, total_landed_cost, expected_revenue, expected_profit, "
                        + "expected_margin_pct FROM v_imports_by_country ORDER BY expected_margin_pct DESC NULLS LAST",
                false,
                c("country_of_origin", "Country", "t"), c("batches", "Batches", "q"), c("units", "Units", "q"),
                c("total_landed_cost", "Landed cost (UGX)", "m"), c("expected_revenue", "Expected revenue (UGX)", "m"),
                c("expected_profit", "Expected profit (UGX)", "m"), c("expected_margin_pct", "Expected margin", "p"));

        add("batches", "Imports", "Import batches",
                "Every batch with goods cost, extra costs, landed cost and expected profit.",
                "SELECT batch_no, import_date, status, supplier, country_of_origin, units, goods_cost, extra_costs, "
                        + "total_landed_cost, expected_revenue, expected_profit FROM v_batch_summary ORDER BY batch_id DESC",
                false,
                c("batch_no", "Batch", "t"), c("import_date", "Date", "d"), c("status", "Status", "t"),
                c("supplier", "Supplier", "t"), c("country_of_origin", "Country", "t"), c("units", "Units", "q"),
                c("goods_cost", "Goods cost (UGX)", "m"), c("extra_costs", "Freight and customs (UGX)", "m"),
                c("total_landed_cost", "Landed cost (UGX)", "m"), c("expected_revenue", "Expected revenue (UGX)", "m"),
                c("expected_profit", "Expected profit (UGX)", "m"));

        add("clinic-income", "Tire clinic", "Tire clinic income",
                "Completed jobs per day with the amount billed, collected and still unpaid.",
                "SELECT job_day, jobs_completed, billed, collected, unpaid FROM v_clinic_daily "
                        + "WHERE job_day BETWEEN ? AND ? ORDER BY job_day DESC",
                true,
                c("job_day", "Day", "d"), c("jobs_completed", "Jobs completed", "q"), c("billed", "Billed (UGX)", "m"),
                c("collected", "Collected (UGX)", "m"), c("unpaid", "Unpaid (UGX)", "m"));
    }

    private ReportCatalog() {
    }

    public static Map<String, Def> all() {
        return DEFS;
    }

    /** Returns the report for the key, or the first report when the key is unknown. */
    public static Def get(String key) {
        Def def = key == null ? null : DEFS.get(key);
        return def != null ? def : DEFS.values().iterator().next();
    }
}
