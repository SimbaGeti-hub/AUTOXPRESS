-- =====================================================================
-- V2__logic.sql : business logic inside the database
-- Error codes raised by this script (Java maps them to friendly messages):
--   AX001 insufficient stock        AX002 credit limit exceeded
--   AX003 payment problem           AX004 record is locked or in wrong state
--   AX005 operation not allowed     AX006 invalid input
-- =====================================================================

-- 1. Batches get a status: DRAFT while being captured, RECEIVED once stocked
ALTER TABLE import_batches
    ADD COLUMN status      VARCHAR(10) NOT NULL DEFAULT 'DRAFT'
                           CHECK (status IN ('DRAFT', 'RECEIVED')),
    ADD COLUMN received_at TIMESTAMPTZ;

-- 2. Automatic document numbers
CREATE SEQUENCE seq_batch_no   START 1;
CREATE SEQUENCE seq_receipt_no START 1;
CREATE SEQUENCE seq_job_no     START 1;

CREATE FUNCTION next_batch_no() RETURNS VARCHAR AS $$
    SELECT 'BATCH-' || to_char(now(), 'YYYY') || '-' || lpad(nextval('seq_batch_no')::text, 4, '0');
$$ LANGUAGE sql;

CREATE FUNCTION next_receipt_no() RETURNS VARCHAR AS $$
    SELECT 'RCT-' || to_char(now(), 'YYYY') || '-' || lpad(nextval('seq_receipt_no')::text, 6, '0');
$$ LANGUAGE sql;

CREATE FUNCTION next_job_no() RETURNS VARCHAR AS $$
    SELECT 'JOB-' || to_char(now(), 'YYYY') || '-' || lpad(nextval('seq_job_no')::text, 6, '0');
$$ LANGUAGE sql;

ALTER TABLE import_batches ALTER COLUMN batch_no   SET DEFAULT next_batch_no();
ALTER TABLE sales          ALTER COLUMN receipt_no SET DEFAULT next_receipt_no();
ALTER TABLE clinic_jobs    ALTER COLUMN job_no     SET DEFAULT next_job_no();

-- 3. Generic helpers
CREATE FUNCTION set_updated_at() RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at := now();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_products_updated_at
    BEFORE UPDATE ON products
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE FUNCTION forbid_change() RETURNS TRIGGER AS $$
BEGIN
    RAISE EXCEPTION '% records cannot be changed or deleted. Add a correcting record instead.', TG_TABLE_NAME
        USING ERRCODE = 'AX005';
END;
$$ LANGUAGE plpgsql;

-- 4. STOCK: every stock change is a row in stock_movements.
--    The guard checks availability, the apply trigger updates products.
CREATE FUNCTION stock_movement_guard() RETURNS TRIGGER AS $$
DECLARE
    v_qty  INTEGER;
    v_name VARCHAR(150);
BEGIN
    SELECT quantity_on_hand, name INTO v_qty, v_name
      FROM products WHERE id = NEW.product_id FOR UPDATE;      -- row lock: no two sales can take the last tire
    IF NEW.quantity < 0 AND v_qty + NEW.quantity < 0 THEN
        RAISE EXCEPTION 'Only % unit(s) of "%" in stock, but % requested', v_qty, v_name, -NEW.quantity
            USING ERRCODE = 'AX001';
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE FUNCTION stock_movement_apply() RETURNS TRIGGER AS $$
BEGIN
    UPDATE products SET quantity_on_hand = quantity_on_hand + NEW.quantity WHERE id = NEW.product_id;
    RETURN NULL;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_stock_movement_guard
    BEFORE INSERT ON stock_movements
    FOR EACH ROW EXECUTE FUNCTION stock_movement_guard();
CREATE TRIGGER trg_stock_movement_apply
    AFTER INSERT ON stock_movements
    FOR EACH ROW EXECUTE FUNCTION stock_movement_apply();
