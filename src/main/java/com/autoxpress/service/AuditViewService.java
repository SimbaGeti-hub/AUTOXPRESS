package com.autoxpress.service;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** Reads the audit_log table for the admin screen. */
@Service
public class AuditViewService {

    public static final int PAGE_SIZE = 20;

    private static final String FILTER = "WHERE (CAST(? AS text) = '' OR COALESCE(username, '') ILIKE ? "
            + "OR action ILIKE ? OR COALESCE(entity, '') ILIKE ?) "
            + "AND (CAST(? AS text) = 'all' OR action = ?) "
            + "AND created_at >= CAST(? AS date) AND created_at < CAST(? AS date) + 1 ";

    private final JdbcTemplate jdbc;

    public AuditViewService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Page<Map<String, Object>> search(String q, String action, LocalDate from, LocalDate to, int page) {
        String text = q == null ? "" : q.trim();
        String like = "%" + text + "%";
        String cleanAction = action == null || action.isBlank() ? "all" : action;
        Date start = Date.valueOf(from == null ? LocalDate.of(2000, 1, 1) : from);
        Date end = Date.valueOf(to == null ? LocalDate.of(2100, 12, 31) : to);
        int p = Math.max(page, 0);

        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM audit_log " + FILTER, Long.class,
                text, like, like, like, cleanAction, cleanAction, start, end);
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, created_at, username, action, entity, entity_id, CAST(details AS text) AS details, ip_address "
                + "FROM audit_log " + FILTER + "ORDER BY id DESC LIMIT ? OFFSET ?",
                text, like, like, like, cleanAction, cleanAction, start, end, PAGE_SIZE, p * PAGE_SIZE);
        return new PageImpl<>(rows, PageRequest.of(p, PAGE_SIZE), total == null ? 0 : total);
    }

    public List<String> actions() {
        return jdbc.queryForList("SELECT DISTINCT action FROM audit_log ORDER BY action", String.class);
    }
}
