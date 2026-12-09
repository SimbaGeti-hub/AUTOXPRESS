# AutoXpress developer guide

How to read this guide: sections 1 to 4 give you the big picture. Sections 5 to 8 teach Maven, Spring Boot, Java and SQL using your own files. Section 9 shows how to look at your data. Sections 10 and 11 are for the defence itself: a demo script and questions with answers. Always open the real file while you read about it.

## 1. The 60 second summary

AutoXpress is a server-side web application. It is written in Java 21 with the Spring Boot 3.5 framework. Data is stored in PostgreSQL 18. Money and stock rules are written inside the database as SQL triggers and functions, so they hold no matter which program writes to the data. Flyway versions the database scripts, Maven builds the project and downloads libraries, Thymeleaf and Bootstrap draw the pages, and Spring Security protects them with BCrypt passwords, roles, lockout and CSRF tokens. Automated tests check the rules, and Git with GitHub keeps the history.

One sentence to remember: the database enforces the rules, Java collects input and shows results, and Spring Boot connects and secures everything.

## 2. Technology map

| Layer | Technology | Version in this project | Where you see it | What it does for us |
|---|---|---|---|---|
| Language | Java | 21 | src/main/java | All application code |
| Language | SQL, PL/pgSQL | PostgreSQL dialect | db/migration | Tables, rules, reports |
| Language | HTML, CSS, JavaScript | Plain, with Bootstrap | templates, static | Pages, styling, the live cart |
| Framework | Spring Boot | 3.5.16 | pom.xml, AutoXpressApplication | Starts everything, auto-configures libraries |
| Framework | Spring Framework | 6.2.19 | Inside Spring Boot | Dependency injection, MVC, transactions |
| Web server | Apache Tomcat (embedded) | 10.1.55 | Started by Spring Boot | Listens on port 8081, no separate install |
| Web layer | Spring MVC | Part of Spring | controller package | Maps URLs to Java methods |
| Templates | Thymeleaf | Managed by Spring Boot | templates folder | HTML pages filled with data on the server |
| Security | Spring Security | 6.x, managed by Spring Boot | config and security packages | Login, roles, lockout, CSRF, sessions |
| Passwords | BCrypt | Part of Spring Security | SecurityConfig | One-way password hashing |
| Validation | Jakarta Bean Validation | Managed | dto package | Rules such as NotBlank and Size on forms |
| ORM | Hibernate with Spring Data JPA | Hibernate 6.6.53 | entity and repository packages | Maps Java classes to tables for master data |
| SQL access | Spring JdbcTemplate | Part of Spring | service package | Plain SQL for sales, batches, clinic, reports |
| Connection pool | HikariCP | 6.3.3 | Starts in the log | Reuses database connections |
| Database | PostgreSQL | 18.6, port 5434 | Background service | Stores all data and enforces rules |
| DB driver | PostgreSQL JDBC | 42.7.11 | pom.xml (runtime) | Lets Java talk to PostgreSQL |
| Migrations | Flyway | 11.7.2 | db/migration | Runs V1 to V4 once, in order |
| Build tool | Maven | Run mvn -v to see yours | pom.xml | Downloads libraries, compiles, tests, packages |
| Boilerplate | Lombok | Managed | entity and dto classes | Generates getters and setters when compiling |
| Front end | Bootstrap and Bootstrap Icons | 5.3.3 and 1.11.3 | static/vendor | Layout, buttons, icons, works offline |
| Excel | Apache POI | 5.3.0 | ExcelExportService | Creates .xlsx files |
| PDF | OpenPDF | 2.0.3 | ReceiptPdfService | Creates PDF receipts and job cards |
| Testing | JUnit 5, Mockito, AssertJ, MockMvc | Managed | src/test | Automated tests |
| Tools | Git, GitHub, VS Code, DBeaver | | | History, editing, viewing the database |

Note: Spring Boot 3 uses Jakarta EE 10, so imports start with jakarta (jakarta.persistence, jakarta.validation, jakarta.servlet). Older tutorials use javax. They are the same ideas under an older package name.

## 3. How the pieces fit

```mermaid
flowchart TB
    B[Browser] --> T[Tomcat inside Spring Boot]
    T --> S[Spring Security filters: session, CSRF, role rules]
    S --> I[PasswordChangeInterceptor]
    I --> C[Controller: receives the request, validates the form]
    C --> V[Service: business logic, audit, error translation]
    V --> R[Repository or JdbcTemplate: SQL]
    R --> D[(PostgreSQL: tables, triggers, functions, views)]
    C --> H[Thymeleaf template: builds the HTML]
```

