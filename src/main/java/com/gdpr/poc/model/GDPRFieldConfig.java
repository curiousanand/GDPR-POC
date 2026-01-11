package com.gdpr.poc.model;

import javax.persistence.*;
import java.time.LocalDateTime;

/**
 * Runtime configuration for GDPR field settings.
 *
 * This entity enables DYNAMIC PII marking - change field PII status
 * via API without code changes or application restart!
 *
 * Key Features:
 * - Mark any field as PII at runtime
 * - Override annotation-based configuration
 * - Track who changed what and when
 * - Fully auditable
 */
@Entity
@Table(name = "gdpr_field_config",
       uniqueConstraints = @UniqueConstraint(columnNames = {"entity_name", "field_name"}))
public class GDPRFieldConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "entity_name", nullable = false)
    private String entityName;  // e.g., "User"

    @Column(name = "field_name", nullable = false)
    private String fieldName;  // e.g., "loginCount"

    @Column(name = "is_pii", nullable = false)
    private boolean isPii;  // true = treat as PII

    @Column(name = "data_category")
    private String dataCategory;  // "BEHAVIORAL", "CONTACT", etc.

    @Column(name = "exportable")
    private boolean exportable = true;

    @Column(name = "anonymizable")
    private boolean anonymizable = true;

    @Column(name = "anonymization_value", length = 500)
    private String anonymizationValue;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "created_by")
    private String createdBy;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_by")
    private String updatedBy;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "change_reason", columnDefinition = "TEXT")
    private String changeReason;

    // Default constructor
    public GDPRFieldConfig() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    // Constructor for marking as PII
    public GDPRFieldConfig(String entityName, String fieldName, boolean isPii,
                           String dataCategory, String changedBy, String reason) {
        this();
        this.entityName = entityName;
        this.fieldName = fieldName;
        this.isPii = isPii;
        this.dataCategory = dataCategory;
        this.createdBy = changedBy;
        this.updatedBy = changedBy;
        this.changeReason = reason;
    }

    // Getters and Setters

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getEntityName() {
        return entityName;
    }

    public void setEntityName(String entityName) {
        this.entityName = entityName;
    }

    public String getFieldName() {
        return fieldName;
    }

    public void setFieldName(String fieldName) {
        this.fieldName = fieldName;
    }

    public boolean isPii() {
        return isPii;
    }

    public void setPii(boolean pii) {
        isPii = pii;
    }

    public String getDataCategory() {
        return dataCategory;
    }

    public void setDataCategory(String dataCategory) {
        this.dataCategory = dataCategory;
    }

    public boolean isExportable() {
        return exportable;
    }

    public void setExportable(boolean exportable) {
        this.exportable = exportable;
    }

    public boolean isAnonymizable() {
        return anonymizable;
    }

    public void setAnonymizable(boolean anonymizable) {
        this.anonymizable = anonymizable;
    }

    public String getAnonymizationValue() {
        return anonymizationValue;
    }

    public void setAnonymizationValue(String anonymizationValue) {
        this.anonymizationValue = anonymizationValue;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public String getUpdatedBy() {
        return updatedBy;
    }

    public void setUpdatedBy(String updatedBy) {
        this.updatedBy = updatedBy;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    public String getChangeReason() {
        return changeReason;
    }

    public void setChangeReason(String changeReason) {
        this.changeReason = changeReason;
    }

    @Override
    public String toString() {
        return "GDPRFieldConfig{" +
                "entityName='" + entityName + '\'' +
                ", fieldName='" + fieldName + '\'' +
                ", isPii=" + isPii +
                ", dataCategory='" + dataCategory + '\'' +
                ", updatedBy='" + updatedBy + '\'' +
                ", updatedAt=" + updatedAt +
                '}';
    }
}
