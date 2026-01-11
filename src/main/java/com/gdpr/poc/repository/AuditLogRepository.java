package com.gdpr.poc.repository;

import com.gdpr.poc.audit.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Repository for managing audit logs.
 *
 * GDPR Article 5(2): Accountability - controller must be able to demonstrate compliance
 * GDPR Article 30: Records of processing activities must be maintained
 * GDPR Article 32(1)(d): Process for regularly testing and evaluating effectiveness
 *
 * This repository ensures audit logs are:
 * - Persisted permanently
 * - Queryable for compliance audits
 * - Immutable (use save only, no updates/deletes in production)
 */
@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    /**
     * Find all audit logs for a specific subject (user).
     * Used for subject access requests.
     */
    List<AuditLog> findBySubjectIdOrderByTimestampDesc(String subjectId);

    /**
     * Find audit logs by operation type.
     * Used for compliance reporting.
     */
    List<AuditLog> findByOperationOrderByTimestampDesc(AuditLog.GDPROperation operation);

    /**
     * Find audit logs within a date range.
     * Used for periodic compliance audits.
     */
    List<AuditLog> findByTimestampBetweenOrderByTimestampDesc(LocalDateTime startDate, LocalDateTime endDate);

    /**
     * Find all logs ordered by timestamp (most recent first).
     */
    List<AuditLog> findAllByOrderByTimestampDesc();

    /**
     * Count logs by operation type.
     * Used for compliance metrics.
     */
    long countByOperation(AuditLog.GDPROperation operation);
}
