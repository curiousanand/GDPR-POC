package com.gdpr.poc.model;

import javax.persistence.*;
import java.time.LocalDateTime;

/**
 * Consent record for data processing (GDPR Article 7).
 */
@Entity
@Table(name = "consent_records",
       uniqueConstraints = @UniqueConstraint(columnNames = {"subject_id", "entity_type"}))
public class ConsentRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "subject_id", nullable = false)
    private String subjectId;

    @Column(name = "entity_type", nullable = false)
    private String entityType;

    @Column(name = "consent_given", nullable = false)
    private boolean consentGiven;

    @Column(name = "consent_date", nullable = false)
    private LocalDateTime consentDate;

    @Column(name = "expiry_date")
    private LocalDateTime expiryDate;

    @Column(name = "purpose", columnDefinition = "TEXT")
    private String purpose;

    // Default constructor required by JPA
    public ConsentRecord() {
    }

    public ConsentRecord(String subjectId, String entityType, boolean consentGiven, String purpose) {
        this.subjectId = subjectId;
        this.entityType = entityType;
        this.consentGiven = consentGiven;
        this.purpose = purpose;
        this.consentDate = LocalDateTime.now();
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

    public String getEntityType() {
        return entityType;
    }

    public void setEntityType(String entityType) {
        this.entityType = entityType;
    }

    public boolean isConsentGiven() {
        return consentGiven;
    }

    public void setConsentGiven(boolean consentGiven) {
        this.consentGiven = consentGiven;
    }

    public LocalDateTime getConsentDate() {
        return consentDate;
    }

    public void setConsentDate(LocalDateTime consentDate) {
        this.consentDate = consentDate;
    }

    public LocalDateTime getExpiryDate() {
        return expiryDate;
    }

    public void setExpiryDate(LocalDateTime expiryDate) {
        this.expiryDate = expiryDate;
    }

    public String getPurpose() {
        return purpose;
    }

    public void setPurpose(String purpose) {
        this.purpose = purpose;
    }

    public boolean isValid() {
        if (!consentGiven) {
            return false;
        }
        if (expiryDate != null && LocalDateTime.now().isAfter(expiryDate)) {
            return false;
        }
        return true;
    }

    @Override
    public String toString() {
        return "ConsentRecord{" +
                "subjectId='" + subjectId + '\'' +
                ", entityType='" + entityType + '\'' +
                ", consentGiven=" + consentGiven +
                ", consentDate=" + consentDate +
                ", expiryDate=" + expiryDate +
                ", purpose='" + purpose + '\'' +
                '}';
    }
}