CREATE TRIGGER trg_stock_movement_immutable
    BEFORE UPDATE OR DELETE ON stock_movements
    FOR EACH ROW EXECUTE FUNCTION forbid_change();

CREATE FUNCTION adjust_stock(p_product_id BIGINT, p_delta INTEGER, p_note VARCHAR, p_user_id BIGINT)
RETURNS VOID AS $$
BEGIN
    IF p_delta = 0 THEN
        RAISE EXCEPTION 'Adjustment cannot be zero' USING ERRCODE = 'AX006';
    END IF;
    IF p_note IS NULL OR btrim(p_note) = '' THEN
        RAISE EXCEPTION 'A reason is required for a stock adjustment' USING ERRCODE = 'AX006';
    END IF;
    INSERT INTO stock_movements (product_id, movement_type, quantity, reference_type, note, created_by)
    VALUES (p_product_id, 'ADJUSTMENT', p_delta, 'MANUAL', p_note, p_user_id);
    INSERT INTO audit_log (user_id, action, entity, entity_id, details)
    VALUES (p_user_id, 'STOCK_ADJUSTMENT', 'products', p_product_id,
            jsonb_build_object('delta', p_delta, 'reason', p_note));
END;
$$ LANGUAGE plpgsql;

-- 5. IMPORT BATCHES: landed cost and receiving
CREATE FUNCTION calculate_batch_cost(p_batch_id BIGINT) RETURNS VOID AS $$
DECLARE
    v_extra       NUMERIC(14,2);
    v_total_value NUMERIC(18,2);
    v_total_qty   BIGINT;
BEGIN
    SELECT freight_cost + customs_cost + other_costs INTO v_extra
      FROM import_batches WHERE id = p_batch_id;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Import batch % not found', p_batch_id USING ERRCODE = 'AX006';
    END IF;

    SELECT COALESCE(SUM(quantity * unit_cost), 0), COALESCE(SUM(quantity), 0)
      INTO v_total_value, v_total_qty
      FROM batch_items WHERE batch_id = p_batch_id;
    IF v_total_qty = 0 THEN
        RETURN;
    END IF;

    -- freight, customs and other costs are shared in proportion to the value of each line
    UPDATE batch_items
       SET landed_unit_cost = ROUND(unit_cost + v_extra *
               CASE WHEN v_total_value > 0 THEN unit_cost / v_total_value
                    ELSE 1.0 / v_total_qty END, 2)
     WHERE batch_id = p_batch_id;
END;
$$ LANGUAGE plpgsql;

CREATE FUNCTION receive_batch(p_batch_id BIGINT, p_user_id BIGINT) RETURNS VOID AS $$
DECLARE
    v_status  VARCHAR(10);
    r         RECORD;
    v_old_qty INTEGER;
    v_old_avg NUMERIC(14,2);
BEGIN
    SELECT status INTO v_status FROM import_batches WHERE id = p_batch_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Import batch % not found', p_batch_id USING ERRCODE = 'AX006';
    END IF;
    IF v_status = 'RECEIVED' THEN
        RAISE EXCEPTION 'This batch has already been received' USING ERRCODE = 'AX004';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM batch_items WHERE batch_id = p_batch_id) THEN
        RAISE EXCEPTION 'A batch needs at least one item before it can be received' USING ERRCODE = 'AX006';
    END IF;

    PERFORM calculate_batch_cost(p_batch_id);

    FOR r IN SELECT * FROM batch_items WHERE batch_id = p_batch_id ORDER BY product_id LOOP
        SELECT quantity_on_hand, average_cost INTO v_old_qty, v_old_avg
          FROM products WHERE id = r.product_id FOR UPDATE;

        -- weighted average cost across old stock and the new batch
        UPDATE products
           SET average_cost = ROUND((v_old_qty * v_old_avg + r.quantity * r.landed_unit_cost)
                                    / (v_old_qty + r.quantity), 2),
               resale_price = r.resale_price
         WHERE id = r.product_id;

        INSERT INTO stock_movements (product_id, movement_type, quantity, reference_type, reference_id, note, created_by)
        VALUES (r.product_id, 'IMPORT', r.quantity, 'BATCH', p_batch_id, 'Batch received', p_user_id);
    END LOOP;

    UPDATE import_batches SET status = 'RECEIVED', received_at = now() WHERE id = p_batch_id;