### Follow one cash sale from click to receipt

```mermaid
sequenceDiagram
    participant U as Browser
    participant SC as SecurityConfig
    participant C as SaleController
    participant S as SaleService
    participant D as PostgreSQL
    U->>SC: POST /sales (cart JSON, one-time token, CSRF token)
    SC->>SC: session valid, CSRF valid, role allowed for /sales/**
    SC->>C: create(form)
    C->>C: @Valid checks SaleForm
    C->>S: create(form, user)
    S->>S: cleanItems() rebuilds the cart JSON safely
    S->>D: SELECT process_sale(...)
    D->>D: lock rows, check stock and credit, insert sale, items, payment
    D->>D: triggers write stock_movements and update products
    D-->>S: sale id, or error AX001 to AX006
    S-->>C: id, or BusinessException with a friendly message
    C-->>U: redirect to /sales/id (receipt page)
```

Step by step, with the file for each step:

1. templates/sales/pos.html: JavaScript builds the cart and fills a hidden field with JSON.
2. SecurityConfig.java: checks the URL rule for /sales/** (Admin, Manager, Cashier). Thymeleaf added the hidden CSRF token to the form.
3. PasswordChangeInterceptor.java: lets the request through because the password is not a temporary one.
4. SaleController.create: @Valid runs the annotations on SaleForm. Errors go back to the page.
5. SaleService.create: rebuilds the cart JSON (cleanItems) and calls the database. Cashiers cannot send a custom price, only managers can.
6. V2__logic.sql, process_sale: one transaction. It rejects bad input, inserts the sale, inserts items (a trigger takes stock), checks the credit limit, records the first payment.
7. Triggers: stock_movement_guard checks stock under a row lock. stock_movement_apply updates the product quantity.
8. SaleService: if the database raised AX001 to AX006, DbErrors reads the message and the service throws BusinessException.
9. SaleController: on success it redirects (post, redirect, get) so a refresh does not resubmit. On failure it shows the message.
10. sales/detail.html with layout/base.html: the receipt page. ReceiptPdfService makes the PDF.

## 4. The project map

    autoxpress/
    ├── pom.xml                      Maven: libraries, Java version, build settings
    ├── README.md                    Front page on GitHub
    ├── .gitignore                   Files Git must not store (target, uploads, backups)
    ├── docs/                        Requirements, design, ERD, data dictionary, tests, manuals
    ├── scripts/backup.sh            Saves a dated copy of the database
    ├── uploads/                     Product pictures saved while the app runs
    ├── backups/                     Database backups (not in Git)
    ├── target/                      Maven build output (not in Git, safe to delete)
    └── src/
        ├── main/
        │   ├── java/com/autoxpress/     All Java code
        │   └── resources/               Settings, SQL scripts, pages, styles, scripts
        └── test/java/com/autoxpress/    Automated tests

### 4.1 Java packages (src/main/java/com/autoxpress)

| Package | Files | What they carry |
|---|---|---|
| (root) | AutoXpressApplication | The entry point. main() calls SpringApplication.run. The annotation @SpringBootApplication switches on auto-configuration and scans this package for components |
| config | SecurityConfig | Which URLs each role may open, login and logout settings, BCrypt bean, session handling, CSRF (on by default) |
| config | WebConfig | Registers the password-change interceptor and serves uploaded pictures from the uploads folder |
| security | AppUserDetails | Adapter between our User entity and Spring Security. Gives the role, enabled flag and lockout state |
| security | AppUserDetailsService | Loads a user by username for Spring Security |
| security | LoginSuccessHandler, LoginFailureHandler | After login: reset counters, redirect. After failure: count attempts, lock after 5, choose the message |
| security | PasswordChangeInterceptor | Blocks every page until a temporary password has been changed |
| security | Landing | Maps a role to its start page |
| entity | Role, User, Supplier, Customer, Vehicle, Category, Product | One Java class per table that JPA manages. Fields map to columns |
| repository | 7 interfaces such as UserRepository, ProductRepository | Spring Data creates the implementation. Custom search queries with paging use @Query |
| dto | ChangePasswordForm, SupplierForm, CustomerForm, ProductForm, UserForm, BatchForm, BatchItemForm, SaleForm, PaymentForm, ClinicJobForm, ClinicItemForm, VehicleForm, UserRow | Objects that carry form data and validation messages. They keep entities away from the browser |
| service | UserService, AdminUserService | Login attempts, lockout, password change, user administration |
| service | SupplierService, CustomerService, ProductService | Master data rules, pictures, who may set credit limits |
| service | BatchService | Import batches: create, items, recalculate cost, receive |
| service | SaleService, DebtorService | Sales through process_sale, payments, cancel, debtors |
| service | ClinicService | Jobs, parts and services, status rules, mechanic restrictions |
| service | DashboardService, ReportCatalog, ReportService, ExcelExportService, ReceiptPdfService | Reports, Excel, PDF |
| service | AuditService, AuditViewService | Writing and reading the audit log |
| controller | HomeController, AuthController, DashboardController, SupplierController, CustomerController, ProductController, AdminUserController, BatchController, SaleController, DebtorController, ClinicController, ReportController, ReceiptController, AdminAuditController | One per screen group. They receive requests, validate, call services, choose the page |
| controller | GlobalExceptionHandler, GlobalModelAttributes | Shows the 404 page for missing records. Gives every page the current path for the menu |
| exception | BusinessException, ResourceNotFoundException, InvalidPasswordException | Our own errors with user-friendly messages |
| util | Text, QueryString, DbErrors | Small helpers. DbErrors reads the AX error code and message from PostgreSQL |

Entities exist only for master data. Sales, batches, clinic jobs, payments and the audit log are handled with SQL and the database functions, because their rules live in the database.

### 4.2 Resources (src/main/resources)

| Path | What it carries |
|---|---|
| application.yml | Main settings: port 8081, active profile dev, JPA with ddl-auto validate, Flyway on, upload limits, session timeout, upload folder, business contact details |
| application-dev.yml | Development settings: database address, user and password (can be overridden by environment variables), Thymeleaf cache off, log levels |
| db/migration/V1__schema.sql | 17 tables, constraints, indexes, reference data |
| db/migration/V2__logic.sql | Sequences, triggers, functions: the business rules |
| db/migration/V3__views.sql | 11 report views |
| db/migration/V4__sample_data.sql | Demo users, suppliers, products, batches, sales, clinic jobs |
| templates/layout | base.html (sidebar, top bar, notices, the shared page frame) and fragments.html (pagination, confirmation pop-up) |
| templates/landing.html | The public home page |
| templates/auth, dashboard, suppliers, customers, products, batches, sales, debtors, clinic, reports, admin, error | One folder per module with list, form and detail pages. error holds the 403, 404 and 500 pages |
| static/css/app.css | Theme, layout, components, landing page styles |
| static/js | app.js (notices, double-click guard, theme switch, strength meter), confirm.js (pop-up), theme-init.js (applies the saved theme before the page draws) |
| static/images | Logo and the wheel illustration |
| static/vendor | Bootstrap and icons stored locally so the system works offline |

### 4.3 Tests (src/test/java/com/autoxpress)

| File | What it tests |
|---|---|
| util/UtilTest | Helper functions and database error reading |
| dto/ChangePasswordFormTest | Password strength rules |
| service/UserServiceTest | Lockout and password change, using Mockito fakes |
| service/SaleRulesTest | Stock, credit, payments, double submit, cancel, import costing, against the real database with rollback |
| controller/SecurityRulesTest | Which role can open which page, CSRF |

### 4.4 Where do I find...

| If asked about | Open |
|---|---|
| Password hashing | SecurityConfig (passwordEncoder bean), the hash in V4 |
| Account lockout | UserService.recordFailedLogin, LoginFailureHandler, AppUserDetails.isAccountNonLocked |
| Which role can open what | SecurityConfig, authorizeHttpRequests |
| Stock never negative | V2, function stock_movement_guard |
| Landed cost | V2, calculate_batch_cost |
| Weighted average cost | V2, receive_batch |
| Credit limit | V2, process_sale |
| Double click protection | process_sale (idempotency token), SaleForm.token, app.js (data-once) |
| Records that cannot be edited | V2, forbid_change and the immutable triggers |
| Friendly database messages | DbErrors and the translate method in each service |
| The cart | templates/sales/pos.html, the script at the bottom |
| PDF and Excel | ReceiptPdfService, ExcelExportService |
| List of reports | ReportCatalog |
| Audit log | AuditService (write), AuditViewService (read), V2 audit_product_price trigger |
| Landing page | HomeController, templates/landing.html |
| Forced password change | PasswordChangeInterceptor, WebConfig |
| Picture upload | ProductService.storeImage, WebConfig.addResourceHandlers |
| Pagination | layout/fragments.html, QueryString |

## 5. Maven

Maven is the build tool. It does four jobs: it downloads libraries, compiles Java, runs tests, and packages or starts the application. Everything it needs to know is in pom.xml (Project Object Model).

### 5.1 Reading pom.xml

| Part | Meaning |
|---|---|
| parent: spring-boot-starter-parent 3.5.16 | Gives us tested versions of hundreds of libraries and sensible build settings. This is why most dependencies below have no version number |
| groupId, artifactId, version | The project's own coordinates: com.autoxpress : autoxpress : 0.0.1-SNAPSHOT. SNAPSHOT means work in progress |
| properties: java.version 21 | Compile for Java 21 |
| dependencies | The libraries we use |
| build, spring-boot-maven-plugin | Adds the commands spring-boot:run and the packaging of one runnable jar. Lombok is excluded from the jar because it is only needed while compiling |

### 5.2 Our dependencies and why

| Dependency | Why |
|---|---|
| spring-boot-starter-web | Spring MVC, embedded Tomcat, JSON support |
| spring-boot-starter-thymeleaf | The template engine |
| thymeleaf-extras-springsecurity6 | Lets templates ask who is signed in and their role (sec:authorize) |
| spring-boot-starter-security | Spring Security |
| spring-boot-starter-validation | Bean Validation annotations |
| spring-boot-starter-data-jpa | Hibernate, JPA, repositories, JdbcTemplate and transactions |
| postgresql (runtime) | JDBC driver. Needed only when running, not when compiling |
| flyway-core and flyway-database-postgresql | Database migrations, plus PostgreSQL support |
| spring-boot-devtools (runtime, optional) | Automatic restart while developing |
| lombok (optional) | Generates getters and setters |
| spring-boot-starter-test (test) | JUnit 5, Mockito, AssertJ, MockMvc |
| spring-security-test (test) | Test helpers for logged-in users and CSRF |
| openpdf 2.0.3 | PDFs. No version is managed by Spring Boot, so we state it |
| poi-ooxml 5.3.0 | Excel files. Same reason |

A starter is a bundle of related libraries. One line (spring-boot-starter-web) brings Tomcat, Spring MVC, Jackson and logging. These are called transitive dependencies. To see all of them, run mvn dependency:tree.

### 5.3 Maven commands

| Command | What it does |
|---|---|
| mvn spring-boot:run | Compile and start the application |
| mvn test | Compile and run the 29 tests |
| mvn clean | Delete the target folder |
| mvn clean package -DskipTests | Build one runnable file, target/autoxpress-0.0.1-SNAPSHOT.jar |
| java -jar target/autoxpress-0.0.1-SNAPSHOT.jar | Run the built file with no Maven. Run it from the project folder so uploads works |
| mvn dependency:tree | Show every library and where it came from |
| mvn -v | Show the Maven and Java versions |

Lifecycle order: validate, compile, test, package, verify, install, deploy. Each step runs the ones before it, so mvn package also compiles and tests.

Where things are stored: libraries download from Maven Central into ~/.m2/repository on your computer, then are reused. target/ holds compiled classes and the jar. It is rebuilt any time, so it is not in Git.

## 6. Spring Boot

### 6.1 The ideas

| Idea | Plain explanation | Where |
|---|---|---|
| Auto-configuration | Spring Boot looks at the libraries on the classpath and configures them. PostgreSQL driver found plus settings given means a database connection pool is created | The start log: HikariPool, Flyway, Hibernate, Tomcat |
| Starters | One dependency that brings a working set | pom.xml |
| Inversion of control and dependency injection | We do not create objects with new. Spring creates them and hands them to whoever needs them through the constructor | Every constructor, for example SaleController(SaleService sales) |
| Beans | Objects managed by Spring | Classes marked @Controller, @Service, @Component, @Configuration, and methods marked @Bean |
| Component scan | Spring finds those classes by searching the package of AutoXpressApplication | @SpringBootApplication |
| Profiles | Settings for a situation. application.yml says profile dev is active | application-dev.yml |
| Externalised configuration | Values can come from the file, or an environment variable overrides them | ${DB_URL:...} in application-dev.yml, @Value in HomeController |
| Embedded server | Tomcat runs inside our program. No server install | Started 8081 in the log |

### 6.2 Annotations you must be able to explain

| Annotation | Meaning | Example file |
|---|---|---|
| @SpringBootApplication | Entry point, enables auto-configuration and scanning | AutoXpressApplication |
| @Controller | Class that handles web requests and returns page names | SupplierController |
| @Service | Business logic class | SaleService |
| @Component | General Spring-managed class | LoginSuccessHandler |
| @Configuration and @Bean | Settings class and the objects it creates | SecurityConfig |
| @GetMapping, @PostMapping, @RequestMapping | Map a URL and method to a Java method | Every controller |
| @PathVariable, @RequestParam | Read a value from the URL or the query string | CustomerController |
| @ModelAttribute | Bind form fields into an object | SupplierController.create |
| @Valid | Run the validation annotations and fill BindingResult | Every controller that saves |
| @AuthenticationPrincipal | Inject the signed-in user | SaleController |
| @PreAuthorize with @EnableMethodSecurity | Role check on a single method | SaleController.cancel |
| @ControllerAdvice, @ExceptionHandler | Application-wide handling | GlobalExceptionHandler |
| @Entity, @Table, @Id, @GeneratedValue, @Column | Map a class to a table | Product |
| @ManyToOne, @JoinColumn | A foreign key | Product to Category |
| @Version | Optimistic locking: stops two people overwriting each other | Product |
| @Query, @Param | Our own query (JPQL) in a repository | ProductRepository |
| @Transactional | The method runs in one database transaction. All or nothing | Services |
| @Value | Read a setting from application.yml | ProductService, HomeController |
| @NotBlank, @Size, @Pattern, @Email, @NotNull, @Min, @Max, @DecimalMin, @Digits | Validation rules with messages | dto package |
| @Getter, @Setter, @AllArgsConstructor | Lombok code generation | Supplier, ReportCatalog |
| @SpringBootTest, @AutoConfigureMockMvc | Start the application inside a test, test web requests without a browser | SaleRulesTest, SecurityRulesTest |
| @ExtendWith(MockitoExtension.class), @Mock | Unit test with fake collaborators | UserServiceTest |

### 6.3 Spring MVC in one paragraph

A browser request reaches Tomcat, then DispatcherServlet, which finds the controller method that matches the URL and HTTP method. Spring binds form fields into the DTO, runs validation, and calls the method. The method calls a service, puts data into the Model, and returns the name of a template. Thymeleaf renders that template to HTML. After a successful POST we return redirect:/... so the browser makes a fresh GET. This is the post, redirect, get pattern, and it stops duplicate submissions on refresh. Flash attributes carry the success message across the redirect.

### 6.3b Templates and layout

Every page starts with th:replace="~{layout/base :: layout(~{::title}, ~{::main})}". That passes the page's own title and main content into the shared frame in layout/base.html, which supplies the sidebar, top bar and notices. This is the Thymeleaf fragment pattern, so the frame is written once.

### 6.4 Spring Security in one paragraph

Spring Security is a chain of filters in front of every request. For a login, it takes the username and password, asks AppUserDetailsService for the user, compares the password with the stored BCrypt hash, and checks that the account is enabled and not locked. Success runs LoginSuccessHandler. Failure runs LoginFailureHandler, which counts attempts and locks the account for 15 minutes after 5. After login, the filter chain applies the URL rules in SecurityConfig, checks the CSRF token on every POST, and expires the session after 30 minutes. Thymeleaf adds the CSRF token to forms automatically.

### 6.5 Data access: JPA and JdbcTemplate

| | JPA with Hibernate | JdbcTemplate |
|---|---|---|
| Used for | Suppliers, products, customers, vehicles, users, roles | Sales, batches, clinic, payments, reports, dashboard, audit |
| Style | Java objects, repository interfaces, @Query | Plain SQL with ? placeholders |
| Why here | Simple create, read, update, delete with validation | We call database functions like process_sale and write reports directly |

Both use parameters, never string joining of user input, so SQL injection is not possible. Report SQL lives in ReportCatalog as fixed text and only dates are bound as parameters. The setting ddl-auto: validate means Hibernate only checks that our classes match the tables. It never creates or changes tables, because the SQL scripts own the database.

## 7. Java in this project

Java features you can point to:

| Concept | Where | What to say |
|---|---|---|
| Encapsulation | User.java (written by hand), Supplier.java (Lombok) | Private fields with getters and setters. Lombok produces the same methods at compile time |
| Inheritance | BusinessException extends RuntimeException, UserRepository extends JpaRepository | We reuse and extend existing types |
| Interfaces and polymorphism | AppUserDetails implements UserDetails, LoginSuccessHandler implements AuthenticationSuccessHandler, PasswordChangeInterceptor implements HandlerInterceptor, WebConfig implements WebMvcConfigurer | Spring calls our code through its interfaces |
| Generics | Page of Product, List of Map of String and Object, JpaRepository of Product and Long | Type safety for collections |
| Collections | LinkedHashMap in ReportCatalog and the services, List and Map everywhere | Ordered maps keep report order |
| Lambdas | orElseThrow(() -> ...), the callbacks in SaleService.cancel, page.map(...) in AdminUserService | Passing behaviour as a value |
| Optional | UserRepository.findByUsernameIgnoreCase | Avoids null for "not found" |
| Exceptions | BusinessException, DbErrors, try and catch of DataAccessException in the services | Technical errors become user-friendly messages |
| BigDecimal | Every amount | Exact decimals. Never double for money. Compare with compareTo, not equals |
| Static factory methods | ProductForm.from(...) | A named way to create an object from another |
| Static nested classes | ReportCatalog.Def and Column | A helper type that belongs to one class |
| Java 21 pattern matching | sql instanceof SQLException in DbErrors, principal instanceof AppUserDetails in PasswordChangeInterceptor | Test and cast in one step |
| Switch expressions | ExcelExportService (case "d" with an arrow) | Compact switch |
| final fields and constructor injection | Every service and controller | Dependencies cannot change after creation |
| Layering | controller, service, repository, entity, dto | Each layer has one job |

## 8. SQL and PostgreSQL

### 8.1 What each script contains

| Script | Contains |
|---|---|
| V1__schema.sql | 17 tables, primary and foreign keys, unique, check and default constraints, NOT NULL, indexes, reference rows |
| V2__logic.sql | 3 sequences, about 25 functions, about 20 triggers |
| V3__views.sql | 11 views |
| V4__sample_data.sql | Demo data created through the same functions the application uses |

### 8.2 Concept checklist with the exact place

| Concept | Where | Example to read |
|---|---|---|
| CREATE TABLE and data types | V1 | NUMERIC(14,2) for money, TIMESTAMPTZ for times, BIGSERIAL for ids, JSONB in audit_log |
| Primary and foreign keys | V1 | sale_items.sale_id REFERENCES sales(id) ON DELETE CASCADE |
| CHECK constraints | V1 | chk_deferred_needs_customer_and_due_date, chk_payment_single_target |
| UNIQUE | V1 | sales.idempotency_token, vehicles.plate_no |
| Indexes | V1 section 9 | idx_products_name on lower(name) (expression index), idx_sales_open_deferred (partial index with WHERE) |
| Normalisation | V1 | Third normal form, with one deliberate copy: sale_items.unit_cost_at_sale |
| Sequences | V2 | seq_receipt_no with next_receipt_no() used as a column DEFAULT |
| Stored functions (PL/pgSQL) | V2 | process_sale, receive_batch, calculate_batch_cost, cancel_sale, adjust_stock |
| Triggers | V2 | trg_stock_movement_guard, trg_payments_before, trg_products_price_audit |
| Transactions and row locks | V2 | SELECT ... FOR UPDATE in stock_movement_guard and process_sale |
| Custom errors | V2 | RAISE EXCEPTION ... USING ERRCODE = 'AX001' |
| JSONB | V2 | process_sale takes the cart as a JSONB array |
| Views | V3 | v_stock_status, v_debtors, v_open_sales_aging |
| JOIN, GROUP BY, aggregates | V3 | v_profit_by_product |
| FILTER on aggregates | V3 | v_daily_sales: SUM(revenue) FILTER (WHERE payment_type = 'CASH') |
| Window function | V3 | v_top_products: RANK() OVER (ORDER BY ...) |
| CASE | V3 | stock_status and aging_bucket |
| Date arithmetic | V3 | CURRENT_DATE - due_date |
| DO blocks and temporary functions | V4 | pg_temp functions used while loading sample data |
| Subquery, NOT EXISTS | docs/DEMO_QUERIES.sql | Customers who never bought |

The error codes: AX001 not enough stock, AX002 credit limit exceeded, AX003 payment problem, AX004 record locked or in the wrong state, AX005 operation not allowed, AX006 invalid input.

### 8.3 Flyway

Flyway runs the files in db/migration in order, once, and records each one with a checksum in the table flyway_schema_history. On start it validates that applied files were not changed. Rule: never edit a migration that has already run. Add V5 instead. This is how a new machine gets exactly the same database.

## 9. Viewing the database

### 9.1 Connection details

| Field | Value |
|---|---|
| Server | PostgreSQL 18.6 |
| Host | localhost |
| Port | 5434 (not the default 5432) |
| Database | autoxpress |
| User | autoxpress |
| Password | autoxpress_dev (development only) |

The application reads the same values from src/main/resources/application-dev.yml.

### 9.2 DBeaver

Open the autoxpress connection. Tables are under Databases, autoxpress, Schemas, public, Tables. Double-click a table, then the Data tab, to see rows. Right-click public and choose View Diagram for the ERD. Views and Functions are in their own folders. Press Ctrl+] for a SQL editor and Ctrl+Enter to run a statement. docs/DEMO_QUERIES.sql holds 13 ready-made queries.

### 9.3 psql in the terminal

    PGPASSWORD=autoxpress_dev psql -h localhost -p 5434 -U autoxpress -d autoxpress -P pager=off

| Command | Shows |
|---|---|
| \dt | Tables |
| \d products | One table with columns, constraints, indexes and triggers |
| \dv | Views |
| \df | Functions |
| \x | Switch to vertical display for wide rows |
| \q | Leave |

### 9.4 Quick checks

    SELECT count(*) FROM products;
    SELECT * FROM v_debtors;
    SELECT * FROM flyway_schema_history;
    SELECT username, action, created_at FROM audit_log ORDER BY id DESC LIMIT 10;

### 9.5 Showing that data is not hard-coded

The demo rows exist only in V4__sample_data.sql. No Java file or page contains a customer or product. Add a customer in the application, then find the new row in the customers table in DBeaver.

## 10. Developer demo script (about 12 minutes)

| Min | What you do | What you say |
|---|---|---|
| 0:00 | Terminal: java -version, mvn -v | Java 21 and Maven build the project |
| 0:30 | VS Code: expand the src folder | Layers: controller, service, repository, entity, dto. Templates and SQL under resources |
| 2:00 | Open pom.xml | Parent gives versions. Starters bring web, security, JPA, validation, Thymeleaf. Flyway for migrations. POI and OpenPDF for exports |
| 3:00 | Open application.yml and application-dev.yml | Port, profile, ddl-auto validate, database address with an environment override |
| 4:00 | DBeaver: tables, data, diagram, one view, one function | 17 tables, 11 views. The rules are triggers and functions |
| 6:00 | Open V2__logic.sql, find stock_movement_guard | Row lock, check quantity, raise AX001. Two cashiers cannot sell the last tire |
| 7:00 | Open SaleController, then SaleService.create | Controller validates. Service calls process_sale. DbErrors turns database errors into friendly text |
| 8:30 | Open SecurityConfig | URL rules per role, BCrypt, CSRF, session timeout, logout to the home page |
| 9:30 | Terminal: mvn test | 29 tests: rules, lockout, passwords, permissions |
| 10:30 | Show git log --oneline and the GitHub page | History, small commits, docs folder, ERD drawn by GitHub |
| 11:30 | Optional: mvn clean package -DskipTests, then show target/*.jar | One runnable file, java -jar runs it |

If you only have two minutes: say the 60 second summary in section 1, show the project tree, show V2 and SaleService.

## 11. Questions and answers

**Java**

1. Why Java and Spring Boot? Java is strongly typed and widely used for business systems. Spring Boot removes most setup, gives security, data access and testing in one consistent framework.
2. Why BigDecimal for money? double cannot represent most decimals exactly, so totals drift. BigDecimal is exact.
3. What is dependency injection? Spring creates our objects and passes them in through constructors, so classes do not create their own collaborators. It makes code testable, since a test can pass a fake.
4. What does Lombok do? It writes getters and setters during compilation. The source stays short and the compiled class has the methods.
5. What is a DTO and why use one? A plain object for form data with validation rules. It keeps the entity, and fields like the password hash, away from the browser.
6. Why custom exceptions? BusinessException means a rule was broken and the message is safe for users. Other exceptions are technical and show the error page.
7. What are interfaces used for here? Spring Security and Spring MVC define interfaces such as UserDetails and HandlerInterceptor. We implement them and Spring calls our code.

**Spring Boot**

8. What does @SpringBootApplication do? It combines three things: configuration, auto-configuration and component scanning.
9. What is auto-configuration? Spring Boot looks at what libraries are present and sets them up with sensible defaults, which we override in application.yml.
10. What is an embedded server? Tomcat runs inside our program, so there is no separate install. mvn spring-boot:run or java -jar starts everything.
11. What is a profile? A named set of settings. Our active profile is dev.
12. Controller, service, repository: why separate them? Each has one job. Controllers handle the web, services hold business rules and transactions, repositories talk to data. Changes in one do not spread.
13. What does @Transactional do? The whole method is one database transaction. If it throws, everything is rolled back.
14. What is post, redirect, get? After a successful POST we redirect to a GET page, so refreshing the browser does not repeat the action.
15. What is open-in-view and why false? It keeps a database session open while pages render, which hides slow queries. We turned it off and fetch what we need in the service.
16. Why validate on the server when the browser can check? Browsers can be bypassed. Server validation is the one that counts.

**Security**

17. How are passwords stored? As BCrypt hashes with a random salt. Nobody can read them back, which is why reset exists.
18. What is CSRF and how do you stop it? A malicious site tricking your browser into posting a form. Spring Security requires a secret token on every POST. Thymeleaf adds it to forms. Tests prove a form without it is refused.
19. How do roles work? A role becomes an authority like ROLE_CASHIER. SecurityConfig lists which authority may open which URL. @PreAuthorize protects single methods.
20. What stops brute force? 5 wrong passwords lock the account for 15 minutes. Every attempt is written to the audit log.
21. What about SQL injection? We never join user text into SQL. JPA and JdbcTemplate use parameters. Report SQL is fixed text.
22. How are uploads protected? Only JPG, PNG and WEBP, random file names, a 5 MB limit, and files are served only to signed-in users.

**SQL and database**

23. Why PostgreSQL? Free, strong standards support, triggers, functions, JSONB, window functions and partial indexes, all of which we use.
24. Why put rules in the database? They hold for every program that touches the data and cannot be bypassed by a bug or a second application. The application only shows the message.
25. How do you stop two cashiers selling the last tire? The stock trigger locks the product row with FOR UPDATE, then checks the quantity. The second transaction waits, then sees no stock.
26. How do you stop a double click making two sales? Each form has a one-time token with a unique constraint. The same token returns the same sale. The button also disables itself.
27. What is landed cost? Unit price plus a fair share of freight, customs and other costs, shared by value.
28. What is weighted average cost? (old units times old cost plus new units times new cost) divided by total units.
29. Why copy the cost into sale_items? So the profit of past sales does not change when costs change later. It is a deliberate exception to normalisation.
30. What is Flyway for? Versioned, repeatable database changes. Never edit an applied script, add a new one.
31. View versus table? A view is a saved query. It stores no data and is always current.
32. Why can records not be deleted? Stock movements and payments are history. A mistake is fixed with a new record such as a cancel or a return.

**Build, testing, tools**

33. What does Maven do? Downloads dependencies from Maven Central into ~/.m2, compiles, runs tests and packages. pom.xml is its instruction file.
34. How did you test? 29 automated tests plus written manual scripts per module and a defect log (docs/TESTING.md). The integration tests use the real database inside a transaction that is rolled back.
35. What would you improve? A stock adjustment screen, SMS reminders for debts, a payment provider integration, a backup button, partial returns, more automated tests for the clinic.

## 12. Honest limitations

No live mobile money integration. No stock adjustment screen yet (the database function exists and is tested). No backup button, only a script. One branch and one currency. Clinic and report pages are covered by manual tests, not automated ones. Say these plainly. Knowing your limits is part of a good defence.
