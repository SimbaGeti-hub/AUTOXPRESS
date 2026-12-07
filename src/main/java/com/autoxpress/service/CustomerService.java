package com.autoxpress.service;

import com.autoxpress.dto.CustomerForm;
import com.autoxpress.dto.VehicleForm;
import com.autoxpress.entity.Customer;
import com.autoxpress.entity.Vehicle;
import com.autoxpress.exception.BusinessException;
import com.autoxpress.exception.ResourceNotFoundException;
import com.autoxpress.repository.CustomerRepository;
import com.autoxpress.repository.VehicleRepository;
import com.autoxpress.security.AppUserDetails;
import com.autoxpress.util.Text;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerService {

    private static final int PAGE_SIZE = 10;

    private final CustomerRepository customers;
    private final VehicleRepository vehicles;
    private final JdbcTemplate jdbc;
    private final AuditService audit;

    public CustomerService(CustomerRepository customers, VehicleRepository vehicles,
                           JdbcTemplate jdbc, AuditService audit) {
        this.customers = customers;
        this.vehicles = vehicles;
        this.jdbc = jdbc;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public Page<Customer> search(String q, String type, String status, int page) {
        String cleanType = "INDIVIDUAL".equals(type) || "ORGANIZATION".equals(type) ? type : "all";
        String cleanStatus = "active".equals(status) || "inactive".equals(status) ? status : "all";
        String text = q == null ? "" : q.trim();
        return customers.search(text, cleanType, cleanStatus,
                PageRequest.of(Math.max(page, 0), PAGE_SIZE, Sort.by("name").ascending()));
    }

    @Transactional(readOnly = true)
    public Customer get(Long id) {
        return customers.findById(id).orElseThrow(() -> new ResourceNotFoundException("Customer not found"));
    }

    @Transactional(readOnly = true)
    public List<Vehicle> vehiclesOf(Long customerId) {
        return vehicles.findByCustomerIdOrderByPlateNoAsc(customerId);
    }

    public Map<String, Object> position(Long customerId) {
        return jdbc.queryForMap("SELECT COALESCE(SUM(balance), 0) AS owed, "
                + "COALESCE(SUM(balance) FILTER (WHERE days_overdue > 0), 0) AS overdue "
                + "FROM v_open_sales_aging WHERE customer_id = ?", customerId);
    }

    public List<Map<String, Object>> openSales(Long customerId) {
        return jdbc.queryForList("SELECT receipt_no, sale_date, due_date, total, amount_paid, balance, "
                + "days_overdue, aging_bucket FROM v_open_sales_aging WHERE customer_id = ? ORDER BY due_date",
                customerId);
    }

    @Transactional
    public Customer create(CustomerForm form, AppUserDetails actor) {
        Customer c = new Customer();
        apply(form, c, actor);
        customers.save(c);
        audit.log(actor.getId(), actor.getUsername(), "CUSTOMER_CREATED", "customers", c.getId(), detail("name", c.getName()), null);
        return c;
    }

    @Transactional
    public Customer update(Long id, CustomerForm form, AppUserDetails actor) {
        Customer c = get(id);
        BigDecimal oldLimit = c.getCreditLimit();
        apply(form, c, actor);
        Map<String, Object> d = detail("name", c.getName());
        if (oldLimit.compareTo(c.getCreditLimit()) != 0) {
            d.put("old_credit_limit", oldLimit);
            d.put("new_credit_limit", c.getCreditLimit());
        }
        audit.log(actor.getId(), actor.getUsername(), "CUSTOMER_UPDATED", "customers", c.getId(), d, null);
        return c;
    }

    @Transactional
    public Customer setActive(Long id, boolean active, AppUserDetails actor) {
        Customer c = get(id);
        if (active == false) {
            BigDecimal owed = jdbc.queryForObject(
                    "SELECT COALESCE(SUM(balance), 0) FROM v_open_sales_aging WHERE customer_id = ?",
                    BigDecimal.class, id);
            if (owed != null && owed.signum() > 0) {
                throw new BusinessException(c.getName() + " still owes UGX " + owed.stripTrailingZeros().toPlainString()
                        + " and cannot be deactivated until the balance is cleared.");
            }
        }
        c.setActive(active);
        audit.log(actor.getId(), actor.getUsername(), active ? "CUSTOMER_ACTIVATED" : "CUSTOMER_DEACTIVATED",
                "customers", c.getId(), detail("name", c.getName()), null);
        return c;
    }

    @Transactional(readOnly = true)
    public boolean plateTaken(String plate) {
        return vehicles.existsByPlateNoIgnoreCase(cleanPlate(plate));
    }

    @Transactional
    public Vehicle addVehicle(Long customerId, VehicleForm form, AppUserDetails actor) {
        Customer c = get(customerId);
        Vehicle v = new Vehicle();
        v.setCustomer(c);
        v.setPlateNo(cleanPlate(form.getPlateNo()));
        v.setMake(Text.blankToNull(form.getMake()));
        v.setModel(Text.blankToNull(form.getModel()));
        v.setYear(form.getYear());
        vehicles.save(v);
        audit.log(actor.getId(), actor.getUsername(), "VEHICLE_ADDED", "vehicles", v.getId(), detail("plate", v.getPlateNo()), null);
        return v;
    }

    @Transactional
    public void removeVehicle(Long customerId, Long vehicleId, AppUserDetails actor) {
        Vehicle v = vehicles.findById(vehicleId)
                .filter(x -> x.getCustomer().getId().equals(customerId))
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found"));
        Integer jobs = jdbc.queryForObject("SELECT COUNT(*) FROM clinic_jobs WHERE vehicle_id = ?", Integer.class, vehicleId);
        if (jobs != null && jobs > 0) {
            throw new BusinessException("Vehicle " + v.getPlateNo() + " has tire clinic history and cannot be removed.");
        }
        vehicles.delete(v);
        audit.log(actor.getId(), actor.getUsername(), "VEHICLE_REMOVED", "vehicles", vehicleId, detail("plate", v.getPlateNo()), null);
    }

    private void apply(CustomerForm form, Customer c, AppUserDetails actor) {
        c.setCustomerType(form.getCustomerType());
        c.setName(form.getName().trim());
        c.setContactPerson(Text.blankToNull(form.getContactPerson()));
        c.setPhone(form.getPhone().trim());
        c.setEmail(Text.blankToNull(form.getEmail()));
        c.setAddress(Text.blankToNull(form.getAddress()));
        boolean canSetLimit = "ADMIN".equals(actor.getRoleName()) || "MANAGER".equals(actor.getRoleName());
        if (canSetLimit && form.getCreditLimit() != null) {
            c.setCreditLimit(form.getCreditLimit());
        }
    }

    private String cleanPlate(String plate) {
        return plate == null ? "" : plate.trim().replaceAll("\\s+", " ").toUpperCase();
    }

    private Map<String, Object> detail(String key, Object value) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put(key, value);
        return m;
    }
}