END;
$$ LANGUAGE plpgsql;

CREATE FUNCTION guard_batch_items() RETURNS TRIGGER AS $$
DECLARE
    v_status VARCHAR(10);
BEGIN
    SELECT status INTO v_status FROM import_batches
     WHERE id = COALESCE(NEW.batch_id, OLD.batch_id);
    IF v_status = 'RECEIVED' THEN
        RAISE EXCEPTION 'This batch is already received and can no longer be changed' USING ERRCODE = 'AX004';
    END IF;
    IF TG_OP = 'DELETE' THEN
        RETURN OLD;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_batch_items_guard
    BEFORE INSERT OR UPDATE OR DELETE ON batch_items
    FOR EACH ROW EXECUTE FUNCTION guard_batch_items();

CREATE FUNCTION guard_import_batches() RETURNS TRIGGER AS $$
BEGIN
    IF TG_OP = 'DELETE' THEN
        IF OLD.status = 'RECEIVED' THEN
            RAISE EXCEPTION 'A received batch cannot be deleted' USING ERRCODE = 'AX004';
        END IF;
        RETURN OLD;
    END IF;
    IF OLD.status = 'RECEIVED' AND (
           NEW.status <> OLD.status OR NEW.supplier_id <> OLD.supplier_id
        OR NEW.freight_cost <> OLD.freight_cost OR NEW.customs_cost <> OLD.customs_cost
        OR NEW.other_costs <> OLD.other_costs) THEN
        RAISE EXCEPTION 'A received batch can no longer be changed' USING ERRCODE = 'AX004';
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_import_batches_guard
    BEFORE UPDATE OR DELETE ON import_batches
    FOR EACH ROW EXECUTE FUNCTION guard_import_batches();

-- 6. SALES
CREATE FUNCTION sale_item_before() RETURNS TRIGGER AS $$
BEGIN
    NEW.unit_cost_at_sale := (SELECT average_cost FROM products WHERE id = NEW.product_id);
    NEW.line_total        := ROUND(NEW.quantity * NEW.unit_price, 2);
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE FUNCTION sale_item_after() RETURNS TRIGGER AS $$
BEGIN
    INSERT INTO stock_movements (product_id, movement_type, quantity, reference_type, reference_id, created_by)
    SELECT NEW.product_id, 'SALE', -NEW.quantity, 'SALE', NEW.sale_id, s.cashier_id
      FROM sales s WHERE s.id = NEW.sale_id;
    RETURN NULL;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_sale_items_before
    BEFORE INSERT ON sale_items
    FOR EACH ROW EXECUTE FUNCTION sale_item_before();
CREATE TRIGGER trg_sale_items_after
    AFTER INSERT ON sale_items
    FOR EACH ROW EXECUTE FUNCTION sale_item_after();
CREATE TRIGGER trg_sale_items_immutable
    BEFORE UPDATE OR DELETE ON sale_items
    FOR EACH ROW EXECUTE FUNCTION forbid_change();
CREATE TRIGGER trg_sales_no_delete
    BEFORE DELETE ON sales
    FOR EACH ROW EXECUTE FUNCTION forbid_change();

