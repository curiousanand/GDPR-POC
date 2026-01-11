package com.gdpr.poc.audit;

import javax.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Audit log for GDPR operations (Article 30).
 */
@Entity
@Table(name = "audit_logs",
       indexes = {
           @Index(name = "idx_subject_id", columnList = "subject_id"),
           @Index(name = "idx_timestamp", columnList = "timestamp"),
           @Index(name = "idx_operation", columnList = "operation")
       })
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "subject_id", nullable = false)
    private String subjectId;

    @Enumerated(EnumType.STRING)
    @Column(name = "operation", nullable = false)
    private GDPROperation operation;

    @Column(name = "entity_type", length = 500) // Legacy: comma-separated string for backward compatibility
    private String entityType;

    @ElementCollection
    @CollectionTable(name = "audit_log_entities", joinColumns = @JoinColumn(name = "audit_log_id"))
    @Column(name = "entity_name")
    private List<String> affectedEntities; // NEW: Proper list of affected entities

    @Column(name = "timestamp", nullable = false)
    private LocalDateTime timestamp;

    @Column(name = "performed_by")
    private String performedBy;

    @Column(name = "success", nullable = false)
    private boolean success;

    @Column(name = "details", columnDefinition = "TEXT")
    private String details;

    public enum GDPROperation {
        DATA_EXPORT,
        DATA_DELETION,
        DATA_ANONYMIZATION,
        CONSENT_GRANTED,
        CONSENT_REVOKED,
        DATA_ACCESS,
        DATA_RECTIFICATION
    }

    // Default constructor required by JPA
    public AuditLog() {
    }

    /**
     * Legacy constructor for backward compatibility (single entity as string)
     */
    public AuditLog(String subjectId, GDPROperation operation, String entityType, String performedBy) {
        this.subjectId = subjectId;
        this.operation = operation;
        this.entityType = entityType;
        this.performedBy = performedBy;
        this.timestamp = LocalDateTime.now();
        this.success = true;

        // Parse comma-separated string into list for new field
        if (entityType != null && !entityType.isEmpty()) {
            this.affectedEntities = new ArrayList<>();
            for (String entity : entityType.split(",\\s*")) {
                this.affectedEntities.add(entity.trim());
            }
        } else {
            this.affectedEntities = new ArrayList<>();
        }
    }

    /**
     * Enhanced constructor with proper list of affected entities
     */
    public AuditLog(String subjectId, GDPROperation operation, List<String> affectedEntities, String performedBy) {
        this.subjectId = subjectId;
        this.operation = operation;
        this.affectedEntities = affectedEntities != null ? new ArrayList<>(affectedEntities) : new ArrayList<>();
        this.entityType = String.join(", ", this.affectedEntities); // Maintain backward compatibility
        this.performedBy = performedBy;
        this.timestamp = LocalDateTime.now();
        this.success = true;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getSubjectId() {
        return subjectId;
    }

    public void setSubjectId(String subjectId) {
        this.subjectId = subjectId;
    }

    public GDPROperation getOperation() {
        return operation;
    }

    public void setOperation(GDPROperation operation) {
        this.operation = operation;
    }

    public String getEntityType() {
        return entityType;
    }

    public void setEntityType(String entityType) {
        this.entityType = entityType;
        // Also update affectedEntities when setting entityType
        if (entityType != null && !entityType.isEmpty()) {
            this.affectedEntities = new ArrayList<>();
            for (String entity : entityType.split(",\\s*")) {
                this.affectedEntities.add(entity.trim());
            }
        } else {
            this.affectedEntities = new ArrayList<>();
        }
    }

    public List<String> getAffectedEntities() {
        return affectedEntities != null ? Collections.unmodifiableList(affectedEntities) : Collections.emptyList();
    }

    public void setAffectedEntities(List<String> affectedEntities) {
        this.affectedEntities = affectedEntities != null ? new ArrayList<>(affectedEntities) : new ArrayList<>();
        this.entityType = String.join(", ", this.affectedEntities); // Keep entityType in sync
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }

    public String getPerformedBy() {
        return performedBy;
    }

    public void setPerformedBy(String performedBy) {
        this.performedBy = performedBy;
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public String getDetails() {
        return details;
    }

    public void setDetails(String details) {
        this.details = details;
    }

    @Override
    public String toString() {
        return "AuditLog{" +
                "timestamp=" + timestamp +
                ", operation=" + operation +
                ", subjectId='" + subjectId + '\'' +
                ", affectedEntities=" + affectedEntities +
                ", entityType='" + entityType + '\'' +
                ", performedBy='" + performedBy + '\'' +
                ", success=" + success +
                ", details='" + details + '\'' +
                '}';
    }
}
