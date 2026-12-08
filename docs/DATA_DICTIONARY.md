# AutoXpress data dictionary

Generated from the PostgreSQL schema (Flyway scripts V1 to V4). Money columns are NUMERIC(14,2) in Uganda shillings (UGX).
Key column: PK primary key, FK foreign key, UQ unique.

## What each table is for

| Table | Purpose |
|---|---|
| roles, users | Staff accounts, their role (ADMIN, MANAGER, CASHIER, MECHANIC), password hash, lockout state |
| suppliers | Companies tires and parts are imported from |
| categories, products | What the shop sells, with stock on hand, average cost, selling price and reorder level |
| import_batches, batch_items | Each shipment with freight, customs and other costs; items carry unit cost, landed cost and selling price |
| stock_movements | Every change in stock (import, sale, clinic use, adjustment, return). Rows cannot be edited or deleted |
| customers, vehicles | Individuals and organizations with credit limits, and their vehicles |
| sales, sale_items | Cash and deferred sales; each item keeps the cost at the time of sale so profit stays correct |
| clinic_services, clinic_jobs, clinic_job_items | Tire clinic price list, jobs, and the services and parts on each job |
| payments | Installments for deferred sales and clinic jobs. Rows cannot be edited or deleted |
| audit_log | Who did what, when and from which address |

## Columns

### audit_log

| Column | Type | Required | Key | Default |
|---|---|---|---|---|
| id | bigint | Yes | PK | nextval('audit_log_id_seq'::regclass) |
| user_id | bigint | No | FK |  |
| username | character varying(50) | No |  |  |
| action | character varying(40) | Yes |  |  |
| entity | character varying(40) | No |  |  |
| entity_id | bigint | No |  |  |
| details | jsonb | No |  |  |
| ip_address | character varying(45) | No |  |  |
| created_at | timestamp with time zone | Yes |  | now() |

### batch_items

| Column | Type | Required | Key | Default |
|---|---|---|---|---|
| id | bigint | Yes | PK | nextval('batch_items_id_seq'::regclass) |
| batch_id | bigint | Yes | FK, UQ |  |
| product_id | bigint | Yes | FK, UQ |  |
| quantity | integer | Yes |  |  |
| unit_cost | numeric(14,2) | Yes |  |  |
| landed_unit_cost | numeric(14,2) | Yes |  | 0 |
| resale_price | numeric(14,2) | Yes |  |  |
| dot_code | character varying(10) | No |  |  |

### categories

| Column | Type | Required | Key | Default |
|---|---|---|---|---|
| id | smallint | Yes | PK | nextval('categories_id_seq'::regclass) |
| name | character varying(80) | Yes | UQ |  |
| description | character varying(200) | No |  |  |

### clinic_job_items

| Column | Type | Required | Key | Default |
|---|---|---|---|---|
| id | bigint | Yes | PK | nextval('clinic_job_items_id_seq'::regclass) |
| job_id | bigint | Yes | FK |  |
| item_type | character varying(10) | Yes |  |  |
| service_id | bigint | No | FK |  |
| product_id | bigint | No | FK |  |
| description | character varying(200) | Yes |  |  |
| quantity | integer | Yes |  |  |
| unit_price | numeric(14,2) | Yes |  |  |
| line_total | numeric(14,2) | Yes |  |  |

### clinic_jobs

| Column | Type | Required | Key | Default |
|---|---|---|---|---|
| id | bigint | Yes | PK | nextval('clinic_jobs_id_seq'::regclass) |
| job_no | character varying(30) | Yes | UQ | next_job_no() |
| customer_id | bigint | No | FK |  |
| vehicle_id | bigint | No | FK |  |
| mechanic_id | bigint | No | FK |  |
| status | character varying(12) | Yes |  | 'OPEN'::character varying |
| problem_description | text | No |  |  |
| total | numeric(14,2) | Yes |  | 0 |
| amount_paid | numeric(14,2) | Yes |  | 0 |
| opened_at | timestamp with time zone | Yes |  | now() |
| completed_at | timestamp with time zone | No |  |  |
| created_by | bigint | Yes | FK |  |
| version | bigint | Yes |  | 0 |

### clinic_services

| Column | Type | Required | Key | Default |
|---|---|---|---|---|
| id | bigint | Yes | PK | nextval('clinic_services_id_seq'::regclass) |
| name | character varying(100) | Yes | UQ |  |
| standard_price | numeric(14,2) | Yes |  |  |
| active | boolean | Yes |  | true |

### customers

