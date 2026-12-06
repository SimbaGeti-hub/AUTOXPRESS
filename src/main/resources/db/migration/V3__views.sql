-- =====================================================================
-- V3__views.sql : saved reports used by the dashboard and report pages
-- =====================================================================

-- Stock position of every active product
CREATE VIEW v_stock_status AS
SELECT p.id, p.sku, p.name, c.name AS category, p.brand, p.condition, p.tire_size,
       p.quantity_on_hand, p.reorder_level, p.average_cost, p.resale_price,
       ROUND(p.quantity_on_hand * p.average_cost, 2) AS stock_value,
       ROUND(p.quantity_on_hand * p.resale_price, 2) AS retail_value,
       CASE WHEN p.resale_price > 0
            THEN ROUND((p.resale_price - p.average_cost) * 100 / p.resale_price, 1) END AS margin_pct,
       CASE WHEN p.quantity_on_hand = 0                THEN 'OUT_OF_STOCK'
            WHEN p.quantity_on_hand <= p.reorder_level THEN 'LOW'
            ELSE 'OK' END AS stock_status
  FROM products p
  JOIN categories c ON c.id = p.category_id
 WHERE p.active;

-- Products to reorder, with a suggested quantity (restock up to twice the reorder level)
CREATE VIEW v_low_stock AS
SELECT id, sku, name, category, brand, tire_size, quantity_on_hand, reorder_level, stock_status,
       GREATEST(reorder_level * 2 - quantity_on_hand, 0) AS suggested_order_qty
  FROM v_stock_status
 WHERE stock_status <> 'OK';

-- Every unpaid deferred sale with its age bucket
CREATE VIEW v_open_sales_aging AS
SELECT s.id AS sale_id, s.receipt_no, s.customer_id, cu.name AS customer_name, cu.phone,
       s.sale_date, s.due_date, s.total, s.amount_paid,
       s.total - s.amount_paid AS balance,
       GREATEST(CURRENT_DATE - s.due_date, 0) AS days_overdue,
       CASE WHEN CURRENT_DATE <= s.due_date          THEN 'NOT_DUE'
            WHEN CURRENT_DATE - s.due_date <= 30     THEN '1-30'
            WHEN CURRENT_DATE - s.due_date <= 60     THEN '31-60'
            ELSE '60+' END AS aging_bucket
  FROM sales s
  JOIN customers cu ON cu.id = s.customer_id
 WHERE s.payment_type = 'DEFERRED' AND s.status = 'COMPLETED' AND s.amount_paid < s.total;

-- One row per customer who owes money
CREATE VIEW v_debtors AS
SELECT customer_id, customer_name, phone,
       COUNT(*)                                              AS open_sales,
       SUM(balance)                                          AS total_owed,
       SUM(balance) FILTER (WHERE days_overdue > 0)          AS overdue_amount,
       MAX(days_overdue)                                     AS max_days_overdue,
       MIN(due_date)                                         AS earliest_due_date
  FROM v_open_sales_aging
 GROUP BY customer_id, customer_name, phone;

-- Revenue, cost and profit per completed sale
CREATE VIEW v_sale_profit AS
SELECT s.id AS sale_id, s.receipt_no,
       (s.sale_date AT TIME ZONE 'Africa/Kampala')::date AS sale_day,
       s.payment_type, s.total AS revenue,
       COALESCE(SUM(si.quantity * si.unit_cost_at_sale), 0) AS cost,
       s.total - COALESCE(SUM(si.quantity * si.unit_cost_at_sale), 0) AS profit
  FROM sales s
  LEFT JOIN sale_items si ON si.sale_id = s.id
 WHERE s.status = 'COMPLETED'
 GROUP BY s.id;