-- p_items example: [{"product_id": 1, "quantity": 2}, {"product_id": 5, "quantity": 1, "unit_price": 90000}]
CREATE FUNCTION process_sale(
    p_customer_id       BIGINT,
    p_payment_type      VARCHAR,
    p_due_date          DATE,
    p_discount          NUMERIC,
    p_cashier_id        BIGINT,
    p_idempotency_token VARCHAR,
    p_items             JSONB,
    p_payment_method    VARCHAR DEFAULT 'CASH',
    p_initial_payment   NUMERIC DEFAULT 0,
    p_notes             TEXT    DEFAULT NULL
) RETURNS BIGINT AS $$
DECLARE
    v_sale_id     BIGINT;
    r             RECORD;
    v_price       NUMERIC(14,2);
    v_subtotal    NUMERIC(14,2);
    v_discount    NUMERIC(14,2) := COALESCE(p_discount, 0);
    v_total       NUMERIC(14,2);
    v_paid        NUMERIC(14,2);
    v_limit       NUMERIC(14,2);
    v_outstanding NUMERIC(14,2);
BEGIN
    -- the same submit twice returns the same sale (double click protection)
    IF p_idempotency_token IS NOT NULL THEN
        SELECT id INTO v_sale_id FROM sales WHERE idempotency_token = p_idempotency_token;
        IF FOUND THEN
            RETURN v_sale_id;
        END IF;
    END IF;

    IF p_payment_type NOT IN ('CASH', 'DEFERRED') THEN
        RAISE EXCEPTION 'Payment type must be CASH or DEFERRED' USING ERRCODE = 'AX006';
    END IF;
    IF p_items IS NULL OR jsonb_typeof(p_items) <> 'array' OR jsonb_array_length(p_items) = 0 THEN
        RAISE EXCEPTION 'A sale needs at least one item' USING ERRCODE = 'AX006';
    END IF;
    IF p_payment_type = 'DEFERRED' THEN
        IF p_customer_id IS NULL OR p_due_date IS NULL THEN
            RAISE EXCEPTION 'A deferred sale needs a customer and a due date' USING ERRCODE = 'AX006';
        END IF;
        IF p_due_date < CURRENT_DATE THEN
            RAISE EXCEPTION 'The due date cannot be in the past' USING ERRCODE = 'AX006';
        END IF;
    END IF;

    INSERT INTO sales (customer_id, payment_type, due_date, status, idempotency_token, cashier_id, notes)
    VALUES (p_customer_id, p_payment_type, p_due_date, 'COMPLETED', p_idempotency_token, p_cashier_id, p_notes)
    RETURNING id INTO v_sale_id;

    -- one row per product, in product order (keeps locking order the same for everyone)
    FOR r IN
        SELECT (e->>'product_id')::BIGINT                 AS product_id,
               SUM((e->>'quantity')::INTEGER)             AS quantity,
               MIN(NULLIF(e->>'unit_price', '')::NUMERIC) AS unit_price
          FROM jsonb_array_elements(p_items) e
         GROUP BY 1 ORDER BY 1
    LOOP
        IF r.quantity <= 0 THEN
            RAISE EXCEPTION 'Quantity must be at least 1' USING ERRCODE = 'AX006';
        END IF;
        SELECT resale_price INTO v_price FROM products WHERE id = r.product_id AND active;
        IF NOT FOUND THEN
            RAISE EXCEPTION 'Product % is not available for sale', r.product_id USING ERRCODE = 'AX006';
        END IF;
        v_price := COALESCE(r.unit_price, v_price);
        IF v_price < 0 THEN
            RAISE EXCEPTION 'Unit price cannot be negative' USING ERRCODE = 'AX006';
        END IF;
        INSERT INTO sale_items (sale_id, product_id, quantity, unit_price)   -- triggers deduct stock
        VALUES (v_sale_id, r.product_id, r.quantity, v_price);
    END LOOP;

    SELECT SUM(line_total) INTO v_subtotal FROM sale_items WHERE sale_id = v_sale_id;
    IF v_discount < 0 OR v_discount > v_subtotal THEN
        RAISE EXCEPTION 'The discount must be between 0 and the sale subtotal' USING ERRCODE = 'AX006';
    END IF;
    v_total := v_subtotal - v_discount;

    IF p_payment_type = 'CASH' THEN
        v_paid := v_total;
    ELSE
        v_paid := COALESCE(p_initial_payment, 0);
        IF v_paid < 0 OR v_paid > v_total THEN
            RAISE EXCEPTION 'The first payment must be between 0 and the sale total' USING ERRCODE = 'AX006';
        END IF;

        SELECT credit_limit INTO v_limit FROM customers
         WHERE id = p_customer_id AND active FOR UPDATE;        -- serialises credit checks per customer
        IF NOT FOUND THEN
            RAISE EXCEPTION 'Customer not found or inactive' USING ERRCODE = 'AX006';
        END IF;
        SELECT COALESCE(SUM(total - amount_paid), 0) INTO v_outstanding
          FROM sales
         WHERE customer_id = p_customer_id AND payment_type = 'DEFERRED'
           AND status = 'COMPLETED' AND id <> v_sale_id;
        IF v_outstanding + (v_total - v_paid) > v_limit THEN
            RAISE EXCEPTION 'Credit limit of % exceeded: current balance is %, this sale would add %',
                v_limit, v_outstanding, (v_total - v_paid) USING ERRCODE = 'AX002';
        END IF;
    END IF;

    UPDATE sales SET subtotal = v_subtotal, discount = v_discount, total = v_total WHERE id = v_sale_id;

    IF v_paid > 0 THEN
        INSERT INTO payments (sale_id, amount, method, received_by)
        VALUES (v_sale_id, v_paid, COALESCE(p_payment_method, 'CASH'), p_cashier_id);
    END IF;

    RETURN v_sale_id;
