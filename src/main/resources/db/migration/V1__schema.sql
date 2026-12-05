-- =====================================================================
-- AutoXpress Uganda Limited
-- V1__schema.sql  (Flyway migration, PostgreSQL 14+)
-- Tables, constraints, indexes and reference data.
-- Triggers, functions and views come in V2 and V3.
-- Money columns are NUMERIC(14,2) in UGX.
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. SECURITY: roles and users
-- ---------------------------------------------------------------------
CREATE TABLE roles (
    id          SMALLSERIAL PRIMARY KEY,
    name        VARCHAR(30) NOT NULL UNIQUE
                CHECK (name IN ('ADMIN', 'MANAGER', 'CASHIER', 'MECHANIC')),
    description VARCHAR(200)
);

CREATE TABLE users (
    id                    BIGSERIAL PRIMARY KEY,
    full_name             VARCHAR(120) NOT NULL,
    username              VARCHAR(50)  NOT NULL UNIQUE,
    email                 VARCHAR(120) UNIQUE,
    password_hash         VARCHAR(100) NOT NULL,          -- BCrypt hash, never plain text
    role_id               SMALLINT     NOT NULL REFERENCES roles(id),
    active                BOOLEAN      NOT NULL DEFAULT TRUE,
    must_change_password  BOOLEAN      NOT NULL DEFAULT TRUE,
    failed_attempts       SMALLINT     NOT NULL DEFAULT 0 CHECK (failed_attempts >= 0),
    locked_until          TIMESTAMPTZ,                    -- account lockout
    last_login_at         TIMESTAMPTZ,
    created_at            TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- ---------------------------------------------------------------------
-- 2. INVENTORY: suppliers, categories, products
-- ---------------------------------------------------------------------
CREATE TABLE suppliers (
    id              BIGSERIAL PRIMARY KEY,
    name            VARCHAR(150) NOT NULL UNIQUE,
    country         VARCHAR(60)  NOT NULL,                -- Italy, Germany, Japan, Kenya, China
    contact_person  VARCHAR(120),
    phone           VARCHAR(30),
    email           VARCHAR(120),
    address         VARCHAR(250),
    active          BOOLEAN      NOT NULL DEFAULT TRUE,   -- soft delete
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE categories (
    id          SMALLSERIAL PRIMARY KEY,
    name        VARCHAR(80) NOT NULL UNIQUE,
    description VARCHAR(200)
);

CREATE TABLE products (
    id                BIGSERIAL PRIMARY KEY,
    sku               VARCHAR(40)  NOT NULL UNIQUE,       -- barcode / SKU lookup
    name              VARCHAR(150) NOT NULL,
    category_id       SMALLINT     NOT NULL REFERENCES categories(id),
    brand             VARCHAR(80),
    condition         VARCHAR(10)  NOT NULL DEFAULT 'NEW'
                      CHECK (condition IN ('NEW', 'USED')),
    tire_size         VARCHAR(20),                        -- e.g. 205/55 R16 (null for non-tires)
    specs             TEXT,
    image_path        VARCHAR(250),
    quantity_on_hand  INTEGER      NOT NULL DEFAULT 0 CHECK (quantity_on_hand >= 0),
    reorder_level     INTEGER      NOT NULL DEFAULT 5 CHECK (reorder_level >= 0),
    average_cost      NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (average_cost >= 0),
    resale_price      NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (resale_price >= 0),
    warranty_months   SMALLINT     NOT NULL DEFAULT 0 CHECK (warranty_months >= 0),
    active            BOOLEAN      NOT NULL DEFAULT TRUE,
    version           BIGINT       NOT NULL DEFAULT 0,    -- optimistic locking (JPA @Version)
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- ---------------------------------------------------------------------
-- 3. PROCUREMENT: replaces the "4quire" books
-- ---------------------------------------------------------------------
CREATE TABLE import_batches (
    id                  BIGSERIAL PRIMARY KEY,
    batch_no            VARCHAR(30)  NOT NULL UNIQUE,     -- e.g. BATCH-2026-0001
    supplier_id         BIGINT       NOT NULL REFERENCES suppliers(id),
    country_of_origin   VARCHAR(60)  NOT NULL,
    import_date         DATE         NOT NULL DEFAULT CURRENT_DATE,
    invoice_no          VARCHAR(60),
    freight_cost        NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (freight_cost >= 0),
    customs_cost        NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (customs_cost >= 0),
    other_costs         NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (other_costs >= 0),
    notes               TEXT,
    created_by          BIGINT       NOT NULL REFERENCES users(id),
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE batch_items (
    id                BIGSERIAL PRIMARY KEY,
    batch_id          BIGINT       NOT NULL REFERENCES import_batches(id) ON DELETE CASCADE,
    product_id        BIGINT       NOT NULL REFERENCES products(id),
    quantity          INTEGER      NOT NULL CHECK (quantity > 0),
    unit_cost         NUMERIC(14,2) NOT NULL CHECK (unit_cost >= 0),
    landed_unit_cost  NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (landed_unit_cost >= 0),
                      -- unit_cost + share of freight, customs and other costs (filled by V2 logic)
    resale_price      NUMERIC(14,2) NOT NULL CHECK (resale_price >= 0),
    dot_code          VARCHAR(10),                        -- tire manufacture week/year, e.g. 2324
    UNIQUE (batch_id, product_id)
);

CREATE TABLE stock_movements (
    id              BIGSERIAL PRIMARY KEY,
    product_id      BIGINT      NOT NULL REFERENCES products(id),
    movement_type   VARCHAR(20) NOT NULL
                    CHECK (movement_type IN ('IMPORT', 'SALE', 'CLINIC_USE', 'ADJUSTMENT', 'RETURN')),
    quantity        INTEGER     NOT NULL CHECK (quantity <> 0),   -- positive in, negative out
    reference_type  VARCHAR(20),                                  -- BATCH, SALE, CLINIC_JOB
    reference_id    BIGINT,
    note            VARCHAR(250),
    created_by      BIGINT      REFERENCES users(id),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- ---------------------------------------------------------------------
-- 4. CUSTOMERS and VEHICLES
-- ---------------------------------------------------------------------
CREATE TABLE customers (
    id              BIGSERIAL PRIMARY KEY,
    customer_type   VARCHAR(15)  NOT NULL DEFAULT 'INDIVIDUAL'
                    CHECK (customer_type IN ('INDIVIDUAL', 'ORGANIZATION')),
    name            VARCHAR(150) NOT NULL,
    contact_person  VARCHAR(120),                         -- for organizations
    phone           VARCHAR(30)  NOT NULL,
    email           VARCHAR(120),
    address         VARCHAR(250),
    credit_limit    NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (credit_limit >= 0),
    active          BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE vehicles (
    id          BIGSERIAL PRIMARY KEY,
    customer_id BIGINT      NOT NULL REFERENCES customers(id),
    plate_no    VARCHAR(15) NOT NULL UNIQUE,              -- e.g. UBA 123X
    make        VARCHAR(60),
    model       VARCHAR(60),
    year        SMALLINT CHECK (year BETWEEN 1950 AND 2100)
);

-- ---------------------------------------------------------------------
-- 5. SALES: cash and deferred
-- ---------------------------------------------------------------------
CREATE TABLE sales (
    id                  BIGSERIAL PRIMARY KEY,
    receipt_no          VARCHAR(30)  NOT NULL UNIQUE,     -- e.g. RCT-2026-000123
    customer_id         BIGINT       REFERENCES customers(id),   -- null allowed for walk-in cash sales
    sale_date           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    payment_type        VARCHAR(10)  NOT NULL CHECK (payment_type IN ('CASH', 'DEFERRED')),
    subtotal            NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (subtotal >= 0),
    discount            NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (discount >= 0),
    total               NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (total >= 0),
    amount_paid         NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (amount_paid >= 0),
    due_date            DATE,
    status              VARCHAR(12)  NOT NULL DEFAULT 'DRAFT'
                        CHECK (status IN ('DRAFT', 'COMPLETED', 'CANCELLED')),
    idempotency_token   VARCHAR(64)  UNIQUE,              -- blocks double submission
    cashier_id          BIGINT       NOT NULL REFERENCES users(id),
    notes               TEXT,
    version             BIGINT       NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT chk_sale_paid_not_above_total CHECK (amount_paid <= total),
    CONSTRAINT chk_sale_discount_not_above_subtotal CHECK (discount <= subtotal),
    CONSTRAINT chk_deferred_needs_customer_and_due_date
        CHECK (payment_type = 'CASH' OR (customer_id IS NOT NULL AND due_date IS NOT NULL))
);

CREATE TABLE sale_items (
    id                  BIGSERIAL PRIMARY KEY,
    sale_id             BIGINT       NOT NULL REFERENCES sales(id) ON DELETE CASCADE,
    product_id          BIGINT       NOT NULL REFERENCES products(id),
    quantity            INTEGER      NOT NULL CHECK (quantity > 0),
    unit_price          NUMERIC(14,2) NOT NULL CHECK (unit_price >= 0),
    unit_cost_at_sale   NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (unit_cost_at_sale >= 0),
                        -- cost snapshot, so profit stays correct if costs change later
    line_total          NUMERIC(14,2) NOT NULL CHECK (line_total >= 0)
);

-- ---------------------------------------------------------------------
-- 6. TIRE CLINIC
-- ---------------------------------------------------------------------
CREATE TABLE clinic_services (
    id              BIGSERIAL PRIMARY KEY,
    name            VARCHAR(100) NOT NULL UNIQUE,
    standard_price  NUMERIC(14,2) NOT NULL CHECK (standard_price >= 0),
    active          BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE TABLE clinic_jobs (
    id                    BIGSERIAL PRIMARY KEY,
    job_no                VARCHAR(30)  NOT NULL UNIQUE,   -- e.g. JOB-2026-000045
    customer_id           BIGINT       REFERENCES customers(id),
    vehicle_id            BIGINT       REFERENCES vehicles(id),
    mechanic_id           BIGINT       REFERENCES users(id),
    status                VARCHAR(12)  NOT NULL DEFAULT 'OPEN'
                          CHECK (status IN ('OPEN', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED')),
    problem_description   TEXT,
    total                 NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (total >= 0),
    amount_paid           NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (amount_paid >= 0),
    opened_at             TIMESTAMPTZ  NOT NULL DEFAULT now(),
    completed_at          TIMESTAMPTZ,
    created_by            BIGINT       NOT NULL REFERENCES users(id),
    version               BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT chk_job_paid_not_above_total CHECK (amount_paid <= total),
    CONSTRAINT chk_job_completed_has_date
        CHECK (status <> 'COMPLETED' OR completed_at IS NOT NULL)
);

CREATE TABLE clinic_job_items (
    id            BIGSERIAL PRIMARY KEY,
    job_id        BIGINT       NOT NULL REFERENCES clinic_jobs(id) ON DELETE CASCADE,
    item_type     VARCHAR(10)  NOT NULL CHECK (item_type IN ('SERVICE', 'PART')),
    service_id    BIGINT       REFERENCES clinic_services(id),
    product_id    BIGINT       REFERENCES products(id),
    description   VARCHAR(200) NOT NULL,
    quantity      INTEGER      NOT NULL CHECK (quantity > 0),
    unit_price    NUMERIC(14,2) NOT NULL CHECK (unit_price >= 0),
    line_total    NUMERIC(14,2) NOT NULL CHECK (line_total >= 0),
    CONSTRAINT chk_job_item_matches_type CHECK (
        (item_type = 'SERVICE' AND service_id IS NOT NULL AND product_id IS NULL) OR
        (item_type = 'PART'    AND product_id IS NOT NULL AND service_id IS NULL)
    )
);

-- ---------------------------------------------------------------------
-- 7. PAYMENTS: installments for deferred sales and clinic bills
-- ---------------------------------------------------------------------
CREATE TABLE payments (
    id             BIGSERIAL PRIMARY KEY,
    sale_id        BIGINT       REFERENCES sales(id),
    clinic_job_id  BIGINT       REFERENCES clinic_jobs(id),
    amount         NUMERIC(14,2) NOT NULL CHECK (amount > 0),
    method         VARCHAR(15)  NOT NULL CHECK (method IN ('CASH', 'MOBILE_MONEY', 'BANK')),
    reference      VARCHAR(80),                           -- mobile money or bank transaction id
    received_by    BIGINT       NOT NULL REFERENCES users(id),
    paid_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    -- a payment belongs to exactly one thing: a sale OR a clinic job
    CONSTRAINT chk_payment_single_target CHECK (
        (sale_id IS NOT NULL AND clinic_job_id IS NULL) OR
        (sale_id IS NULL AND clinic_job_id IS NOT NULL)
    )
);

-- ---------------------------------------------------------------------
-- 8. AUDIT TRAIL
-- ---------------------------------------------------------------------
CREATE TABLE audit_log (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT      REFERENCES users(id),
    username    VARCHAR(50),
    action      VARCHAR(40) NOT NULL,                     -- LOGIN, LOGIN_FAILED, PRICE_CHANGE, DELETE ...
    entity      VARCHAR(40),
    entity_id   BIGINT,
    details     JSONB,
    ip_address  VARCHAR(45),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- ---------------------------------------------------------------------
-- 9. INDEXES (search, joins, reports)
-- ---------------------------------------------------------------------
CREATE INDEX idx_products_category      ON products(category_id);
CREATE INDEX idx_products_name          ON products(lower(name));
CREATE INDEX idx_products_low_stock     ON products(quantity_on_hand, reorder_level) WHERE active;
CREATE INDEX idx_batch_supplier         ON import_batches(supplier_id);
CREATE INDEX idx_batch_date             ON import_batches(import_date);
CREATE INDEX idx_batch_items_product    ON batch_items(product_id);
CREATE INDEX idx_movements_product_date ON stock_movements(product_id, created_at);
CREATE INDEX idx_customers_name         ON customers(lower(name));
CREATE INDEX idx_customers_phone        ON customers(phone);
CREATE INDEX idx_vehicles_customer      ON vehicles(customer_id);
CREATE INDEX idx_sales_date             ON sales(sale_date);
CREATE INDEX idx_sales_customer         ON sales(customer_id);
CREATE INDEX idx_sales_status           ON sales(status);
CREATE INDEX idx_sales_open_deferred    ON sales(due_date)
    WHERE payment_type = 'DEFERRED' AND status = 'COMPLETED' AND amount_paid < total;
CREATE INDEX idx_sale_items_sale        ON sale_items(sale_id);
CREATE INDEX idx_sale_items_product     ON sale_items(product_id);
CREATE INDEX idx_jobs_status            ON clinic_jobs(status);
CREATE INDEX idx_jobs_mechanic          ON clinic_jobs(mechanic_id);
CREATE INDEX idx_job_items_job          ON clinic_job_items(job_id);
CREATE INDEX idx_payments_sale          ON payments(sale_id);
CREATE INDEX idx_payments_job           ON payments(clinic_job_id);
CREATE INDEX idx_audit_created          ON audit_log(created_at);
CREATE INDEX idx_audit_user             ON audit_log(user_id);

-- ---------------------------------------------------------------------
-- 10. REFERENCE DATA
-- ---------------------------------------------------------------------
INSERT INTO roles (name, description) VALUES
    ('ADMIN',    'Full access, user management, audit log, backups'),
    ('MANAGER',  'Dashboard, reports, pricing, imports, debt approvals'),
    ('CASHIER',  'Sales, customers and payments'),
    ('MECHANIC', 'Tire clinic jobs assigned to them');

INSERT INTO categories (name, description) VALUES
    ('Tires',            'New and used tires for all vehicle types'),
    ('Brake Parts',      'Pads, discs, calipers'),
    ('Filters',          'Oil, air, fuel and cabin filters'),
    ('Suspension',       'Shock absorbers, arms, bushes'),
    ('Engine Parts',     'Belts, gaskets, spark plugs'),
    ('Electrical',       'Batteries, alternators, lighting'),
    ('Body Parts',       'Mirrors, bumpers, lamps'),
    ('Accessories',      'Mats, covers and other accessories');

INSERT INTO clinic_services (name, standard_price) VALUES
    ('Puncture repair',   10000),
    ('Tire change',       15000),
    ('Wheel balancing',   20000),
    ('Wheel alignment',   60000),
    ('Tire inflation',     2000),
    ('Tire inspection',    5000);
