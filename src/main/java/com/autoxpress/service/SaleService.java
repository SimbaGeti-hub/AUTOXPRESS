package com.autoxpress.service;

import com.autoxpress.dto.PaymentForm;
import com.autoxpress.dto.SaleForm;
import com.autoxpress.exception.BusinessException;
import com.autoxpress.exception.ResourceNotFoundException;
import com.autoxpress.security.AppUserDetails;
import com.autoxpress.util.DbErrors;
import com.autoxpress.util.Text;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.math.BigDecimal;
import java.sql.Date;
import java.util.List;
import java.util.Map;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementCallback;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SaleService {

    private static final int PAGE_SIZE = 10;

    private static final String FROM = "FROM sales s LEFT JOIN customers c ON c.id = s.customer_id "
            + "JOIN users u ON u.id = s.cashier_id WHERE ";

    private static final String FILTER = "(s.receipt_no ILIKE ? OR COALESCE(c.name, 'Walk in customer') ILIKE ?) "
            + "AND (CAST(? AS text) = 'all' OR s.payment_type = ?) "
            + "AND (CAST(? AS text) = 'all' OR s.status = ?)";

    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final AuditService audit;

    public SaleService(JdbcTemplate jdbc, ObjectMapper mapper, AuditService audit) {
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.audit = audit;
    }

    public static boolean canEditPrice(AppUserDetails user) {
        return "ADMIN".equals(user.getRoleName()) || "MANAGER".equals(user.getRoleName());
    }

    public Page<Map<String, Object>> search(String q, String type, String status, int page) {
        String cleanType = "CASH".equals(type) || "DEFERRED".equals(type) ? type : "all";
        String cleanStatus = "COMPLETED".equals(status) || "CANCELLED".equals(status) ? status : "all";
        String like = "%" + (q == null ? "" : q.trim()) + "%";
        int p = Math.max(page, 0);
        Long total = jdbc.queryForObject("SELECT COUNT(*) " + FROM + FILTER, Long.class,
                like, like, cleanType, cleanType, cleanStatus, cleanStatus);
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT s.id, s.receipt_no, s.sale_date, COALESCE(c.name, 'Walk in customer') AS customer_name, "
                + "s.payment_type, s.total, s.amount_paid, s.total - s.amount_paid AS balance, s.status, "
                + "u.full_name AS cashier " + FROM + FILTER + " ORDER BY s.id DESC LIMIT ? OFFSET ?",
                like, like, cleanType, cleanType, cleanStatus, cleanStatus, PAGE_SIZE, p * PAGE_SIZE);
        return new PageImpl<>(rows, PageRequest.of(p, PAGE_SIZE), total == null ? 0 : total);
    }

    public Map<String, Object> header(Long id) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT s.id, s.receipt_no, s.sale_date, s.payment_type, s.status, s.subtotal, s.discount, s.total, "
                + "s.amount_paid, s.total - s.amount_paid AS balance, s.due_date, s.notes, s.customer_id, "
                + "COALESCE(c.name, 'Walk in customer') AS customer_name, c.phone, u.full_name AS cashier "
                + "FROM sales s LEFT JOIN customers c ON c.id = s.customer_id "
                + "JOIN users u ON u.id = s.cashier_id WHERE s.id = ?", id);
        if (rows.isEmpty()) {
            throw new ResourceNotFoundException("Sale not found");
        }
        return rows.get(0);
    }

    public List<Map<String, Object>> items(Long id) {
        return jdbc.queryForList("SELECT p.sku, p.name, si.quantity, si.unit_price, si.line_total "
                + "FROM sale_items si JOIN products p ON p.id = si.product_id WHERE si.sale_id = ? ORDER BY si.id", id);
    }

    public List<Map<String, Object>> payments(Long id) {
        return jdbc.queryForList("SELECT py.paid_at, py.amount, py.method, py.reference, u.full_name AS received_by "
                + "FROM payments py JOIN users u ON u.id = py.received_by WHERE py.sale_id = ? ORDER BY py.id", id);
    }

    public List<Map<String, Object>> productsForSale() {
        return jdbc.queryForList("SELECT id, sku, name, COALESCE(tire_size, '') AS tire_size, "
                + "quantity_on_hand AS stock, resale_price AS price FROM products WHERE active ORDER BY name");
    }

    public List<Map<String, Object>> customersForSale() {
        return jdbc.queryForList("SELECT c.id, c.name, c.phone, c.credit_limit AS credit_limit, "
                + "COALESCE((SELECT SUM(a.balance) FROM v_open_sales_aging a WHERE a.customer_id = c.id), 0) AS owed "
                + "FROM customers c WHERE c.active ORDER BY c.name");
    }

    @Transactional
    public Long create(SaleForm f, AppUserDetails actor) {
        String items = cleanItems(f.getItemsJson(), canEditPrice(actor));
        boolean deferred = "DEFERRED".equals(f.getPaymentType());
        Date due = deferred && f.getDueDate() != null ? Date.valueOf(f.getDueDate()) : null;
        BigDecimal discount = f.getDiscount() == null ? BigDecimal.ZERO : f.getDiscount();
        BigDecimal first = deferred && f.getInitialPayment() != null ? f.getInitialPayment() : BigDecimal.ZERO;
        try {
            Long id = jdbc.queryForObject(
                    "SELECT process_sale(CAST(? AS bigint), CAST(? AS varchar), CAST(? AS date), CAST(? AS numeric), "
                    + "CAST(? AS bigint), CAST(? AS varchar), CAST(? AS jsonb), CAST(? AS varchar), "
                    + "CAST(? AS numeric), CAST(? AS text))",
                    Long.class, f.getCustomerId(), f.getPaymentType(), due, discount, actor.getId(),
                    Text.blankToNull(f.getToken()), items, f.getPaymentMethod(), first, Text.blankToNull(f.getNotes()));
            audit.log(actor.getId(), actor.getUsername(), "SALE_CREATED", "sales", id, null, null);
            return id;
        } catch (DataAccessException e) {
            throw translate(e);
        }
    }

    @Transactional
    public void recordPayment(Long saleId, PaymentForm f, AppUserDetails actor) {
        try {
            jdbc.queryForObject("SELECT record_payment(CAST(? AS bigint), CAST(? AS numeric), CAST(? AS varchar), "
                    + "CAST(? AS varchar), CAST(? AS bigint))", Long.class,
                    saleId, f.getAmount(), f.getMethod(), Text.blankToNull(f.getReference()), actor.getId());
        } catch (DataAccessException e) {
            throw translate(e);
        }
        audit.log(actor.getId(), actor.getUsername(), "PAYMENT_RECORDED", "sales", saleId, null, null);
    }

    @Transactional
    public void cancel(Long saleId, String reason, AppUserDetails actor) {
        try {
            jdbc.execute("SELECT cancel_sale(CAST(? AS bigint), CAST(? AS bigint), CAST(? AS text))",
                    (PreparedStatementCallback<Void>) ps -> {
                        ps.setLong(1, saleId);
                        ps.setLong(2, actor.getId());
                        ps.setString(3, reason);
                        ps.execute();
                        return null;
                    });
        } catch (DataAccessException e) {
            throw translate(e);
        }
    }

    private String cleanItems(String raw, boolean canEditPrice) {
        JsonNode root;
        try {
            root = mapper.readTree(raw);
        } catch (JsonProcessingException e) {
            throw new BusinessException("The cart could not be read. Please add the products again.");
        }
        if (root == null || root.isArray() == false || root.size() == 0) {
            throw new BusinessException("Add at least one product to the cart.");
        }
        ArrayNode clean = mapper.createArrayNode();
        for (JsonNode n : root) {
            if (n.path("product_id").canConvertToLong() == false || n.path("quantity").canConvertToInt() == false) {
                throw new BusinessException("The cart could not be read. Please add the products again.");
            }
            int qty = n.path("quantity").asInt();
            if (qty < 1) {
                throw new BusinessException("Quantity must be at least 1.");
            }
            ObjectNode line = clean.addObject();
            line.put("product_id", n.path("product_id").asLong());
            line.put("quantity", qty);
            if (canEditPrice && n.path("unit_price").isNumber()) {
                line.put("unit_price", n.path("unit_price").decimalValue());
            }
        }
        return clean.toString();
    }

    private RuntimeException translate(DataAccessException e) {
        String message = DbErrors.businessMessage(e);
        return message == null ? e : new BusinessException(message);
    }
}
