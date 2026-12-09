# AutoXpress user manual

Open the system in a web browser at the address your administrator gives you (for a test machine: http://localhost:8081).

## 1. Signing in

1. Open the system address. The home page appears. Click **Staff sign in**, then type your username and password and click **Sign in**.
2. The first time, you must choose a new password: at least 8 characters with a lowercase letter, a capital letter and a number.
3. After 5 wrong passwords the account is locked for 15 minutes. An administrator can unlock it sooner.
4. To leave, click **Sign out** at the bottom of the left menu. After 30 minutes without activity you are signed out automatically.
5. If you forget your password, ask an administrator to reset it. They give you a temporary password.

The sun and moon button at the top switches between light and dark screens.

## 2. What each role can do

| Page | Admin | Manager | Cashier | Mechanic |
|---|---|---|---|---|
| Dashboard, Reports | Yes | Yes | No | No |
| Products, Suppliers, Import batches | Yes | Yes | No | No |
| Sales, Customers, Debtors | Yes | Yes | Yes | No |
| Tire clinic | Yes | Yes | Yes | Own jobs only |
| Users, Audit log | Yes | No | No | No |

## 3. Cashier

### Making a sale
1. Click **Sales**, then **New sale**.
2. Type part of a product name, SKU or tire size in the search box. Click the plus button to add it to the cart.
3. In the cart, use plus and minus to change the quantity, or the red x to remove an item. A yellow message appears when you reach the stock available.
4. Choose **Cash** (paid in full now) or **Deferred** (on credit).
5. For a credit sale choose the customer, check the due date, and enter the first payment if there is one. The screen shows the credit limit, what the customer owes and what is available.
6. Enter a discount if allowed. Check the total and click **Complete sale**.
7. The receipt opens. Click **PDF receipt** to print or save it.

### Taking a later payment
Open the sale (Sales, then the receipt number), enter the amount, method and reference (for mobile money or bank), and click **Record**. A payment cannot be more than the balance.

### Customers and debtors
**Customers** lists everyone with their vehicles and credit position. **Debtors** shows who owes money and how old the debts are.

## 4. Manager

- **Dashboard**: today's sales and profit, money owed, overdue amounts, stock value, low stock and debtors.
- **Products**: add and edit products, set selling prices and reorder levels, upload pictures. Stock and average cost change only through imports and sales.
- **Suppliers**: add and maintain suppliers.
- **Import batches**: click **New batch**, enter the supplier, country and the freight, customs and other costs. Add each item with quantity, unit cost and selling price (the DOT code is for tires). The screen shows the landed cost per unit. When the goods arrive, click **Receive stock**. This adds the stock and cannot be undone.
- **Credit limits**: edit a customer and set the credit limit. 0 means cash only.
- **Cancelling a sale or a job**: open it, write the reason and click **Cancel**. Stock returns. If money was paid, the screen tells you how much to refund.
- **Reports**: choose a report on the left, set the dates where they apply, and click **Download Excel**.

## 5. Mechanic

1. After sign in you see **Tire clinic** with your own jobs.
2. Open a job and click **Start job**.
3. Add the services and parts used. Parts come out of stock. A wrong part can be removed and goes back to stock.
4. When the work is finished click **Complete job**. After that nothing can be changed.
5. **PDF job card** prints the job.

Cashiers and managers open jobs, assign them to a mechanic, and take payment.

## 6. Administrator

- **Users**: add a user (a temporary password is shown once, so write it down and give it to the person), edit a role, reset a password, unlock a locked account, or deactivate someone who has left. You cannot deactivate yourself or change your own role.
- **Audit log**: see who did what and when. Search by user or action, and filter by date. Entries cannot be edited.

## 7. Backups

Run `scripts/backup.sh` on the server. It saves a dated copy of the whole database in the `backups` folder. To restore, create an empty database and run `psql` with the saved file. Keep copies on another computer.

## 8. If something goes wrong

| Message | What to do |
|---|---|
| Only N units in stock | Reduce the quantity. Check the stock in Products |
| Credit limit exceeded | Ask a manager to review the limit, or take a first payment |
| A payment cannot be more than the balance | Check the balance on the receipt |
| Page shows Access denied | The page is not part of your role. Ask an administrator |
| Account is locked | Wait 15 minutes or ask an administrator to unlock it |
