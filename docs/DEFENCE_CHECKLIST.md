# Defence checklist

## Before you start
- PostgreSQL is running. Run `mvn spring-boot:run` and wait for "Started AutoXpressApplication".
- Reset demo passwords if needed (all users go back to ChangeMe@123).
- Open two browser windows: one signed in as manager, one as cashier1.
- Have `docs/ERD.md` open on GitHub and the Excel report folder ready.
- Close extra programs. Charge the laptop.

## Demo script (about 10 minutes)
1. **Landing page and login security**: open the home page, click Staff sign in, then wrong password message, then sign in as cashier1. Forced password change.
2. **Role control**: as cashier, type /dashboard in the address bar and show the 403 page.
3. **Import costing**: as manager, open the draft import batch. Show the landed cost per unit higher than the unit cost. Add an item and watch the costs recalculate. Receive the batch and show the stock go up in Products.
4. **Sale and stock control**: as cashier, make a cash sale. Show the warning when the stock limit is reached and the minus button. Complete it and open the PDF receipt.
5. **Credit control**: deferred sale to a customer with no credit limit and show the refusal. Then a valid credit sale, record an instalment, and try an overpayment.
6. **Double click**: click Complete sale twice quickly and show one receipt.
7. **Debtors**: open Debtors and click the 60+ group.
8. **Tire clinic**: open a job, add a part, show the stock fall in Products. Remove it and show it return. Complete the job.
9. **Reports**: open Reports, download an Excel file, open it.
10. **Audit log**: as admin, show the sale, the payment, the failed login and the report export.
11. **Tests**: run `mvn test` and show 29 tests passing (or show the earlier output).

## Questions you may be asked

| Question | Answer |
|---|---|
| Why are stock and credit rules inside the database? | So they hold for every program that touches the data, and they stay correct if the application has a bug. The application shows the database's friendly messages |
| How do you stop two cashiers selling the last tire? | The stock trigger locks the product row before checking quantity. The second sale waits, then sees stock is gone and is refused |
| How do you stop a double click making two sales? | Each sale form carries a one-time token with a unique constraint. The same token returns the same sale. The button also disables itself |
| What is landed cost? | The real cost of a unit: its price plus its fair share of freight, customs and other costs, shared by value |
| What is weighted average cost? | When new stock arrives at a different cost, the average cost of all units is recalculated: (old units x old cost + new units x new cost) / total units |
| Why is cost copied into sale items? | So profit on past sales does not change when costs change later. This is a deliberate exception to normalisation |
| How is the system secured? | BCrypt, lockout, forced password change, role rules, CSRF tokens, session timeout, audit log, protected records |
| Why can't records be deleted? | Stock movements, payments and sale items are history. A mistake is corrected with a new record (cancel, return, adjustment), so the trail stays honest |
| Why Flyway? | Database changes are versioned and repeatable. A new machine gets the same database by starting the application |
| Why Thymeleaf and not a JavaScript framework? | The system is form and report oriented. Server rendering is simpler, fast on weak networks, and easy to secure |
| How did you test it? | 29 automated tests on the rules and permissions, plus written manual scripts per module and a defect log (see TESTING.md) |
| What would you improve next? | Stock adjustment screen, SMS reminders for debts, payment provider integration, backup button, partial returns, more automated tests for the clinic |
| Is it normalised? | Third normal form, with one deliberate exception (cost at time of sale) |

## Honest limitations to state
No live mobile money integration, no stock adjustment screen yet, no backup button (script provided), one branch and one currency only.