CREATE VIEW v_daily_sales AS
SELECT sp.sale_day,
       COUNT(*)                                         AS sales_count,
       SUM(sp.revenue)                                  AS revenue,
       SUM(sp.revenue) FILTER (WHERE sp.payment_type = 'CASH')     AS cash_sales,
       SUM(sp.revenue) FILTER (WHERE sp.payment_type = 'DEFERRED') AS deferred_sales,
       SUM(sp.profit)                                   AS profit
  FROM v_sale_profit sp
 GROUP BY sp.sale_day;

-- Gross profit per product (before sale-level discounts)
CREATE VIEW v_profit_by_product AS
SELECT p.id AS product_id, p.sku, p.name, c.name AS category,
       SUM(si.quantity)                                     AS units_sold,
       SUM(si.line_total)                                   AS revenue,
       SUM(si.quantity * si.unit_cost_at_sale)              AS cost,
       SUM(si.line_total - si.quantity * si.unit_cost_at_sale) AS gross_profit,
       CASE WHEN SUM(si.line_total) > 0
            THEN ROUND(SUM(si.line_total - si.quantity * si.unit_cost_at_sale) * 100 / SUM(si.line_total), 1)
       END AS margin_pct
  FROM sale_items si
  JOIN sales s      ON s.id = si.sale_id AND s.status = 'COMPLETED'
  JOIN products p   ON p.id = si.product_id
  JOIN categories c ON c.id = p.category_id
 GROUP BY p.id, p.sku, p.name, c.name;

-- Ranking with a window function
CREATE VIEW v_top_products AS
SELECT RANK() OVER (ORDER BY units_sold DESC)   AS units_rank,
       RANK() OVER (ORDER BY gross_profit DESC) AS profit_rank,
       product_id, sku, name, category, units_sold, revenue, gross_profit, margin_pct
  FROM v_profit_by_product;

-- One row per import batch with total landed cost and expected profit
CREATE VIEW v_batch_summary AS
SELECT b.id AS batch_id, b.batch_no, b.import_date, b.status,
       su.name AS supplier, b.country_of_origin,
       COUNT(bi.id)                                   AS lines,
       COALESCE(SUM(bi.quantity), 0)                  AS units,
       COALESCE(SUM(bi.quantity * bi.unit_cost), 0)   AS goods_cost,
       b.freight_cost + b.customs_cost + b.other_costs AS extra_costs,
       COALESCE(SUM(bi.quantity * bi.landed_unit_cost), 0) AS total_landed_cost,
       COALESCE(SUM(bi.quantity * bi.resale_price), 0)     AS expected_revenue,
       COALESCE(SUM(bi.quantity * (bi.resale_price - bi.landed_unit_cost)), 0) AS expected_profit
  FROM import_batches b
  JOIN suppliers su ON su.id = b.supplier_id
  LEFT JOIN batch_items bi ON bi.batch_id = b.id
 GROUP BY b.id, su.name;

-- Which import country gives the best expected margin (received batches only)
CREATE VIEW v_imports_by_country AS
SELECT country_of_origin,
       COUNT(*)                         AS batches,
       SUM(units)                       AS units,
       SUM(total_landed_cost)           AS total_landed_cost,
       SUM(expected_revenue)            AS expected_revenue,
       SUM(expected_profit)             AS expected_profit,
       CASE WHEN SUM(expected_revenue) > 0
            THEN ROUND(SUM(expected_profit) * 100 / SUM(expected_revenue), 1) END AS expected_margin_pct
  FROM v_batch_summary
 WHERE status = 'RECEIVED'
 GROUP BY country_of_origin;

-- Tire clinic activity per day
CREATE VIEW v_clinic_daily AS
SELECT (completed_at AT TIME ZONE 'Africa/Kampala')::date AS job_day,
       COUNT(*)         AS jobs_completed,
       SUM(total)       AS billed,
       SUM(amount_paid) AS collected,
       SUM(total - amount_paid) AS unpaid
  FROM clinic_jobs
 WHERE status = 'COMPLETED'
 GROUP BY 1;