| Column | Type | Required | Key | Default |
|---|---|---|---|---|
| id | bigint | Yes | PK | nextval('customers_id_seq'::regclass) |
| customer_type | character varying(15) | Yes |  | 'INDIVIDUAL'::character varying |
| name | character varying(150) | Yes |  |  |
| contact_person | character varying(120) | No |  |  |
| phone | character varying(30) | Yes |  |  |
| email | character varying(120) | No |  |  |
| address | character varying(250) | No |  |  |
| credit_limit | numeric(14,2) | Yes |  | 0 |
| active | boolean | Yes |  | true |
| created_at | timestamp with time zone | Yes |  | now() |

### import_batches

| Column | Type | Required | Key | Default |
|---|---|---|---|---|
| id | bigint | Yes | PK | nextval('import_batches_id_seq'::regclass) |
| batch_no | character varying(30) | Yes | UQ | next_batch_no() |
| supplier_id | bigint | Yes | FK |  |
| country_of_origin | character varying(60) | Yes |  |  |
| import_date | date | Yes |  | CURRENT_DATE |
| invoice_no | character varying(60) | No |  |  |
| freight_cost | numeric(14,2) | Yes |  | 0 |
| customs_cost | numeric(14,2) | Yes |  | 0 |
| other_costs | numeric(14,2) | Yes |  | 0 |
| notes | text | No |  |  |
| created_by | bigint | Yes | FK |  |
| created_at | timestamp with time zone | Yes |  | now() |
| status | character varying(10) | Yes |  | 'DRAFT'::character varying |
| received_at | timestamp with time zone | No |  |  |

### payments

| Column | Type | Required | Key | Default |
|---|---|---|---|---|
| id | bigint | Yes | PK | nextval('payments_id_seq'::regclass) |
| sale_id | bigint | No | FK |  |
| clinic_job_id | bigint | No | FK |  |
| amount | numeric(14,2) | Yes |  |  |
| method | character varying(15) | Yes |  |  |
| reference | character varying(80) | No |  |  |
| received_by | bigint | Yes | FK |  |
| paid_at | timestamp with time zone | Yes |  | now() |

### products

| Column | Type | Required | Key | Default |
|---|---|---|---|---|
| id | bigint | Yes | PK | nextval('products_id_seq'::regclass) |
| sku | character varying(40) | Yes | UQ |  |
| name | character varying(150) | Yes |  |  |
| category_id | smallint | Yes | FK |  |
| brand | character varying(80) | No |  |  |
| condition | character varying(10) | Yes |  | 'NEW'::character varying |
| tire_size | character varying(20) | No |  |  |
| specs | text | No |  |  |
| image_path | character varying(250) | No |  |  |
| quantity_on_hand | integer | Yes |  | 0 |
| reorder_level | integer | Yes |  | 5 |
| average_cost | numeric(14,2) | Yes |  | 0 |
| resale_price | numeric(14,2) | Yes |  | 0 |
| warranty_months | smallint | Yes |  | 0 |
| active | boolean | Yes |  | true |
| version | bigint | Yes |  | 0 |
| created_at | timestamp with time zone | Yes |  | now() |
| updated_at | timestamp with time zone | Yes |  | now() |

### roles

| Column | Type | Required | Key | Default |
|---|---|---|---|---|
| id | smallint | Yes | PK | nextval('roles_id_seq'::regclass) |
| name | character varying(30) | Yes | UQ |  |
| description | character varying(200) | No |  |  |

### sale_items

| Column | Type | Required | Key | Default |
|---|---|---|---|---|
| id | bigint | Yes | PK | nextval('sale_items_id_seq'::regclass) |
| sale_id | bigint | Yes | FK |  |
| product_id | bigint | Yes | FK |  |
| quantity | integer | Yes |  |  |
| unit_price | numeric(14,2) | Yes |  |  |
| unit_cost_at_sale | numeric(14,2) | Yes |  | 0 |
| line_total | numeric(14,2) | Yes |  |  |

### sales

| Column | Type | Required | Key | Default |
|---|---|---|---|---|
| id | bigint | Yes | PK | nextval('sales_id_seq'::regclass) |
| receipt_no | character varying(30) | Yes | UQ | next_receipt_no() |
| customer_id | bigint | No | FK |  |
| sale_date | timestamp with time zone | Yes |  | now() |
| payment_type | character varying(10) | Yes |  |  |
| subtotal | numeric(14,2) | Yes |  | 0 |
| discount | numeric(14,2) | Yes |  | 0 |
| total | numeric(14,2) | Yes |  | 0 |
| amount_paid | numeric(14,2) | Yes |  | 0 |
| due_date | date | No |  |  |
| status | character varying(12) | Yes |  | 'DRAFT'::character varying |
| idempotency_token | character varying(64) | No | UQ |  |
| cashier_id | bigint | Yes | FK |  |
| notes | text | No |  |  |
| version | bigint | Yes |  | 0 |
| created_at | timestamp with time zone | Yes |  | now() |

