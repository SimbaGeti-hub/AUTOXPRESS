-- =====================================================================
-- V4__sample_data.sql : realistic demo data (UGX) for AutoXpress
-- Demo logins (password for every user: ChangeMe@123, change it at first login):
--   admin, manager, cashier1, cashier2, mechanic1, mechanic2
-- =====================================================================

-- USERS (BCrypt hash of ChangeMe@123)
INSERT INTO users (full_name, username, email, password_hash, role_id, must_change_password)
SELECT v.full_name, v.username, v.email, '$2a$10$KbRbnUSeCt6kCy9jJ3.uqe4gdOARC7mo9UdXmMvV6QM3n1kYAH15i',
       r.id, TRUE
  FROM (VALUES
        ('System Administrator',   'admin',     'admin@autoxpress.example',     'ADMIN'),
        ('Grace Namutebi',         'manager',   'grace@autoxpress.example',     'MANAGER'),
        ('David Okello',           'cashier1',  'david@autoxpress.example',     'CASHIER'),
        ('Sarah Nakato',           'cashier2',  'sarah@autoxpress.example',     'CASHIER'),
        ('Moses Ssemwogerere',     'mechanic1', 'moses@autoxpress.example',     'MECHANIC'),
        ('Joseph Mugisha',         'mechanic2', 'joseph@autoxpress.example',    'MECHANIC')
       ) AS v(full_name, username, email, role_name)
  JOIN roles r ON r.name = v.role_name;

-- SUPPLIERS
INSERT INTO suppliers (name, country, contact_person, phone, email, address) VALUES
    ('Pirelli Distribuzione Italia S.r.l.', 'Italy',   'Marco Bellini',   '+39 02 555 0142',  'export@pirelli-dist.example',   'Milano, Italy'),
    ('Continental Parts GmbH',              'Germany', 'Jonas Weber',     '+49 511 555 0187', 'sales@continental-parts.example','Hannover, Germany'),
    ('Yokohama Auto Exports Co.',           'Japan',   'Kenji Watanabe',  '+81 45 555 0163',  'export@yokohama-auto.example',  'Yokohama, Japan'),
    ('Guangzhou AutoParts Trading Co.',     'China',   'Li Wei',          '+86 20 555 0129',  'sales@gz-autoparts.example',    'Guangzhou, China'),
    ('Nairobi Tyre Traders Ltd',            'Kenya',   'Peter Otieno',    '+254 20 555 0175', 'orders@nairobityres.example',   'Nairobi, Kenya');

