-- AutoXpress SQL demonstration. Run one statement at a time (Ctrl+Enter in DBeaver).

-- 1. Basic SELECT with ORDER BY and LIMIT
SELECT sku, name, quantity_on_hand, resale_price FROM products ORDER BY name LIMIT 10;

-- 2. JOIN: each product with its category
SELECT p.sku, p.name, c.name AS category, p.quantity_on_hand
  FROM products p JOIN categories c ON c.id = p.category_id
 ORDER BY c.name, p.name;

-- 3. GROUP BY, aggregates and HAVING: stock value per category
SELECT c.name AS category, COUNT(*) AS products, SUM(p.quantity_on_hand) AS units,
       SUM(p.quantity_on_hand * p.average_cost) AS stock_value
  FROM products p JOIN categories c ON c.id = p.category_id
 GROUP BY c.name
HAVING SUM(p.quantity_on_hand) > 0
 ORDER BY stock_value DESC;

-- 4. Landed cost: each item's unit cost against its landed cost (the share of freight and customs)
SELECT b.batch_no, p.name, bi.quantity, bi.unit_cost, bi.landed_unit_cost,
       bi.landed_unit_cost - bi.unit_cost AS share_of_extra_costs
  FROM batch_items bi
  JOIN import_batches b ON b.id = bi.batch_id
  JOIN products p ON p.id = bi.product_id
 ORDER BY b.batch_no, p.name;

-- 5. A VIEW: unpaid credit by customer
SELECT customer_name, total_owed, overdue_amount, max_days_overdue FROM v_debtors ORDER BY total_owed DESC;

-- 6. A WINDOW FUNCTION (RANK) inside a view: products ranked by profit
SELECT name, units_sold, gross_profit, units_rank, profit_rank FROM v_top_products ORDER BY profit_rank LIMIT 5;

-- 7. Which import country gives the best margin (view with aggregates)
SELECT country_of_origin, batches, expected_profit, expected_margin_pct
  FROM v_imports_by_country ORDER BY expected_margin_pct DESC;

-- 8. SUBQUERY with NOT EXISTS: customers who never bought anything
SELECT c.name FROM customers c WHERE NOT EXISTS (SELECT 1 FROM sales s WHERE s.customer_id = c.id);

-- 9. The stock trail of one product (every change is a stock movement)
SELECT created_at, movement_type, quantity, reference_type
  FROM stock_movements
 WHERE product_id = (SELECT id FROM products WHERE sku = 'TIR-PIR-20555R16')
 ORDER BY id;

-- 10. The triggers that enforce the rules
SELECT event_object_table AS table_name, trigger_name, action_timing, event_manipulation
  FROM information_schema.triggers WHERE trigger_schema = 'public' ORDER BY 1, 2;

-- 11. The functions we wrote
SELECT routine_name FROM information_schema.routines
 WHERE routine_schema = 'public' AND routine_type = 'FUNCTION' ORDER BY 1;

-- 12. The audit trail (JSONB details)
SELECT created_at, username, action, entity, details FROM audit_log ORDER BY id DESC LIMIT 10;

-- 13. Proof the rules live in the database. Select each block and press Alt+X (run script).
--     Both end with ROLLBACK, so nothing changes.
-- 13a. Try to sell 99999 tires: refused with AX001
BEGIN;
SELECT process_sale(NULL, 'CASH', NULL, 0, (SELECT id FROM users WHERE username = 'cashier1'), NULL,
       (SELECT jsonb_build_array(jsonb_build_object('product_id', id, 'quantity', 99999))
          FROM products WHERE sku = 'TIR-PIR-20555R16'));
ROLLBACK;

-- 13b. Try to edit history: refused with AX005
BEGIN;
UPDATE stock_movements SET quantity = 1 WHERE id = (SELECT MIN(id) FROM stock_movements);
ROLLBACK;