END;
$$ LANGUAGE plpgsql;

CREATE FUNCTION cancel_sale(p_sale_id BIGINT, p_user_id BIGINT, p_reason TEXT) RETURNS VOID AS $$
DECLARE
    v_status VARCHAR(12);
    v_paid   NUMERIC(14,2);
    r        RECORD;
BEGIN
    SELECT status, amount_paid INTO v_status, v_paid FROM sales WHERE id = p_sale_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Sale % not found', p_sale_id USING ERRCODE = 'AX006';
    END IF;
    IF v_status <> 'COMPLETED' THEN
        RAISE EXCEPTION 'Only completed sales can be cancelled' USING ERRCODE = 'AX004';
    END IF;
    IF p_reason IS NULL OR btrim(p_reason) = '' THEN
        RAISE EXCEPTION 'A reason is required to cancel a sale' USING ERRCODE = 'AX006';
    END IF;

    FOR r IN SELECT product_id, quantity FROM sale_items WHERE sale_id = p_sale_id ORDER BY product_id LOOP
        INSERT INTO stock_movements (product_id, movement_type, quantity, reference_type, reference_id, note, created_by)
        VALUES (r.product_id, 'RETURN', r.quantity, 'SALE', p_sale_id, 'Sale cancelled', p_user_id);
    END LOOP;

    UPDATE sales SET status = 'CANCELLED',
           notes = COALESCE(notes || ' | ', '') || 'Cancelled: ' || p_reason
     WHERE id = p_sale_id;

    INSERT INTO audit_log (user_id, action, entity, entity_id, details)
    VALUES (p_user_id, 'SALE_CANCELLED', 'sales', p_sale_id,
            jsonb_build_object('reason', p_reason, 'amount_paid_to_refund', v_paid));
END;
$$ LANGUAGE plpgsql;

-- 7. PAYMENTS (sales and clinic jobs)
CREATE FUNCTION payment_before() RETURNS TRIGGER AS $$
DECLARE
    v_total  NUMERIC(14,2);
    v_paid   NUMERIC(14,2);
    v_status VARCHAR(12);