-- PRODUCTS (prices and costs are filled in when batches are received)
INSERT INTO products (sku, name, category_id, brand, condition, tire_size, reorder_level, warranty_months)
SELECT v.sku, v.name, c.id, v.brand, v.cond, v.tire_size, v.reorder_level, v.warranty
  FROM (VALUES
    ('TIR-PIR-20555R16',  'Pirelli Cinturato 205/55 R16',        'Tires',         'Pirelli',     'NEW',  '205/55 R16', 8, 12),
    ('TIR-PIR-26570R16',  'Pirelli Scorpion 265/70 R16',         'Tires',         'Pirelli',     'NEW',  '265/70 R16', 6, 12),
    ('TIR-CON-22545R17',  'Continental SportContact 225/45 R17', 'Tires',         'Continental', 'NEW',  '225/45 R17', 6, 12),
    ('TIR-YOK-19565R15U', 'Yokohama BluEarth 195/65 R15 (used)', 'Tires',         'Yokohama',    'USED', '195/65 R15', 10, 0),
    ('TIR-BRI-20560R16U', 'Bridgestone Turanza 205/60 R16 (used)','Tires',        'Bridgestone', 'USED', '205/60 R16', 10, 0),
    ('TIR-LIN-18565R14',  'Linglong Comfort 185/65 R14',         'Tires',         'Linglong',    'NEW',  '185/65 R14', 10, 6),
    ('TIR-TRI-23565R17',  'Triangle Sport 235/65 R17',           'Tires',         'Triangle',    'NEW',  '235/65 R17', 6, 6),
    ('TIR-GOO-20565R15',  'Goodyear Assurance 205/65 R15',       'Tires',         'Goodyear',    'NEW',  '205/65 R15', 8, 12),
    ('BRK-PAD-TOY-F',     'Brake pads Toyota front',             'Brake Parts',   'Akebono',     'NEW',  NULL, 10, 3),
    ('BRK-DSC-BRE-F',     'Brake disc front (pair)',             'Brake Parts',   'Brembo',      'NEW',  NULL, 6, 6),
    ('FLT-OIL-TOY',       'Oil filter Toyota',                   'Filters',       'Denso',       'NEW',  NULL, 20, 0),
    ('FLT-AIR-HON',       'Air filter Honda',                    'Filters',       'Denso',       'NEW',  NULL, 15, 0),
    ('FLT-FUE-UNI',       'Fuel filter universal',               'Filters',       'Mann',        'NEW',  NULL, 15, 0),
    ('SUS-SHK-TOY-F',     'Front shock absorber Toyota',         'Suspension',    'KYB',         'NEW',  NULL, 6, 6),
    ('ENG-SPK-BOS-4',     'Spark plug set of 4',                 'Engine Parts',  'Bosch',       'NEW',  NULL, 10, 3),
    ('ENG-BLT-TIM',       'Timing belt kit',                     'Engine Parts',  'Gates',       'NEW',  NULL, 6, 6),
    ('ELE-BAT-70AH',      'Car battery 70Ah',                    'Electrical',    'Exide',       'NEW',  NULL, 6, 12),
    ('ELE-HLP-H4',        'Headlamp bulb H4',                    'Electrical',    'Philips',     'NEW',  NULL, 30, 0),
    ('ACC-MAT-UNI',       'Universal car mats set',              'Accessories',   'Generic',     'NEW',  NULL, 8, 0),
    ('BDY-MIR-SIDE',      'Side mirror universal',               'Body Parts',    'Generic',     'NEW',  NULL, 6, 0)
  ) AS v(sku, name, category, brand, cond, tire_size, reorder_level, warranty)
  JOIN categories c ON c.name = v.category;

-- CUSTOMERS
INSERT INTO customers (customer_type, name, contact_person, phone, address, credit_limit) VALUES
    ('INDIVIDUAL',   'Ibrahim Kato',                   NULL,                 '0772 100 201', 'Kisenyi, Kampala',     500000),
    ('INDIVIDUAL',   'Florence Nabirye',               NULL,                 '0701 330 118', 'Nakawa, Kampala',           0),
    ('INDIVIDUAL',   'Peter Ssekandi',                 NULL,                 '0783 450 922', 'Ntinda, Kampala',     1000000),
    ('ORGANIZATION', 'Wandegeya Taxi Owners Association','Robert Lutaaya',   '0414 530 771', 'Wandegeya, Kampala',  5000000),
    ('ORGANIZATION', 'Bukoto Freight Services Ltd',    'Agnes Tendo',        '0392 880 145', 'Bukoto, Kampala',     8000000),
    ('ORGANIZATION', 'Nsambya Coaches Ltd',            'Henry Wamala',       '0414 267 903', 'Nsambya, Kampala',    6000000),
    ('ORGANIZATION', 'Kisenyi Boda Stage SACCO',       'Yusuf Mugerwa',      '0759 214 660', 'Kisenyi, Kampala',    2000000),
    ('ORGANIZATION', 'Namuwongo Car Hire',             'Brenda Akello',      '0780 391 275', 'Namuwongo, Kampala',  3000000);

INSERT INTO vehicles (customer_id, plate_no, make, model, year)
SELECT c.id, v.plate, v.make, v.model, v.yr
  FROM (VALUES
    ('Ibrahim Kato',                    'UBF 482K', 'Toyota', 'Premio', 2008),
    ('Peter Ssekandi',                  'UAZ 915M', 'Honda',  'Fit',    2012),
    ('Wandegeya Taxi Owners Association','UBL 207C','Toyota', 'Hiace',  2015),
    ('Bukoto Freight Services Ltd',     'UBA 631H', 'Isuzu',  'FSR',    2016),
    ('Nsambya Coaches Ltd',             'UBK 774R', 'Toyota', 'Coaster',2014),
    ('Namuwongo Car Hire',              'UBG 312T', 'Toyota', 'Noah',   2013)
  ) AS v(cust, plate, make, model, yr)
  JOIN customers c ON c.name = v.cust;