### stock_movements

| Column | Type | Required | Key | Default |
|---|---|---|---|---|
| id | bigint | Yes | PK | nextval('stock_movements_id_seq'::regclass) |
| product_id | bigint | Yes | FK |  |
| movement_type | character varying(20) | Yes |  |  |
| quantity | integer | Yes |  |  |
| reference_type | character varying(20) | No |  |  |
| reference_id | bigint | No |  |  |
| note | character varying(250) | No |  |  |
| created_by | bigint | No | FK |  |
| created_at | timestamp with time zone | Yes |  | now() |

### suppliers

| Column | Type | Required | Key | Default |
|---|---|---|---|---|
| id | bigint | Yes | PK | nextval('suppliers_id_seq'::regclass) |
| name | character varying(150) | Yes | UQ |  |
| country | character varying(60) | Yes |  |  |
| contact_person | character varying(120) | No |  |  |
| phone | character varying(30) | No |  |  |
| email | character varying(120) | No |  |  |
| address | character varying(250) | No |  |  |
| active | boolean | Yes |  | true |
| created_at | timestamp with time zone | Yes |  | now() |

### users

| Column | Type | Required | Key | Default |
|---|---|---|---|---|
| id | bigint | Yes | PK | nextval('users_id_seq'::regclass) |
| full_name | character varying(120) | Yes |  |  |
| username | character varying(50) | Yes | UQ |  |
| email | character varying(120) | No | UQ |  |
| password_hash | character varying(100) | Yes |  |  |
| role_id | smallint | Yes | FK |  |
| active | boolean | Yes |  | true |
| must_change_password | boolean | Yes |  | true |
| failed_attempts | smallint | Yes |  | 0 |
| locked_until | timestamp with time zone | No |  |  |
| last_login_at | timestamp with time zone | No |  |  |
| created_at | timestamp with time zone | Yes |  | now() |

### vehicles

| Column | Type | Required | Key | Default |
|---|---|---|---|---|
| id | bigint | Yes | PK | nextval('vehicles_id_seq'::regclass) |
| customer_id | bigint | Yes | FK |  |
| plate_no | character varying(15) | Yes | UQ |  |
| make | character varying(60) | No |  |  |
| model | character varying(60) | No |  |  |
| year | smallint | No |  |  |

## Reports (database views)

| View | What it shows |
|---|---|
| v_stock_status | Stock position of every active product with value and status (OK, LOW, OUT_OF_STOCK) |
| v_low_stock | Products to reorder with a suggested order quantity |
| v_open_sales_aging | Every unpaid deferred sale with its age group |
| v_debtors | One row per customer who owes money |
| v_sale_profit, v_daily_sales | Revenue, cost and profit per sale and per day |
| v_profit_by_product, v_top_products | Gross profit per product, ranked with window functions |
| v_batch_summary, v_imports_by_country | Landed cost and expected profit per batch and per country of origin |
| v_clinic_daily | Tire clinic income per day |

## Business rules enforced inside the database

| Rule | How it is enforced |
|---|---|
| Stock can never go below zero, and two cashiers cannot sell the last tire together | Trigger on stock_movements locks the product row and raises error AX001 |
| Stock changes only through stock_movements | Trigger updates products.quantity_on_hand; stock_movements rows cannot be changed |
| Credit sales cannot exceed the customer's credit limit | process_sale() checks the limit under a customer row lock and raises AX002 |
| A payment cannot exceed the balance | Trigger on payments raises AX003 |
| A received batch, a completed job or a recorded payment cannot be altered | Triggers raise AX004 or AX005 |
| Freight, customs and other costs are shared by value to give each unit its landed cost | calculate_batch_cost() |
| Average cost is weighted across old stock and each new batch | receive_batch() |
| The same sale form submitted twice creates one sale | Unique idempotency token in process_sale() |
| Receipt, batch and job numbers are generated automatically | Sequences with next_receipt_no(), next_batch_no(), next_job_no() |
| Every resale price change is logged | Trigger on products writes to audit_log |

Error codes: AX001 not enough stock, AX002 credit limit exceeded, AX003 payment problem, AX004 record locked or wrong state, AX005 operation not allowed, AX006 invalid input.