BEGIN
    IF NEW.sale_id IS NOT NULL THEN
        SELECT total, amount_paid, status INTO v_total, v_paid, v_status
          FROM sales WHERE id = NEW.sale_id FOR UPDATE;
        IF v_status IS DISTINCT FROM 'COMPLETED' THEN
            RAISE EXCEPTION 'Payments can only be recorded on completed sales' USING ERRCODE = 'AX003';
        END IF;
    ELSE
        SELECT total, amount_paid, status INTO v_total, v_paid, v_status
          FROM clinic_jobs WHERE id = NEW.clinic_job_id FOR UPDATE;
        IF v_status IS NULL OR v_status = 'CANCELLED' THEN
            RAISE EXCEPTION 'Payments cannot be recorded on a cancelled or missing job' USING ERRCODE = 'AX003';
        END IF;
    END IF;
    IF NEW.amount > v_total - v_paid THEN
        RAISE EXCEPTION 'Payment of % exceeds the remaining balance of %', NEW.amount, v_total - v_paid
            USING ERRCODE = 'AX003';
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE FUNCTION payment_after() RETURNS TRIGGER AS $$
BEGIN
    IF NEW.sale_id IS NOT NULL THEN
        UPDATE sales SET amount_paid = amount_paid + NEW.amount WHERE id = NEW.sale_id;
    ELSE
        UPDATE clinic_jobs SET amount_paid = amount_paid + NEW.amount WHERE id = NEW.clinic_job_id;
    END IF;
    RETURN NULL;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_payments_before
    BEFORE INSERT ON payments
    FOR EACH ROW EXECUTE FUNCTION payment_before();
CREATE TRIGGER trg_payments_after
    AFTER INSERT ON payments
    FOR EACH ROW EXECUTE FUNCTION payment_after();
CREATE TRIGGER trg_payments_immutable
    BEFORE UPDATE OR DELETE ON payments
    FOR EACH ROW EXECUTE FUNCTION forbid_change();

CREATE FUNCTION record_payment(p_sale_id BIGINT, p_amount NUMERIC, p_method VARCHAR,
                               p_reference VARCHAR, p_user_id BIGINT) RETURNS BIGINT AS $$
DECLARE
    v_id BIGINT;
BEGIN
    INSERT INTO payments (sale_id, amount, method, reference, received_by)
    VALUES (p_sale_id, p_amount, p_method, p_reference, p_user_id)
    RETURNING id INTO v_id;
    RETURN v_id;
END;
$$ LANGUAGE plpgsql;

CREATE FUNCTION record_clinic_payment(p_job_id BIGINT, p_amount NUMERIC, p_method VARCHAR,
                                      p_reference VARCHAR, p_user_id BIGINT) RETURNS BIGINT AS $$
DECLARE
    v_id BIGINT;
BEGIN
    INSERT INTO payments (clinic_job_id, amount, method, reference, received_by)
    VALUES (p_job_id, p_amount, p_method, p_reference, p_user_id)
    RETURNING id INTO v_id;
    RETURN v_id;
END;
$$ LANGUAGE plpgsql;

-- 8. TIRE CLINIC
CREATE FUNCTION clinic_item_before() RETURNS TRIGGER AS $$
DECLARE
    v_status VARCHAR(12);
BEGIN
    SELECT status INTO v_status FROM clinic_jobs WHERE id = COALESCE(NEW.job_id, OLD.job_id);
    IF v_status IN ('COMPLETED', 'CANCELLED') THEN
        RAISE EXCEPTION 'Items cannot be changed on a completed or cancelled job' USING ERRCODE = 'AX004';
    END IF;
    IF TG_OP = 'DELETE' THEN
        RETURN OLD;
    END IF;
    IF TG_OP = 'UPDATE' AND OLD.item_type = 'PART'
       AND (NEW.quantity <> OLD.quantity OR NEW.product_id IS DISTINCT FROM OLD.product_id) THEN
        RAISE EXCEPTION 'To change a part, remove it and add it again' USING ERRCODE = 'AX005';
    END IF;
    NEW.line_total := ROUND(NEW.quantity * NEW.unit_price, 2);
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE FUNCTION clinic_item_after() RETURNS TRIGGER AS $$
DECLARE
    v_job BIGINT := COALESCE(NEW.job_id, OLD.job_id);
