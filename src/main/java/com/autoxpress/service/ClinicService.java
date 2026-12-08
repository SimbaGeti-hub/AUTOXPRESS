package com.autoxpress.service;

import com.autoxpress.dto.ClinicItemForm;
import com.autoxpress.dto.ClinicJobForm;
import com.autoxpress.dto.PaymentForm;
import com.autoxpress.exception.BusinessException;
import com.autoxpress.exception.ResourceNotFoundException;
import com.autoxpress.security.AppUserDetails;
import com.autoxpress.util.DbErrors;
import com.autoxpress.util.Text;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ClinicService {

    private static final int PAGE_SIZE = 10;

    private static final String FROM = "FROM clinic_jobs j "
            + "LEFT JOIN customers c ON c.id = j.customer_id "
            + "LEFT JOIN vehicles v ON v.id = j.vehicle_id "
            + "LEFT JOIN users m ON m.id = j.mechanic_id WHERE ";

    private static final String FILTER = "(j.job_no ILIKE ? OR COALESCE(c.name, '') ILIKE ? OR COALESCE(v.plate_no, '') ILIKE ?) "
            + "AND (CAST(? AS text) = 'all' OR j.status = ?) "
            + "AND (CAST(? AS bigint) = 0 OR j.mechanic_id = ?)";

    private final JdbcTemplate jdbc;
    private final AuditService audit;

    public ClinicService(JdbcTemplate jdbc, AuditService audit) {
        this.jdbc = jdbc;
        this.audit = audit;
    }

    public static boolean isMechanic(AppUserDetails user) {
        return "MECHANIC".equals(user.getRoleName());
    }

    public Page<Map<String, Object>> search(String q, String status, int page, AppUserDetails actor) {
        String cleanStatus = List.of("OPEN", "IN_PROGRESS", "COMPLETED", "CANCELLED").contains(status) ? status : "all";
        String like = "%" + (q == null ? "" : q.trim()) + "%";
        long mechanicId = isMechanic(actor) ? actor.getId() : 0L;
        int p = Math.max(page, 0);
        Long total = jdbc.queryForObject("SELECT COUNT(*) " + FROM + FILTER, Long.class,
                like, like, like, cleanStatus, cleanStatus, mechanicId, mechanicId);
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT j.id, j.job_no, j.status, j.opened_at, j.total, j.amount_paid, j.total - j.amount_paid AS balance, "
                + "COALESCE(c.name, 'Walk in customer') AS customer_name, v.plate_no, m.full_name AS mechanic "
                + FROM + FILTER + " ORDER BY j.id DESC LIMIT ? OFFSET ?",
                like, like, like, cleanStatus, cleanStatus, mechanicId, mechanicId, PAGE_SIZE, p * PAGE_SIZE);
        return new PageImpl<>(rows, PageRequest.of(p, PAGE_SIZE), total == null ? 0 : total);
    }

    public Map<String, Object> header(Long id, AppUserDetails actor) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT j.id, j.job_no, j.status, j.problem_description, j.total, j.amount_paid, "
                + "j.total - j.amount_paid AS balance, j.opened_at, j.completed_at, j.customer_id, j.mechanic_id, "
                + "COALESCE(c.name, 'Walk in customer') AS customer_name, c.phone, "
                + "v.plate_no, v.make, v.model, m.full_name AS mechanic, cr.full_name AS created_by_name "
                + "FROM clinic_jobs j LEFT JOIN customers c ON c.id = j.customer_id "
                + "LEFT JOIN vehicles v ON v.id = j.vehicle_id "
                + "LEFT JOIN users m ON m.id = j.mechanic_id "
                + "JOIN users cr ON cr.id = j.created_by WHERE j.id = ?", id);
        if (rows.isEmpty()) {
            throw new ResourceNotFoundException("Job not found");
        }
        Map<String, Object> job = rows.get(0);
        if (isMechanic(actor)) {
            Object assigned = job.get("mechanic_id");
            if (assigned == null || ((Number) assigned).longValue() != actor.getId()) {
                throw new AccessDeniedException("This job is assigned to another mechanic");
            }
        }
        return job;
    }

    public List<Map<String, Object>> items(Long id) {
        return jdbc.queryForList("SELECT id, item_type, description, quantity, unit_price, line_total "
                + "FROM clinic_job_items WHERE job_id = ? ORDER BY id", id);
    }

    public List<Map<String, Object>> payments(Long id) {
        return jdbc.queryForList("SELECT py.paid_at, py.amount, py.method, py.reference, u.full_name AS received_by "
                + "FROM payments py JOIN users u ON u.id = py.received_by WHERE py.clinic_job_id = ? ORDER BY py.id", id);
    }

    public List<Map<String, Object>> services() {
        return jdbc.queryForList("SELECT id, name, standard_price AS price FROM clinic_services WHERE active ORDER BY name");
    }

    public List<Map<String, Object>> parts() {
        return jdbc.queryForList("SELECT id, sku, name, quantity_on_hand AS stock, resale_price AS price "
                + "FROM products WHERE active AND quantity_on_hand > 0 ORDER BY name");
    }

    public List<Map<String, Object>> mechanics() {
        return jdbc.queryForList("SELECT u.id, u.full_name FROM users u JOIN roles r ON r.id = u.role_id "
                + "WHERE r.name = 'MECHANIC' AND u.active ORDER BY u.full_name");
    }

    public List<Map<String, Object>> customers() {
        return jdbc.queryForList("SELECT id, name, phone FROM customers WHERE active ORDER BY name");
    }

    public List<Map<String, Object>> vehicles() {
        return jdbc.queryForList("SELECT id, customer_id, plate_no, make, model FROM vehicles ORDER BY plate_no");
    }

    @Transactional
    public Long create(ClinicJobForm f, AppUserDetails actor) {
        if (f.getVehicleId() != null && f.getCustomerId() == null) {
            throw new BusinessException("Choose the customer who owns the vehicle.");
        }
        if (f.getCustomerId() != null) {
            Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM customers WHERE id = ? AND active",
                    Integer.class, f.getCustomerId());
            if (n == null || n == 0) {
                throw new BusinessException("Choose an active customer.");
            }
        }
        if (f.getVehicleId() != null) {
            Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM vehicles WHERE id = ? AND customer_id = ?",
                    Integer.class, f.getVehicleId(), f.getCustomerId());
            if (n == null || n == 0) {
                throw new BusinessException("That vehicle does not belong to the chosen customer.");
            }
        }
        Integer mechanic = jdbc.queryForObject("SELECT COUNT(*) FROM users u JOIN roles r ON r.id = u.role_id "
                + "WHERE u.id = ? AND u.active AND r.name = 'MECHANIC'", Integer.class, f.getMechanicId());
        if (mechanic == null || mechanic == 0) {
            throw new BusinessException("Choose an active mechanic.");
        }
        Long id = jdbc.queryForObject(
                "INSERT INTO clinic_jobs (customer_id, vehicle_id, mechanic_id, problem_description, created_by) "
                + "VALUES (?, ?, ?, ?, ?) RETURNING id",
                Long.class, f.getCustomerId(), f.getVehicleId(), f.getMechanicId(),
                f.getProblemDescription().trim(), actor.getId());
        audit.log(actor.getId(), actor.getUsername(), "CLINIC_JOB_CREATED", "clinic_jobs", id, null, null);
        return id;
    }

    @Transactional
    public void addItem(Long jobId, ClinicItemForm f, AppUserDetails actor) {
        requireWorkable(header(jobId, actor));
        try {
            if ("SERVICE".equals(f.getItemType())) {
                if (f.getServiceId() == null) {
                    throw new BusinessException("Choose a service.");
                }
                List<Map<String, Object>> rows = jdbc.queryForList(
                        "SELECT name, standard_price FROM clinic_services WHERE id = ? AND active", f.getServiceId());
                if (rows.isEmpty()) {
                    throw new BusinessException("That service is not available.");
                }
                jdbc.update("INSERT INTO clinic_job_items (job_id, item_type, service_id, description, quantity, unit_price) "
                        + "VALUES (?, 'SERVICE', ?, ?, ?, ?)", jobId, f.getServiceId(),
                        rows.get(0).get("name"), f.getQuantity(), (BigDecimal) rows.get(0).get("standard_price"));
            } else {
                if (f.getProductId() == null) {
                    throw new BusinessException("Choose a part.");
                }
                List<Map<String, Object>> rows = jdbc.queryForList(
                        "SELECT name, resale_price FROM products WHERE id = ? AND active", f.getProductId());
                if (rows.isEmpty()) {
                    throw new BusinessException("That part is not available.");
                }
                jdbc.update("INSERT INTO clinic_job_items (job_id, item_type, product_id, description, quantity, unit_price) "
                        + "VALUES (?, 'PART', ?, ?, ?, ?)", jobId, f.getProductId(),
                        rows.get(0).get("name"), f.getQuantity(), (BigDecimal) rows.get(0).get("resale_price"));
            }
        } catch (DataAccessException e) {
            throw translate(e);
        }
        audit.log(actor.getId(), actor.getUsername(), "CLINIC_ITEM_ADDED", "clinic_jobs", jobId, null, null);
    }

    @Transactional
    public void removeItem(Long jobId, Long itemId, AppUserDetails actor) {
        requireWorkable(header(jobId, actor));
        try {
            int removed = jdbc.update("DELETE FROM clinic_job_items WHERE id = ? AND job_id = ?", itemId, jobId);
            if (removed == 0) {
                throw new ResourceNotFoundException("Item not found");
            }
        } catch (DataIntegrityViolationException e) {
            String message = DbErrors.businessMessage(e);
            throw new BusinessException(message != null ? message
                    : "This item cannot be removed because the payments already recorded would be more than the new total.");
        } catch (DataAccessException e) {
            throw translate(e);
        }
        audit.log(actor.getId(), actor.getUsername(), "CLINIC_ITEM_REMOVED", "clinic_jobs", jobId, null, null);
    }

    @Transactional
    public void start(Long jobId, AppUserDetails actor) {
        Map<String, Object> job = header(jobId, actor);
        if ("OPEN".equals(job.get("status")) == false) {
            throw new BusinessException("Only an open job can be started.");
        }
        jdbc.update("UPDATE clinic_jobs SET status = 'IN_PROGRESS' WHERE id = ? AND status = 'OPEN'", jobId);
        audit.log(actor.getId(), actor.getUsername(), "CLINIC_JOB_STARTED", "clinic_jobs", jobId, null, null);
    }

    @Transactional
    public void complete(Long jobId, AppUserDetails actor) {
        requireWorkable(header(jobId, actor));
        Integer items = jdbc.queryForObject("SELECT COUNT(*) FROM clinic_job_items WHERE job_id = ?", Integer.class, jobId);
        if (items == null || items == 0) {
            throw new BusinessException("Add at least one service or part before completing the job.");
        }
        try {
            jdbc.update("UPDATE clinic_jobs SET status = 'COMPLETED' WHERE id = ?", jobId);
        } catch (DataAccessException e) {
            throw translate(e);
        }
        audit.log(actor.getId(), actor.getUsername(), "CLINIC_JOB_COMPLETED", "clinic_jobs", jobId, null, null);
    }

    @Transactional
    public void cancel(Long jobId, String reason, AppUserDetails actor) {
        Map<String, Object> job = requireWorkable(header(jobId, actor));
        if (reason == null || reason.isBlank()) {
            throw new BusinessException("A reason is required to cancel a job.");
        }
        if (((BigDecimal) job.get("amount_paid")).signum() > 0) {
            throw new BusinessException("Payments were already recorded on this job, so it cannot be cancelled. Complete it instead.");
        }
        try {
            jdbc.update("UPDATE clinic_jobs SET status = 'CANCELLED', "
                    + "problem_description = COALESCE(problem_description || ' | ', '') || 'Cancelled: ' || ? WHERE id = ?",
                    reason.trim(), jobId);
        } catch (DataAccessException e) {
            throw translate(e);
        }
        audit.log(actor.getId(), actor.getUsername(), "CLINIC_JOB_CANCELLED", "clinic_jobs", jobId, null, null);
    }

    @Transactional
    public void recordPayment(Long jobId, PaymentForm f, AppUserDetails actor) {
        header(jobId, actor);
        try {
            jdbc.queryForObject("SELECT record_clinic_payment(CAST(? AS bigint), CAST(? AS numeric), CAST(? AS varchar), "
                    + "CAST(? AS varchar), CAST(? AS bigint))", Long.class,
                    jobId, f.getAmount(), f.getMethod(), Text.blankToNull(f.getReference()), actor.getId());
        } catch (DataAccessException e) {
            throw translate(e);
        }
        audit.log(actor.getId(), actor.getUsername(), "CLINIC_PAYMENT_RECORDED", "clinic_jobs", jobId, null, null);
    }

    private Map<String, Object> requireWorkable(Map<String, Object> job) {
        Object status = job.get("status");
        if ("OPEN".equals(status) == false && "IN_PROGRESS".equals(status) == false) {
            throw new BusinessException("A completed or cancelled job can no longer be changed.");
        }
        return job;
    }

    private RuntimeException translate(DataAccessException e) {
        String message = DbErrors.businessMessage(e);
        return message == null ? e : new BusinessException(message);
    }
}
