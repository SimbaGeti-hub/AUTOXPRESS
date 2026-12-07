package com.autoxpress.service;

import com.autoxpress.dto.BatchForm;
import com.autoxpress.dto.BatchItemForm;
import com.autoxpress.exception.BusinessException;
import com.autoxpress.exception.ResourceNotFoundException;
import com.autoxpress.security.AppUserDetails;
import com.autoxpress.util.DbErrors;
import com.autoxpress.util.Text;
import java.math.BigDecimal;
import java.sql.Date;
import java.util.LinkedHashMap;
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
public class BatchService {

    private static final int PAGE_SIZE = 10;

    private static final String FILTER = "(batch_no ILIKE ? OR supplier ILIKE ? OR country_of_origin ILIKE ?) "
            + "AND (CAST(? AS text) = 'all' OR status = ?)";

    private final JdbcTemplate jdbc;
    private final AuditService audit;

    public BatchService(JdbcTemplate jdbc, AuditService audit) {
        this.jdbc = jdbc;
        this.audit = audit;
    }

    public Page<Map<String, Object>> search(String q, String status, int page) {
        String cleanStatus = "DRAFT".equals(status) || "RECEIVED".equals(status) ? status : "all";
        String like = "%" + (q == null ? "" : q.trim()) + "%";
        int p = Math.max(page, 0);
        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM v_batch_summary WHERE " + FILTER,
                Long.class, like, like, like, cleanStatus, cleanStatus);
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT * FROM v_batch_summary WHERE " + FILTER + " ORDER BY batch_id DESC LIMIT ? OFFSET ?",
                like, like, like, cleanStatus, cleanStatus, PAGE_SIZE, p * PAGE_SIZE);
        return new PageImpl<>(rows, PageRequest.of(p, PAGE_SIZE), total == null ? 0 : total);
    }

    public Map<String, Object> header(Long id) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT b.id, b.batch_no, b.status, b.supplier_id, b.import_date, b.invoice_no, b.country_of_origin, "
                + "b.freight_cost, b.customs_cost, b.other_costs, b.notes, b.received_at, "
                + "su.name AS supplier, u.full_name AS created_by_name, "
                + "s.lines, s.units, s.goods_cost, s.extra_costs, s.total_landed_cost, s.expected_revenue, s.expected_profit "
                + "FROM import_batches b "
                + "JOIN suppliers su ON su.id = b.supplier_id "
                + "JOIN users u ON u.id = b.created_by "
                + "JOIN v_batch_summary s ON s.batch_id = b.id WHERE b.id = ?", id);
        if (rows.isEmpty()) {
            throw new ResourceNotFoundException("Batch not found");
        }
        return rows.get(0);
    }

    public List<Map<String, Object>> items(Long id) {
        return jdbc.queryForList(
                "SELECT bi.id, p.sku, p.name, bi.quantity, bi.unit_cost, bi.landed_unit_cost, bi.resale_price, bi.dot_code, "
                + "bi.quantity * bi.landed_unit_cost AS line_cost "
                + "FROM batch_items bi JOIN products p ON p.id = bi.product_id WHERE bi.batch_id = ? ORDER BY bi.id", id);
    }

    public List<Map<String, Object>> suppliers() {
        return jdbc.queryForList("SELECT id, name, country FROM suppliers WHERE active ORDER BY name");
    }

    public List<Map<String, Object>> products() {
        return jdbc.queryForList("SELECT id, sku, name, resale_price FROM products WHERE active ORDER BY name");
    }

    public BatchForm editableForm(Long id) {
        Map<String, Object> h = header(id);
        if ("DRAFT".equals(h.get("status")) == false) {
            throw new BusinessException("A received batch can no longer be edited.");
        }
        BatchForm f = new BatchForm();
        f.setId(id);
        f.setSupplierId(((Number) h.get("supplier_id")).longValue());
        f.setCountryOfOrigin((String) h.get("country_of_origin"));
        f.setImportDate(((Date) h.get("import_date")).toLocalDate());
        f.setInvoiceNo((String) h.get("invoice_no"));
        f.setFreightCost((BigDecimal) h.get("freight_cost"));
        f.setCustomsCost((BigDecimal) h.get("customs_cost"));
        f.setOtherCosts((BigDecimal) h.get("other_costs"));
        f.setNotes((String) h.get("notes"));
        return f;
    }

    @Transactional
    public Long create(BatchForm f, AppUserDetails actor) {
        requireActiveSupplier(f.getSupplierId());
        Long id = jdbc.queryForObject(
                "INSERT INTO import_batches (supplier_id, country_of_origin, import_date, invoice_no, "
                + "freight_cost, customs_cost, other_costs, notes, created_by) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id",
                Long.class, f.getSupplierId(), f.getCountryOfOrigin().trim(), Date.valueOf(f.getImportDate()),
                Text.blankToNull(f.getInvoiceNo()), f.getFreightCost(), f.getCustomsCost(), f.getOtherCosts(),
                Text.blankToNull(f.getNotes()), actor.getId());
        audit.log(actor.getId(), actor.getUsername(), "BATCH_CREATED", "import_batches", id,
                detail("supplier_id", f.getSupplierId()), null);
        return id;
    }

    @Transactional
    public void update(Long id, BatchForm f, AppUserDetails actor) {
        requireActiveSupplier(f.getSupplierId());
        int changed = jdbc.update(
                "UPDATE import_batches SET supplier_id = ?, country_of_origin = ?, import_date = ?, invoice_no = ?, "
                + "freight_cost = ?, customs_cost = ?, other_costs = ?, notes = ? WHERE id = ? AND status = 'DRAFT'",
                f.getSupplierId(), f.getCountryOfOrigin().trim(), Date.valueOf(f.getImportDate()),
                Text.blankToNull(f.getInvoiceNo()), f.getFreightCost(), f.getCustomsCost(), f.getOtherCosts(),
                Text.blankToNull(f.getNotes()), id);
        if (changed == 0) {
            throw new BusinessException("Only a draft batch can be edited.");
        }
        recalculate(id);
        audit.log(actor.getId(), actor.getUsername(), "BATCH_UPDATED", "import_batches", id, null, null);
    }

    @Transactional
    public void addItem(Long batchId, BatchItemForm f, AppUserDetails actor) {
        requireDraft(batchId);
        Integer active = jdbc.queryForObject("SELECT COUNT(*) FROM products WHERE id = ? AND active", Integer.class, f.getProductId());
        if (active == null || active == 0) {
            throw new BusinessException("That product is not available. Choose an active product.");
        }
        Integer already = jdbc.queryForObject("SELECT COUNT(*) FROM batch_items WHERE batch_id = ? AND product_id = ?",
                Integer.class, batchId, f.getProductId());
        if (already != null && already > 0) {
            throw new BusinessException("This product is already on the batch. Remove it first if you want to change it.");
        }
        try {
            jdbc.update("INSERT INTO batch_items (batch_id, product_id, quantity, unit_cost, resale_price, dot_code) "
                    + "VALUES (?, ?, ?, ?, ?, ?)", batchId, f.getProductId(), f.getQuantity(), f.getUnitCost(),
                    f.getResalePrice(), Text.blankToNull(f.getDotCode()));
            recalculate(batchId);
        } catch (DataAccessException e) {
            throw translate(e);
        }
        audit.log(actor.getId(), actor.getUsername(), "BATCH_ITEM_ADDED", "import_batches", batchId,
                detail("product_id", f.getProductId()), null);
    }

    @Transactional
    public void removeItem(Long batchId, Long itemId, AppUserDetails actor) {
        requireDraft(batchId);
        int removed = jdbc.update("DELETE FROM batch_items WHERE id = ? AND batch_id = ?", itemId, batchId);
        if (removed == 0) {
            throw new ResourceNotFoundException("Item not found");
        }
        recalculate(batchId);
        audit.log(actor.getId(), actor.getUsername(), "BATCH_ITEM_REMOVED", "import_batches", batchId, null, null);
    }

    @Transactional
    public void receive(Long batchId, AppUserDetails actor) {
        try {
            jdbc.queryForObject("SELECT set_config('app.current_user', ?, true)", String.class, actor.getUsername());
            callVoid("SELECT receive_batch(?, ?)", batchId, actor.getId());
        } catch (DataAccessException e) {
            throw translate(e);
        }
        audit.log(actor.getId(), actor.getUsername(), "BATCH_RECEIVED", "import_batches", batchId, null, null);
    }

    @Transactional
    public void deleteDraft(Long batchId, AppUserDetails actor) {
        requireDraft(batchId);
        jdbc.update("DELETE FROM batch_items WHERE batch_id = ?", batchId);
        jdbc.update("DELETE FROM import_batches WHERE id = ? AND status = 'DRAFT'", batchId);
        audit.log(actor.getId(), actor.getUsername(), "BATCH_DELETED", "import_batches", batchId, null, null);
    }

    private void requireActiveSupplier(Long supplierId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM suppliers WHERE id = ? AND active", Integer.class, supplierId);
        if (n == null || n == 0) {
            throw new BusinessException("Choose an active supplier.");
        }
    }

    private void requireDraft(Long batchId) {
        List<String> status = jdbc.queryForList("SELECT status FROM import_batches WHERE id = ?", String.class, batchId);
        if (status.isEmpty()) {
            throw new ResourceNotFoundException("Batch not found");
        }
        if ("DRAFT".equals(status.get(0)) == false) {
            throw new BusinessException("This batch is already received and can no longer be changed.");
        }
    }

    private void recalculate(Long batchId) {
        callVoid("SELECT calculate_batch_cost(?)", batchId);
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

    private RuntimeException translate(DataAccessException e) {
        String message = DbErrors.businessMessage(e);
        return message == null ? e : new BusinessException(message);
    }

    private Map<String, Object> detail(String key, Object value) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put(key, value);
        return m;
    }
}