-- Helpers that live only for this script
CREATE FUNCTION pg_temp.pid(p_sku TEXT) RETURNS BIGINT LANGUAGE sql AS
$f$ SELECT id FROM products WHERE sku = p_sku $f$;

CREATE FUNCTION pg_temp.li(p_sku TEXT, p_qty INTEGER) RETURNS JSONB LANGUAGE sql AS
$f$ SELECT jsonb_build_object('product_id', pg_temp.pid(p_sku), 'quantity', p_qty) $f$;

CREATE FUNCTION pg_temp.cid(p_name TEXT) RETURNS BIGINT LANGUAGE sql AS
$f$ SELECT id FROM customers WHERE name = p_name $f$;

CREATE FUNCTION pg_temp.uid(p_username TEXT) RETURNS BIGINT LANGUAGE sql AS
$f$ SELECT id FROM users WHERE username = p_username $f$;

-- IMPORT BATCHES (landed cost and stock are calculated by receive_batch)
DO $$
DECLARE
    v_admin BIGINT := pg_temp.uid('admin');
    v_b     BIGINT;
BEGIN
    -- Italy: Pirelli tires
    INSERT INTO import_batches (supplier_id, country_of_origin, import_date, invoice_no, freight_cost, customs_cost, other_costs, created_by)
    VALUES ((SELECT id FROM suppliers WHERE country = 'Italy'), 'Italy', CURRENT_DATE - 40, 'PIR-INV-88213', 1800000, 2600000, 300000, v_admin)
    RETURNING id INTO v_b;
    INSERT INTO batch_items (batch_id, product_id, quantity, unit_cost, resale_price, dot_code) VALUES
        (v_b, pg_temp.pid('TIR-PIR-20555R16'), 40, 185000, 330000, '1224'),
        (v_b, pg_temp.pid('TIR-PIR-26570R16'), 20, 290000, 480000, '1124');
    PERFORM receive_batch(v_b, v_admin);

    -- Germany: Continental tires, discs, spark plugs
    INSERT INTO import_batches (supplier_id, country_of_origin, import_date, invoice_no, freight_cost, customs_cost, other_costs, created_by)
    VALUES ((SELECT id FROM suppliers WHERE country = 'Germany'), 'Germany', CURRENT_DATE - 34, 'CON-INV-55120', 1200000, 1900000, 200000, v_admin)
    RETURNING id INTO v_b;
    INSERT INTO batch_items (batch_id, product_id, quantity, unit_cost, resale_price, dot_code) VALUES
        (v_b, pg_temp.pid('TIR-CON-22545R17'), 24, 240000, 420000, '2024'),
        (v_b, pg_temp.pid('BRK-DSC-BRE-F'),    30,  95000, 175000, NULL),
        (v_b, pg_temp.pid('ENG-SPK-BOS-4'),    60,  28000,  55000, NULL);
    PERFORM receive_batch(v_b, v_admin);

    -- Japan: used tires and spare parts
    INSERT INTO import_batches (supplier_id, country_of_origin, import_date, invoice_no, freight_cost, customs_cost, other_costs, created_by)
    VALUES ((SELECT id FROM suppliers WHERE country = 'Japan'), 'Japan', CURRENT_DATE - 28, 'YOK-INV-30977', 2200000, 3000000, 400000, v_admin)
    RETURNING id INTO v_b;
    INSERT INTO batch_items (batch_id, product_id, quantity, unit_cost, resale_price, dot_code) VALUES
        (v_b, pg_temp.pid('TIR-YOK-19565R15U'), 80,  55000, 110000, '3219'),
        (v_b, pg_temp.pid('TIR-BRI-20560R16U'), 60,  62000, 120000, '1520'),
        (v_b, pg_temp.pid('BRK-PAD-TOY-F'),     80,  42000,  85000, NULL),
        (v_b, pg_temp.pid('SUS-SHK-TOY-F'),     30, 110000, 210000, NULL),
        (v_b, pg_temp.pid('FLT-OIL-TOY'),      150,   6500,  15000, NULL),
        (v_b, pg_temp.pid('FLT-AIR-HON'),      100,   9000,  20000, NULL);
    PERFORM receive_batch(v_b, v_admin);

    -- China: new budget tires and parts
    INSERT INTO import_batches (supplier_id, country_of_origin, import_date, invoice_no, freight_cost, customs_cost, other_costs, created_by)
    VALUES ((SELECT id FROM suppliers WHERE country = 'China'), 'China', CURRENT_DATE - 21, 'GZ-INV-71046', 3000000, 3600000, 500000, v_admin)
    RETURNING id INTO v_b;
    INSERT INTO batch_items (batch_id, product_id, quantity, unit_cost, resale_price, dot_code) VALUES
        (v_b, pg_temp.pid('TIR-LIN-18565R14'), 100,  95000, 165000, '4524'),
        (v_b, pg_temp.pid('TIR-TRI-23565R17'),  40, 160000, 270000, '4224'),
        (v_b, pg_temp.pid('ELE-BAT-70AH'),      50, 150000, 250000, NULL),
        (v_b, pg_temp.pid('ELE-HLP-H4'),       200,   4000,   9000, NULL),
        (v_b, pg_temp.pid('ACC-MAT-UNI'),       60,  22000,  45000, NULL),
        (v_b, pg_temp.pid('BDY-MIR-SIDE'),      40,  35000,  70000, NULL),
        (v_b, pg_temp.pid('ENG-BLT-TIM'),       40,  70000, 130000, NULL),
        (v_b, pg_temp.pid('FLT-FUE-UNI'),      100,   5000,  12000, NULL);
    PERFORM receive_batch(v_b, v_admin);

    -- Kenya: Goodyear tires
    INSERT INTO import_batches (supplier_id, country_of_origin, import_date, invoice_no, freight_cost, customs_cost, other_costs, created_by)
    VALUES ((SELECT id FROM suppliers WHERE country = 'Kenya'), 'Kenya', CURRENT_DATE - 15, 'NTT-INV-2290', 600000, 450000, 100000, v_admin)
    RETURNING id INTO v_b;
    INSERT INTO batch_items (batch_id, product_id, quantity, unit_cost, resale_price, dot_code) VALUES
        (v_b, pg_temp.pid('TIR-GOO-20565R15'), 36, 175000, 270000, '3824');
    PERFORM receive_batch(v_b, v_admin);

    -- Germany: a batch still being captured (DRAFT, not yet in stock)
    INSERT INTO import_batches (supplier_id, country_of_origin, import_date, invoice_no, freight_cost, customs_cost, other_costs, created_by)
    VALUES ((SELECT id FROM suppliers WHERE country = 'Germany'), 'Germany', CURRENT_DATE, 'CON-INV-55987', 900000, 1300000, 150000, v_admin)
    RETURNING id INTO v_b;
    INSERT INTO batch_items (batch_id, product_id, quantity, unit_cost, resale_price, dot_code) VALUES
        (v_b, pg_temp.pid('TIR-CON-22545R17'), 12, 245000, 425000, '4824');
