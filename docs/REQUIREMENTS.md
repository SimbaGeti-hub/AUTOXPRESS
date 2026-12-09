# AutoXpress Uganda Limited: requirements analysis

## 1. Background

AutoXpress Uganda Limited imports tires and spare parts from Italy, Germany, Japan, Kenya and China and sells them from Kisenyi, Kampala. It also runs a tire clinic (puncture repair, tire change, wheel balancing and alignment). Before this system the business kept paper books for imports, sales, debtors and clinic jobs.

## 2. Problems with the paper system

| Problem | Effect on the business |
|---|---|
| Stock is counted by hand | Items are sold that are not in stock, and low stock is noticed too late |
| Freight and customs are not added to the cost of each tire | The real profit per item is unknown and prices are set by guessing |
| Credit (deferred) sales are written in a book | Nobody sees quickly who owes what, how old each debt is, or whether a customer is over their limit |
| Receipts are handwritten | Errors, no copies, no searchable history |
| Tire clinic jobs and the parts used are not linked to stock | Parts leave the shop without being deducted |
| Anyone can change a record | No trace of who changed a price, a payment or a stock figure |

## 3. Goal

One web system that records imports with their true cost, keeps stock correct automatically, handles cash and credit sales with proper controls, runs the tire clinic, shows managers the real position, and leaves a trail of who did what.

## 4. Users

| Role | Who | What they need |
|---|---|---|
| Administrator | Owner or IT person | Manage users, see the audit log, full access |
| Manager | Shop manager | Dashboard, reports, products, suppliers, imports, prices, credit limits, cancellations |
| Cashier | Counter staff | Sell, take payments, register customers, open clinic jobs |
| Mechanic | Tire clinic staff | See and work on their own jobs |

## 5. Functional requirements

### Security and users
| ID | Requirement |
|---|---|
| FR1 | Users sign in with a username and password. Passwords are stored only as BCrypt hashes |
| FR2 | An account is locked for 15 minutes after 5 wrong passwords. Every attempt is logged |
| FR3 | A new or reset account must change its temporary password at first sign in. A new password needs 8 or more characters with a lowercase letter, a capital letter and a number |
| FR4 | Each role sees and opens only its own pages. Each role lands on its own start page after signing in |
| FR5 | The administrator can create users (a temporary password is generated and shown once), edit name, email and role, reset passwords, unlock, deactivate and reactivate. An administrator cannot deactivate their own account or change their own role |

### Master data
| ID | Requirement |
|---|---|
| FR6 | Suppliers can be added, edited, searched, filtered, deactivated and reactivated. Names are unique |
| FR7 | Products have a unique SKU, category, brand, new or used condition, tire size (required for tires), reorder level, selling price, warranty and a picture. A product that still has stock cannot be deactivated |
| FR8 | Customers can be individuals or organizations with contact details, a credit limit (set only by a manager or administrator) and vehicles. A customer who still owes money cannot be deactivated. A vehicle with clinic history cannot be removed |

### Imports and stock
| ID | Requirement |
|---|---|
| FR9 | A batch records the supplier, country, date, invoice number and freight, customs and other costs. Items carry quantity, unit cost, selling price and tire DOT code |
| FR10 | Freight, customs and other costs are shared across the items by value to give each unit a landed cost, recalculated whenever the batch changes |
| FR11 | Receiving a batch adds the stock, updates the weighted average cost and sets the selling price. A received batch cannot be changed. A draft batch can be edited or deleted |
| FR12 | Every stock change is recorded as a stock movement (import, sale, clinic use, return, adjustment) that cannot be edited or deleted |
| FR13 | Products at or below the reorder level appear on the dashboard and on a reorder list with a suggested quantity |

### Sales and credit
| ID | Requirement |
|---|---|
| FR14 | The sales screen searches products by name, SKU or tire size, builds a cart with plus, minus and remove controls, warns when the stock limit is reached, and shows totals live |
| FR15 | A sale is paid in cash (in full) or deferred (on credit, with a customer, a due date and an optional first payment) |
| FR16 | A credit sale is refused when it would take the customer above their credit limit |
| FR17 | Discounts cannot be negative or larger than the subtotal. Only managers and administrators can change a selling price at the counter |
| FR18 | Submitting the same sale twice (double click, refresh) creates only one sale |
| FR19 | Instalment payments can be recorded on a credit sale (cash, mobile money or bank, with a reference). A payment larger than the balance is refused |
| FR20 | A manager can cancel a sale with a reason. The stock returns and the sale shows any amount to refund |
| FR21 | A PDF receipt can be produced and printed for any sale |
| FR22 | The debtors page shows who owes what and groups unpaid invoices as not due, 1-30, 31-60 and over 60 days |

