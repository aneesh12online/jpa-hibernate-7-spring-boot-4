package dev.bookshop.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {

    private final JdbcTemplate jdbc;

    public AuditService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Runs in its own transaction, so the note survives even if the caller rolls back. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordInNewTransaction(String message) {
        jdbc.update("insert into audit_note(message) values (?)", message);
    }

    /** Joins the caller's transaction (the default), so it rolls back with it. */
    @Transactional
    public void recordInSameTransaction(String message) {
        jdbc.update("insert into audit_note(message) values (?)", message);
    }
}