END $$;

-- SALES (created through process_sale, then dated into the past)
DO $$
DECLARE
    v_c1 BIGINT := pg_temp.uid('cashier1');
    v_c2 BIGINT := pg_temp.uid('cashier2');
    v_s  BIGINT;
BEGIN
    -- cash sales
    v_s := process_sale(NULL, 'CASH', NULL, 0, v_c1, NULL,
           jsonb_build_array(pg_temp.li('TIR-LIN-18565R14', 4)));
    UPDATE sales SET sale_date = now() - interval '9 days' WHERE id = v_s;

    v_s := process_sale(NULL, 'CASH', NULL, 0, v_c2, NULL,
           jsonb_build_array(pg_temp.li('FLT-OIL-TOY', 2), pg_temp.li('FLT-AIR-HON', 1), pg_temp.li('ENG-SPK-BOS-4', 1)));
    UPDATE sales SET sale_date = now() - interval '8 days' WHERE id = v_s;

    v_s := process_sale(pg_temp.cid('Ibrahim Kato'), 'CASH', NULL, 20000, v_c1, NULL,
           jsonb_build_array(pg_temp.li('TIR-PIR-20555R16', 4)), 'MOBILE_MONEY');
    UPDATE sales SET sale_date = now() - interval '6 days' WHERE id = v_s;

    v_s := process_sale(NULL, 'CASH', NULL, 0, v_c2, NULL,
           jsonb_build_array(pg_temp.li('TIR-YOK-19565R15U', 2)));
    UPDATE sales SET sale_date = now() - interval '5 days' WHERE id = v_s;

    v_s := process_sale(pg_temp.cid('Florence Nabirye'), 'CASH', NULL, 0, v_c1, NULL,
           jsonb_build_array(pg_temp.li('ELE-BAT-70AH', 1), pg_temp.li('ELE-HLP-H4', 2)));
    UPDATE sales SET sale_date = now() - interval '3 days' WHERE id = v_s;

    v_s := process_sale(NULL, 'CASH', NULL, 0, v_c2, NULL,
           jsonb_build_array(pg_temp.li('BRK-PAD-TOY-F', 2), pg_temp.li('SUS-SHK-TOY-F', 2)));
    UPDATE sales SET sale_date = now() - interval '2 days' WHERE id = v_s;

    v_s := process_sale(NULL, 'CASH', NULL, 0, v_c1, NULL,
           jsonb_build_array(pg_temp.li('TIR-BRI-20560R16U', 4)));

    -- a sale that is cancelled again (stock returns)
    v_s := process_sale(NULL, 'CASH', NULL, 0, v_c2, NULL,
           jsonb_build_array(pg_temp.li('ELE-HLP-H4', 2)));
    PERFORM cancel_sale(v_s, pg_temp.uid('manager'), 'Customer changed mind');

    -- deferred sales with different ages (to show the aging report)
    v_s := process_sale(pg_temp.cid('Wandegeya Taxi Owners Association'), 'DEFERRED', CURRENT_DATE + 30, 0, v_c1, NULL,
           jsonb_build_array(pg_temp.li('TIR-YOK-19565R15U', 12), pg_temp.li('BRK-PAD-TOY-F', 6)),
           'MOBILE_MONEY', 500000);
    UPDATE sales SET sale_date = now() - interval '75 days', due_date = CURRENT_DATE - 45 WHERE id = v_s;

    v_s := process_sale(pg_temp.cid('Bukoto Freight Services Ltd'), 'DEFERRED', CURRENT_DATE + 30, 0, v_c2, NULL,
           jsonb_build_array(pg_temp.li('TIR-TRI-23565R17', 6)));
    UPDATE sales SET sale_date = now() - interval '50 days', due_date = CURRENT_DATE - 20 WHERE id = v_s;

    v_s := process_sale(pg_temp.cid('Nsambya Coaches Ltd'), 'DEFERRED', CURRENT_DATE + 30, 0, v_c1, NULL,
           jsonb_build_array(pg_temp.li('TIR-PIR-26570R16', 8)), 'BANK', 1000000);
    UPDATE sales SET sale_date = now() - interval '100 days', due_date = CURRENT_DATE - 70 WHERE id = v_s;

    v_s := process_sale(pg_temp.cid('Kisenyi Boda Stage SACCO'), 'DEFERRED', CURRENT_DATE + 20, 0, v_c2, NULL,
           jsonb_build_array(pg_temp.li('TIR-LIN-18565R14', 6)), 'CASH', 200000);
    UPDATE sales SET sale_date = now() - interval '10 days' WHERE id = v_s;

    v_s := process_sale(pg_temp.cid('Namuwongo Car Hire'), 'DEFERRED', CURRENT_DATE + 26, 0, v_c1, NULL,
           jsonb_build_array(pg_temp.li('TIR-GOO-20565R15', 4), pg_temp.li('ACC-MAT-UNI', 4)), 'MOBILE_MONEY', 300000);
    UPDATE sales SET sale_date = now() - interval '4 days' WHERE id = v_s;

    v_s := process_sale(pg_temp.cid('Bukoto Freight Services Ltd'), 'DEFERRED', CURRENT_DATE + 27, 0, v_c2, NULL,
           jsonb_build_array(pg_temp.li('TIR-CON-22545R17', 4)));
    UPDATE sales SET sale_date = now() - interval '3 days' WHERE id = v_s;

    -- stock count: damaged mirrors written off (leaves the item below its reorder level)
    PERFORM adjust_stock(pg_temp.pid('BDY-MIR-SIDE'), -36, 'Stock count: damaged mirrors written off', pg_temp.uid('manager'));
