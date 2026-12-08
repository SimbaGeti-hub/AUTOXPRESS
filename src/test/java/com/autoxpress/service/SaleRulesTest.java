package com.autoxpress.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.autoxpress.dto.BatchForm;
import com.autoxpress.dto.BatchItemForm;
import com.autoxpress.dto.PaymentForm;
import com.autoxpress.dto.SaleForm;
import com.autoxpress.entity.Role;
import com.autoxpress.entity.User;
import com.autoxpress.exception.BusinessException;
import com.autoxpress.security.AppUserDetails;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementCallback;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tests the business rules of stock, sales, credit, payments and imports.
 * Each test creates its own product and customer and is rolled back at the end,
 * so the sample data is not touched.
 */
@SpringBootTest
@Transactional
class SaleRulesTest {

    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private SaleService sales;
    @Autowired
    private BatchService batches;

    private AppUserDetails cashier;
    private AppUserDetails manager;
    private long productId;

    @BeforeEach
    void setUp() {
        cashier = actor("cashier1", "CASHIER");
        manager = actor("manager", "MANAGER");
        Integer categoryId = jdbc.queryForObject("SELECT id FROM categories ORDER BY id LIMIT 1", Integer.class);
        productId = jdbc.queryForObject("INSERT INTO products (sku, name, category_id, resale_price) "
                + "VALUES ('TEST-SKU-1', 'Test tire', ?, 100000) RETURNING id", Long.class, categoryId);
        callVoid("SELECT adjust_stock(?, ?, ?, ?)", productId, 10, "Opening stock for test", cashier.getId());
    }

    private AppUserDetails actor(String username, String role) {
        Long id = jdbc.queryForObject("SELECT id FROM users WHERE username = ?", Long.class, username);
        Role r = new Role();
        r.setName(role);
        User u = new User();
        u.setUsername(username);
        u.setFullName(username);
        u.setPasswordHash("x");
        u.setRole(r);
        u.setMustChangePassword(false);
        ReflectionTestUtils.setField(u, "id", id);
        return new AppUserDetails(u);
    }

    private void callVoid(String sql, Object... args) {
        jdbc.execute(sql, (PreparedStatementCallback<Void>) ps -> {
            for (int i = 0; i < args.length; i++) {
                ps.setObject(i + 1, args[i]);
            }
            ps.execute();
            return null;
        });
    }

    private int stock() {
        return jdbc.queryForObject("SELECT quantity_on_hand FROM products WHERE id = ?", Integer.class, productId);
    }

    private long customer(String limit) {
        return jdbc.queryForObject("INSERT INTO customers (name, phone, credit_limit) "
                + "VALUES ('Test Customer', '0700 000 000', ?) RETURNING id", Long.class, new BigDecimal(limit));
    }

    private SaleForm form(String paymentType, int quantity, Long customerId) {
        SaleForm f = new SaleForm();
        f.setPaymentType(paymentType);
        f.setCustomerId(customerId);
        f.setItemsJson("[{\"product_id\":" + productId + ",\"quantity\":" + quantity + "}]");
        f.setToken(UUID.randomUUID().toString());
        if ("DEFERRED".equals(paymentType)) {
            f.setDueDate(LocalDate.now().plusDays(30));
        }
        return f;
    }

    private Long deferredSaleOf500000WithFirstPayment100000() {
        SaleForm f = form("DEFERRED", 5, customer("1000000"));
        f.setInitialPayment(new BigDecimal("100000"));
        return sales.create(f, cashier);
    }

    private PaymentForm payment(String amount) {
        PaymentForm p = new PaymentForm();
        p.setAmount(new BigDecimal(amount));
        return p;
    }

    @Test
    void cashSaleDeductsStockAndIsPaidInFull() {
        Long id = sales.create(form("CASH", 4, null), cashier);

        assertThat(stock()).isEqualTo(6);
        Map<String, Object> sale = sales.header(id);
        assertThat((BigDecimal) sale.get("total")).isEqualByComparingTo("400000");
        assertThat((BigDecimal) sale.get("balance")).isEqualByComparingTo("0");
    }

    @Test
    void sellingMoreThanTheStockIsRefused() {
        assertThatThrownBy(() -> sales.create(form("CASH", 11, null), cashier))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("in stock");
    }

    @Test
    void creditSaleAboveTheCreditLimitIsRefused() {
        Long customerId = customer("50000");
        assertThatThrownBy(() -> sales.create(form("DEFERRED", 1, customerId), cashier))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Credit limit");
    }

    @Test
    void creditSaleKeepsTheBalanceAndPaymentsReduceIt() {
        Long id = deferredSaleOf500000WithFirstPayment100000();
        assertThat((BigDecimal) sales.header(id).get("balance")).isEqualByComparingTo("400000");

        sales.recordPayment(id, payment("400000"), cashier);

        assertThat((BigDecimal) sales.header(id).get("balance")).isEqualByComparingTo("0");
    }

    @Test
    void aPaymentLargerThanTheBalanceIsRefused() {
        Long id = deferredSaleOf500000WithFirstPayment100000();

        assertThatThrownBy(() -> sales.recordPayment(id, payment("500000"), cashier))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("exceeds");
    }

    @Test
    void submittingTheSameSaleTwiceCreatesOnlyOneSale() {
        SaleForm f = form("CASH", 1, null);

        Long first = sales.create(f, cashier);
        Long second = sales.create(f, cashier);

        assertThat(second).isEqualTo(first);
        assertThat(stock()).isEqualTo(9);
    }

    @Test
    void cancellingASaleReturnsTheStock() {
        Long id = sales.create(form("CASH", 3, null), cashier);
        assertThat(stock()).isEqualTo(7);

        sales.cancel(id, "Customer changed mind", manager);

        assertThat(stock()).isEqualTo(10);
        assertThat(sales.header(id).get("status")).isEqualTo("CANCELLED");
    }

    @Test
    void importBatchSharesCostsAveragesTheCostAndCannotBeReceivedTwice() {
        Long supplierId = jdbc.queryForObject("SELECT id FROM suppliers WHERE active ORDER BY id LIMIT 1", Long.class);
        BatchForm batch = new BatchForm();
        batch.setSupplierId(supplierId);
        batch.setCountryOfOrigin("Japan");
        batch.setImportDate(LocalDate.now());
        batch.setFreightCost(new BigDecimal("60000"));
        batch.setCustomsCost(new BigDecimal("40000"));
        batch.setOtherCosts(BigDecimal.ZERO);
        Long batchId = batches.create(batch, manager);

        BatchItemForm item = new BatchItemForm();
        item.setProductId(productId);
        item.setQuantity(10);
        item.setUnitCost(new BigDecimal("10000"));
        item.setResalePrice(new BigDecimal("30000"));
        batches.addItem(batchId, item, manager);

        // 10 units cost 100,000 and freight plus customs add 100,000, so each unit lands at 20,000
        BigDecimal landed = (BigDecimal) batches.items(batchId).get(0).get("landed_unit_cost");
        assertThat(landed).isEqualByComparingTo("20000");

        batches.receive(batchId, manager);

        // 10 old units at cost 0 and 10 new units at 20,000 give an average of 10,000
        assertThat(stock()).isEqualTo(20);
        BigDecimal average = jdbc.queryForObject("SELECT average_cost FROM products WHERE id = ?", BigDecimal.class, productId);
        assertThat(average).isEqualByComparingTo("10000");

        assertThatThrownBy(() -> batches.receive(batchId, manager))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("already been received");
    }
}
