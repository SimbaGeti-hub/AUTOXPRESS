package com.autoxpress.service;

import com.autoxpress.dto.SupplierForm;
import com.autoxpress.entity.Supplier;
import com.autoxpress.exception.ResourceNotFoundException;
import com.autoxpress.repository.SupplierRepository;
import com.autoxpress.security.AppUserDetails;
import com.autoxpress.util.Text;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SupplierService {

    private static final int PAGE_SIZE = 10;

    private final SupplierRepository suppliers;
    private final AuditService audit;

    public SupplierService(SupplierRepository suppliers, AuditService audit) {
        this.suppliers = suppliers;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public Page<Supplier> search(String q, String status, int page) {
        String cleanStatus = "active".equals(status) || "inactive".equals(status) ? status : "all";
        String text = q == null ? "" : q.trim();
        return suppliers.search(text, cleanStatus, PageRequest.of(Math.max(page, 0), PAGE_SIZE, Sort.by("name").ascending()));
    }

    @Transactional(readOnly = true)
    public Supplier get(Long id) {
        return suppliers.findById(id).orElseThrow(() -> new ResourceNotFoundException("Supplier not found"));
    }

    @Transactional(readOnly = true)
    public boolean nameTaken(String name, Long excludeId) {
        String clean = name == null ? "" : name.trim();
        return excludeId == null
                ? suppliers.existsByNameIgnoreCase(clean)
                : suppliers.existsByNameIgnoreCaseAndIdNot(clean, excludeId);
    }

    @Transactional
    public Supplier create(SupplierForm form, AppUserDetails actor) {
        Supplier s = new Supplier();
        apply(form, s);
        suppliers.save(s);
        audit.log(actor.getId(), actor.getUsername(), "SUPPLIER_CREATED", "suppliers", s.getId(), details("name", s.getName()), null);
        return s;
    }

    @Transactional
    public Supplier update(Long id, SupplierForm form, AppUserDetails actor) {
        Supplier s = get(id);
        apply(form, s);
        audit.log(actor.getId(), actor.getUsername(), "SUPPLIER_UPDATED", "suppliers", s.getId(), details("name", s.getName()), null);
        return s;
    }

    @Transactional
    public Supplier setActive(Long id, boolean active, AppUserDetails actor) {
        Supplier s = get(id);
        s.setActive(active);
        audit.log(actor.getId(), actor.getUsername(), active ? "SUPPLIER_ACTIVATED" : "SUPPLIER_DEACTIVATED",
                "suppliers", s.getId(), details("name", s.getName()), null);
        return s;
    }

    private void apply(SupplierForm form, Supplier s) {
        s.setName(form.getName().trim());
        s.setCountry(form.getCountry().trim());
        s.setContactPerson(Text.blankToNull(form.getContactPerson()));
        s.setPhone(Text.blankToNull(form.getPhone()));
        s.setEmail(Text.blankToNull(form.getEmail()));
        s.setAddress(Text.blankToNull(form.getAddress()));
    }

    private Map<String, Object> details(String key, Object value) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put(key, value);
        return m;
    }
}
