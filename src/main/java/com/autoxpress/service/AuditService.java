package com.autoxpress.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** Writes to the audit_log table: who did what, when, from where. */
@Service
public class AuditService {

    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    public AuditService(JdbcTemplate jdbc, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    public void log(Long userId, String username, String action, String entity, Long entityId,
                    Map<String, Object> details, String ipAddress) {
        String json;
        try {
            json = mapper.writeValueAsString(details == null ? Map.of() : details);
        } catch (JsonProcessingException e) {
            json = "{}";
        }
        jdbc.update("INSERT INTO audit_log (user_id, username, action, entity, entity_id, details, ip_address) "
                        + "VALUES (?, ?, ?, ?, ?, ?::jsonb, ?)",
                userId, username, action, entity, entityId, json, ipAddress);
    }
}
