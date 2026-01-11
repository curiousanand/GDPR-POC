package com.gdpr.poc.repository;

import com.gdpr.poc.model.ConsentRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repository for managing consent records.
 *
 * GDPR Article 7: Controller must be able to demonstrate that the data subject
 * has consented to processing of their personal data.
 *
 * This repository ensures consent records are persisted and auditable.
 */
@Repository
public interface ConsentRecordRepository extends JpaRepository<ConsentRecord, Long> {

    /**
     * Find consent record by subject ID and entity type.
     * Used to check if a specific consent exists.
     */
    Optional<ConsentRecord> findBySubjectIdAndEntityType(String subjectId, String entityType);

    /**
     * Check if consent exists for a subject and entity type.
     */
    boolean existsBySubjectIdAndEntityType(String subjectId, String entityType);
}