BEGIN
    IF TG_OP = 'INSERT' AND NEW.item_type = 'PART' THEN
        INSERT INTO stock_movements (product_id, movement_type, quantity, reference_type, reference_id, created_by)
        SELECT NEW.product_id, 'CLINIC_USE', -NEW.quantity, 'CLINIC_JOB', NEW.job_id, j.created_by
          FROM clinic_jobs j WHERE j.id = NEW.job_id;
    ELSIF TG_OP = 'DELETE' AND OLD.item_type = 'PART' THEN
        INSERT INTO stock_movements (product_id, movement_type, quantity, reference_type, reference_id, note, created_by)
        SELECT OLD.product_id, 'RETURN', OLD.quantity, 'CLINIC_JOB', OLD.job_id, 'Part removed from job', j.created_by
          FROM clinic_jobs j WHERE j.id = OLD.job_id;
    END IF;

    UPDATE clinic_jobs
       SET total = (SELECT COALESCE(SUM(line_total), 0) FROM clinic_job_items WHERE job_id = v_job)
     WHERE id = v_job;
    RETURN NULL;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_clinic_items_before
    BEFORE INSERT OR UPDATE OR DELETE ON clinic_job_items
    FOR EACH ROW EXECUTE FUNCTION clinic_item_before();
CREATE TRIGGER trg_clinic_items_after
    AFTER INSERT OR UPDATE OR DELETE ON clinic_job_items
    FOR EACH ROW EXECUTE FUNCTION clinic_item_after();

CREATE FUNCTION clinic_job_before() RETURNS TRIGGER AS $$
BEGIN
    IF OLD.status IN ('COMPLETED', 'CANCELLED') AND NEW.status <> OLD.status THEN
        RAISE EXCEPTION 'A % job cannot be reopened', lower(OLD.status) USING ERRCODE = 'AX004';
    END IF;
    IF NEW.status = 'COMPLETED' AND OLD.status <> 'COMPLETED' THEN
        NEW.completed_at := COALESCE(NEW.completed_at, now());
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE FUNCTION clinic_job_after() RETURNS TRIGGER AS $$
DECLARE
    r RECORD;
BEGIN
    IF NEW.status = 'CANCELLED' AND OLD.status <> 'CANCELLED' THEN
        FOR r IN SELECT product_id, quantity FROM clinic_job_items
                  WHERE job_id = NEW.id AND item_type = 'PART' ORDER BY product_id LOOP
            INSERT INTO stock_movements (product_id, movement_type, quantity, reference_type, reference_id, note, created_by)
            VALUES (r.product_id, 'RETURN', r.quantity, 'CLINIC_JOB', NEW.id, 'Job cancelled', NEW.created_by);
        END LOOP;
    END IF;
    RETURN NULL;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_clinic_jobs_before
    BEFORE UPDATE ON clinic_jobs
    FOR EACH ROW EXECUTE FUNCTION clinic_job_before();
CREATE TRIGGER trg_clinic_jobs_after
    AFTER UPDATE OF status ON clinic_jobs
    FOR EACH ROW EXECUTE FUNCTION clinic_job_after();

-- 9. AUDIT: every resale price change is logged.
--    Java can name the user first with: SELECT set_config('app.current_user', 'username', true)
CREATE FUNCTION audit_product_price() RETURNS TRIGGER AS $$
BEGIN
    IF NEW.resale_price IS DISTINCT FROM OLD.resale_price THEN
        INSERT INTO audit_log (username, action, entity, entity_id, details)
        VALUES (NULLIF(current_setting('app.current_user', true), ''), 'PRICE_CHANGE', 'products', NEW.id,
                jsonb_build_object('sku', NEW.sku, 'old_price', OLD.resale_price, 'new_price', NEW.resale_price));
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_products_price_audit
    AFTER UPDATE OF resale_price ON products
    FOR EACH ROW EXECUTE FUNCTION audit_product_price();
