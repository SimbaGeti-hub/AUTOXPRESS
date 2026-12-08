# AutoXpress entity relationship diagram

Open this file on GitHub and the diagram is drawn automatically. Crow's foot notation: one to many is `||--o{`.
For a picture to paste into the report, open DBeaver, connect to the database, right click the schema `public`, and choose View Diagram.

```mermaid
erDiagram
    roles ||--o{ users : "has"
    users ||--o{ import_batches : "captures"
    suppliers ||--o{ import_batches : "supplies"
    import_batches ||--o{ batch_items : "contains"
    products ||--o{ batch_items : "imported as"
    categories ||--o{ products : "groups"
    products ||--o{ stock_movements : "changes by"
    users ||--o{ stock_movements : "records"
    customers ||--o{ vehicles : "owns"
    customers ||--o{ sales : "buys"
    users ||--o{ sales : "serves as cashier"
    sales ||--o{ sale_items : "contains"
    products ||--o{ sale_items : "sold as"
    customers ||--o{ clinic_jobs : "requests"
    vehicles ||--o{ clinic_jobs : "is serviced in"
    users ||--o{ clinic_jobs : "works as mechanic"
    clinic_jobs ||--o{ clinic_job_items : "contains"
    clinic_services ||--o{ clinic_job_items : "priced as"
    products ||--o{ clinic_job_items : "used as part"
    sales ||--o{ payments : "paid by"
    clinic_jobs ||--o{ payments : "paid by"
    users ||--o{ payments : "receives"
    users ||--o{ audit_log : "appears in"

    roles {
        smallint id PK
        varchar name UK
    }
    users {
        bigint id PK
        varchar username UK
        varchar password_hash
        smallint role_id FK
        boolean active
        smallint failed_attempts
        timestamptz locked_until
    }
    suppliers {
        bigint id PK
        varchar name UK
        varchar country
    }
    categories {
        smallint id PK
        varchar name UK
    }
    products {
        bigint id PK
        varchar sku UK
        varchar name
        smallint category_id FK
        int quantity_on_hand
        int reorder_level
        numeric average_cost
        numeric resale_price
        bigint version
    }
    import_batches {
        bigint id PK
        varchar batch_no UK
        bigint supplier_id FK
        numeric freight_cost
        numeric customs_cost
        numeric other_costs
        varchar status
    }
    batch_items {
        bigint id PK
        bigint batch_id FK
        bigint product_id FK
        int quantity
        numeric unit_cost
        numeric landed_unit_cost
        numeric resale_price
    }
    stock_movements {
        bigint id PK
        bigint product_id FK
        varchar movement_type
        int quantity
        varchar reference_type
    }
    customers {
        bigint id PK
        varchar name
        varchar phone
        numeric credit_limit
    }
    vehicles {
        bigint id PK
        bigint customer_id FK
        varchar plate_no UK
    }
    sales {
        bigint id PK
        varchar receipt_no UK
        bigint customer_id FK
        varchar payment_type
        numeric total
        numeric amount_paid
        date due_date
        varchar idempotency_token UK
        bigint cashier_id FK
    }
    sale_items {
        bigint id PK
        bigint sale_id FK
        bigint product_id FK
        int quantity
        numeric unit_price
        numeric unit_cost_at_sale
    }
    clinic_services {
        bigint id PK
        varchar name UK
        numeric standard_price
    }
    clinic_jobs {
        bigint id PK
        varchar job_no UK
        bigint customer_id FK
        bigint vehicle_id FK
        bigint mechanic_id FK
        varchar status
        numeric total
        numeric amount_paid
    }
    clinic_job_items {
        bigint id PK
        bigint job_id FK
        varchar item_type
        bigint service_id FK
        bigint product_id FK
        int quantity
        numeric unit_price
    }
    payments {
        bigint id PK
        bigint sale_id FK
        bigint clinic_job_id FK
        numeric amount
        varchar method
        bigint received_by FK
    }
    audit_log {
        bigint id PK
        bigint user_id FK
        varchar action
        varchar entity
        jsonb details
    }
```

## Notes for the defence

- A payment belongs to exactly one thing, a sale or a clinic job. A check constraint enforces it.
- A clinic job item is either a service or a part. A check constraint enforces that exactly one of service_id or product_id is filled.
- products.version supports optimistic locking, so two people editing the same product cannot overwrite each other silently.
- sale_items.unit_cost_at_sale keeps the cost at the time of sale, so profit reports stay correct when costs change later.
