# AutoXpress testing

## 1. Strategy

1. **Automated tests** (`mvn test`) protect the rules that cost money if they break: passwords, lockout, stock, credit, payments, import costing, page permissions. They run against the real PostgreSQL database inside transactions that are rolled back, so the sample data is not touched.
2. **Manual test scripts** for every screen, executed in a browser as each role after each phase.
3. **Defect log**: problems found during testing and how they were fixed.

## 2. Automated tests

| Test class | Tests | What it proves |
|---|---|---|
| UtilTest | 3 | Empty text becomes null. Database business rule errors are turned into friendly messages |
| ChangePasswordFormTest | 4 | Weak passwords are rejected, strong ones accepted |
| UserServiceTest | 4 | Lockout after 5 failures, counter cleared on success, wrong current password refused, new hash stored |
| SaleRulesTest | 8 | Cash sale deducts stock. Overselling refused. Credit limit enforced. Payments reduce the balance. Overpayment refused. Double submission creates one sale. Cancelling returns stock. Import batch: landed cost sharing, weighted average cost, cannot be received twice |
| SecurityRulesTest | 10 | Anonymous visitors go to login. Cashier, mechanic and manager are kept out of pages that are not theirs. CSRF protection refuses forms without a token and accepts them with one |
| **Total** | **29** | |

Run with `mvn test`. Result on the final build: Tests run 29, Failures 0, Errors 0.

## 3. Manual test scripts executed

| Phase | Area tested | Main checks | Result |
|---|---|---|---|
| 2 | Login and layout | Wrong password message, forced password change, role landing pages, lockout after 5 attempts, sign out, light and dark theme, 403 and 404 pages | Pass |
| 3 | Suppliers | Search, filter, validation messages, duplicate name, add, edit, deactivate with confirmation, double click protection | Pass |
| 3 | Customers and vehicles | Type filter, credit position, cannot deactivate a debtor, duplicate plate refused, plate normalised, cashier cannot see credit limit | Pass |
| 3 | Products | Search and filters, tire size required for tires, duplicate SKU, picture upload and wrong file type refused, cannot deactivate a product with stock | Pass |
| 3 | Users | Add user with temporary password, forced change, reset password, unlock, cannot deactivate self | Pass |
| 4 | Import batches | Landed cost recalculates when items change, duplicate product refused, receive adds stock, received batch locked | Pass |
| 4 | Sales and payments | Search, cart limits, discount rules, credit limit, instalments, overpayment refused, double click, manager price edit, cancel returns stock | Pass |
| 4 | Debtors | Totals, age groups, links to customer and receipt | Pass |
| 5 | Tire clinic | Job creation, parts leave and return to stock, completed job locked, payments, cancel rules, mechanic sees own jobs only | Pass |
| 6 | Reports, PDF, audit | Eight reports with totals, Excel download, PDF receipt and job card, audit log search and filters, role restrictions | Pass |

## 4. Defects found and fixed

| Defect | Cause | Fix |
|---|---|---|
| Application could not log in to the database | PostgreSQL ran on port 5434, not 5432 | Connection settings changed to 5434 |
| Application did not start | Port 8080 was used by another program (Docker) | Application moved to port 8081 |
| Sign out and deactivate buttons did nothing | The Bootstrap script file was missing after a failed download | Script re-downloaded. Sign out also placed in the sidebar. Pop-up now falls back to a browser confirmation |
| Sales screen stopped adding silently at the stock limit and had no way to reduce a quantity | Missing feedback and controls | Added a warning message and plus and minus buttons |
| CSRF test expected 403 | The application redirects to the login page when the token is missing | Test accepts either refusal and a second test proves a valid token is accepted |

## 5. Known gaps

Automated tests do not yet cover the clinic module and the report pages. They are covered by the manual scripts above.