### Tire clinic
| ID | Requirement |
|---|---|
| FR23 | A job is opened for a customer and vehicle (or a walk-in), assigned to a mechanic, and moves from open to in progress to completed or cancelled |
| FR24 | Services (from the price list) and parts (from stock) are added to a job. A part leaves stock when added and returns if removed or if the job is cancelled |
| FR25 | A completed or cancelled job cannot be changed. A job that has payments cannot be cancelled |
| FR26 | A mechanic sees only the jobs assigned to them |
| FR27 | Payments can be recorded on a job, and a PDF job card can be produced |

### Reports and control
| ID | Requirement |
|---|---|
| FR28 | A dashboard shows sales and profit today, money owed and overdue, stock value, low stock, ageing, top debtors and recent sales |
| FR29 | Eight reports (daily sales and profit, profit by product, stock position, low stock, unpaid invoices, imports by country, import batches, clinic income) can be viewed and downloaded as Excel files |
| FR30 | An audit log records sign-ins, failed attempts, lockouts, creations, changes, cancellations, payments, price changes and report exports. The administrator can search and filter it |
| FR31 | A public home page presents the business, its services and the tire clinic, and offers a staff sign in. Signing out returns the user to this page |

## 6. Non-functional requirements

| Area | Requirement |
|---|---|
| Integrity | Stock can never go below zero, even when two cashiers sell the last item at the same moment. Money rules hold even if the application has a bug, so they are enforced inside the database |
| Security | BCrypt passwords, role based access, CSRF protection on every form, session timeout after 30 minutes, no stack traces shown to users |
| Usability | Works on a laptop or tablet. Clear messages under each field, confirmation before risky actions, success and error notices, light and dark themes, branded 403 and 404 pages |
| Performance | Lists are paged. Indexes support search, joins and reports |
| Reliability | Multi-step operations run in one transaction. Rows are locked while stock or credit is checked |
| Maintainability | Database changes are versioned (Flyway). Code is split into controllers, services and repositories. Automated tests protect the rules |
| Portability | Runs on Java 21 and PostgreSQL. Bootstrap and icons are bundled, so the screens work without internet |
| Localisation | Amounts in Uganda shillings, dates and times in the Africa/Kampala time zone |

## 7. Business rules

The full list of rules enforced in the database is at the end of `DATA_DICTIONARY.md`. The main ones: no negative stock, credit limit check, payment cannot exceed balance, records that cannot be edited after the fact, landed cost sharing, weighted average cost, one sale per submission, automatic document numbers, price change audit.

## 8. Assumptions and scope

- One shop and one tire clinic, in one currency.
- Payments by mobile money or bank are recorded by staff with a reference. There is no live integration with a payment provider.
- Stock arrives through import batches. Whole-sale cancellation returns stock; partial returns of single items are not handled.

## 9. Known limitations and future work

- No screen yet for manual stock adjustments (the database function exists and is tested).
- No SMS or email reminders for overdue debts.
- No backup button in the application. A backup script is provided in `scripts/backup.sh`.
- No refund recording, and no payment schedule for instalments.
- Multiple branches and multiple currencies are not supported.

## 10. Traceability

| Requirement group | Where it is built | How it is tested |
|---|---|---|
| FR1 to FR5 | Security package, UserService, AdminUserService | UserServiceTest, ChangePasswordFormTest, SecurityRulesTest |
| FR6 to FR8 | Supplier, Product, Customer modules | Manual test tables (see TESTING.md) |
| FR9 to FR13 | Import batch module, V2 database functions | SaleRulesTest (import costing), manual tests |
| FR14 to FR22 | Sales module, process_sale, payment triggers | SaleRulesTest, manual tests |
| FR23 to FR27 | Clinic module and triggers | Manual tests |
| FR28 to FR30 | Dashboard, Reports, Audit log | Manual tests, SecurityRulesTest |
