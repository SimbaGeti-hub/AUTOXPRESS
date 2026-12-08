# AutoXpress design

## 1. Architecture

The system is a server-rendered web application with the business rules close to the data.

```mermaid
flowchart LR
    B[Browser: Bootstrap and Thymeleaf pages] --> F[Spring Security: login, roles, CSRF]
    F --> C[Controllers: Spring MVC]
    C --> S[Services: business logic and audit]
    S --> R[Repositories and JdbcTemplate]
    R --> P[(PostgreSQL: tables, triggers, functions, views)]
    S --> X[Excel and PDF generators]
```

| Layer | Responsibility |
|---|---|
| Pages (Thymeleaf) | Show data, validation messages, notices. A shared layout provides the sidebar, top bar and toasts |
| Controllers | Receive requests, validate forms, call services, redirect after success (post, redirect, get) |
| Services | Business operations, translating database rule errors into friendly messages, writing the audit log |
| Repositories and JdbcTemplate | JPA repositories for master data. Plain SQL for reports, sales and clinic operations that call database functions |
| PostgreSQL | Tables with constraints and indexes, triggers and functions for the money and stock rules, views for reports |

### Why the rules are in the database

Stock, credit and payment rules are enforced by triggers and functions (`process_sale`, `receive_batch`, payment and stock triggers). Whatever screen, script or future application writes to the database, the rules still hold. The application only collects input and shows the database's messages (error codes AX001 to AX006).

## 2. How a sale works

```mermaid
sequenceDiagram
    participant U as Cashier
    participant C as SaleController
    participant S as SaleService
    participant D as PostgreSQL
    U->>C: POST /sales with cart and one-time token
    C->>S: create(form, user)
    S->>D: SELECT process_sale(...)
    D->>D: lock products, check stock and credit limit
    D->>D: insert sale, items, stock movements, first payment
    D-->>S: sale id, or error AX001 to AX006
    S-->>C: id, or BusinessException with a friendly message
    C-->>U: redirect to the receipt, or show the message
```

The one-time token stops a double click from creating two sales. Row locks stop two cashiers selling the last tire together.

## 3. Security design

| Threat | Protection |
|---|---|
| Stolen database | Passwords stored as BCrypt hashes |
| Password guessing | Lockout after 5 failures for 15 minutes, every attempt logged |
| Weak or shared passwords | Strength rules, forced change at first sign in, administrator reset with a one-time temporary password |
| Staff opening pages that are not theirs | Role rules per URL group, mechanics limited to their own jobs, branded 403 page |
| Forged form submissions | CSRF token on every form |
| Abandoned sessions | 30 minute timeout |
| Information leaks | No stack traces or messages in error pages |
| Cheating by editing history | Stock movements, payments and sale items cannot be edited or deleted. Price changes and key actions are audited |
| Uploading harmful files | Pictures only (JPG, PNG, WEBP), random file names, 5 MB limit |

## 4. Data design

See `ERD.md` and `DATA_DICTIONARY.md`. Design choices:

- Third normal form for the main entities. One deliberate exception: `sale_items.unit_cost_at_sale` copies the cost at the time of sale so past profit does not change when costs change.
- Money is `NUMERIC(14,2)`, never floating point.
- Soft delete (an `active` flag) for suppliers, products, customers and users, so history is never lost.
- Optimistic locking (`version`) on products, sales and clinic jobs.
- Indexes on search columns, foreign keys, dates and open credit sales.

## 5. User interface design

- Navy sidebar with a role-aware menu, orange accent colour, light and dark themes.
- Every list has search, filters, paging and an empty-state message.
- Every form validates on the server and shows the message under the field.
- Risky actions open a confirmation pop-up. Results appear as success or error notices.
- The sales screen is built for speed: search, one-click add, plus and minus buttons, stock warnings and live totals.

## 6. Package structure

| Package | Contents |
|---|---|
| config | Security rules, web configuration |
| security | Login handlers, user details, password change interceptor |
| controller | One controller per module, global error handling |
| service | Business logic, reports catalog, Excel and PDF generation, audit |
| repository, entity | JPA mapping for master data |
| dto | Form objects with validation messages |
| util | Small helpers (text cleaning, database error reading, query strings) |

## 7. Database scripts (Flyway)

| Script | Contents |
|---|---|
| V1__schema.sql | 17 tables, constraints, indexes, reference data |
| V2__logic.sql | Sequences, triggers and functions |
| V3__views.sql | Report views |
| V4__sample_data.sql | Demo users, suppliers, products, batches, sales, debtors and clinic jobs |
