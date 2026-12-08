# AutoXpress Uganda Limited: inventory, sales and tire clinic system

A web application for an importer and retailer of tires and spare parts in Kisenyi, Kampala. It replaces paper books with one system for imports, stock, cash and credit sales, debtors, and the tire clinic.

## Main features

- Import batches with freight and customs shared into a landed cost per unit, and weighted average cost when stock is received
- Point of sale for cash and deferred (credit) sales, with stock checks, credit limits, discounts and instalment payments
- Debtors page with age groups (not due, 1-30, 31-60, 60+ days)
- Tire clinic jobs with services, parts taken from stock, a job card and payments
- Products with pictures and tire sizes, suppliers, customers with vehicles
- Reports with Excel export, PDF receipts and job cards, a dashboard, and an audit log
- Roles: Admin, Manager, Cashier, Mechanic. Account lockout after 5 wrong passwords, forced password change at first login

## Technology

Java 21, Spring Boot 3.5, Spring Security, Thymeleaf, Bootstrap 5, PostgreSQL, Flyway, Apache POI, OpenPDF, JUnit 5.

Business rules (stock never negative, credit limits, payment limits, immutable records) live in the database as triggers and functions, so they hold even if the application has a bug.

## How to run

1. Install Java 21, Maven and PostgreSQL.
2. Create the database and user:

        sudo -u postgres psql -c "CREATE USER autoxpress WITH PASSWORD 'autoxpress_dev';"
        sudo -u postgres psql -c "CREATE DATABASE autoxpress OWNER autoxpress;"

3. Check the port in `src/main/resources/application-dev.yml`. It is set to 5434, so change it to 5432 if your PostgreSQL uses the default port.
4. Start the application. Flyway builds the tables, rules, reports and sample data by itself:

        mvn spring-boot:run

5. Open http://localhost:8081

## Demo users

| Username | Role | Lands on |
|---|---|---|
| admin | Admin | Dashboard |
| manager | Manager | Dashboard |
| cashier1, cashier2 | Cashier | Sales |
| mechanic1, mechanic2 | Mechanic | Tire clinic |

The sample password is `ChangeMe@123`. Each user must choose a new password at the first sign in.

## Tests

    mvn test

The tests cover password rules, account lockout, stock and credit rules, import costing, and page permissions per role.

## Documents

See the `docs` folder: data dictionary, entity relationship diagram, requirements analysis and user manual.