END $$;

-- TIRE CLINIC
DO $$
DECLARE
    v_c1 BIGINT := pg_temp.uid('cashier1');
    v_m1 BIGINT := pg_temp.uid('mechanic1');
    v_m2 BIGINT := pg_temp.uid('mechanic2');
    v_j  BIGINT;
BEGIN
    -- completed and fully paid
    INSERT INTO clinic_jobs (customer_id, vehicle_id, mechanic_id, status, problem_description, created_by)
    VALUES (pg_temp.cid('Ibrahim Kato'), (SELECT id FROM vehicles WHERE plate_no = 'UBF 482K'), v_m1,
            'IN_PROGRESS', 'Four tires replaced and balanced', v_c1)
    RETURNING id INTO v_j;
    INSERT INTO clinic_job_items (job_id, item_type, service_id, description, quantity, unit_price)
    SELECT v_j, 'SERVICE', id, name, 4, standard_price FROM clinic_services WHERE name IN ('Tire change', 'Wheel balancing');
    UPDATE clinic_jobs SET status = 'COMPLETED' WHERE id = v_j;
    PERFORM record_clinic_payment(v_j, 140000, 'CASH', NULL, v_c1);
    UPDATE clinic_jobs SET opened_at = now() - interval '7 days', completed_at = now() - interval '7 days' WHERE id = v_j;

    -- completed with a part used, partly paid
    INSERT INTO clinic_jobs (customer_id, vehicle_id, mechanic_id, status, problem_description, created_by)
    VALUES (pg_temp.cid('Wandegeya Taxi Owners Association'), (SELECT id FROM vehicles WHERE plate_no = 'UBL 207C'), v_m2,
            'IN_PROGRESS', 'Alignment and headlamp bulb replacement', v_c1)
    RETURNING id INTO v_j;
    INSERT INTO clinic_job_items (job_id, item_type, service_id, description, quantity, unit_price)
    SELECT v_j, 'SERVICE', id, name, 1, standard_price FROM clinic_services WHERE name = 'Wheel alignment';
    INSERT INTO clinic_job_items (job_id, item_type, product_id, description, quantity, unit_price)
    VALUES (v_j, 'PART', pg_temp.pid('ELE-HLP-H4'), 'Headlamp bulb H4', 2, 9000);
    UPDATE clinic_jobs SET status = 'COMPLETED' WHERE id = v_j;
    PERFORM record_clinic_payment(v_j, 40000, 'MOBILE_MONEY', 'MM-558201', v_c1);
    UPDATE clinic_jobs SET opened_at = now() - interval '2 days', completed_at = now() - interval '2 days' WHERE id = v_j;

    -- still in progress
    INSERT INTO clinic_jobs (customer_id, vehicle_id, mechanic_id, status, problem_description, created_by)
    VALUES (pg_temp.cid('Peter Ssekandi'), (SELECT id FROM vehicles WHERE plate_no = 'UAZ 915M'), v_m1,
            'IN_PROGRESS', 'Slow puncture on rear left tire', v_c1)
    RETURNING id INTO v_j;
    INSERT INTO clinic_job_items (job_id, item_type, service_id, description, quantity, unit_price)
    SELECT v_j, 'SERVICE', id, name, 1, standard_price FROM clinic_services WHERE name = 'Puncture repair';
END $$;
