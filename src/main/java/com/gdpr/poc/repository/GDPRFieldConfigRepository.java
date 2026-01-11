package com.gdpr.poc.repository;

import com.gdpr.poc.model.GDPRFieldConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for runtime GDPR field configuration.
 *
 * Enables dynamic PII marking via database without code changes!
 */
@Repository
public interface GDPRFieldConfigRepository extends JpaRepository<GDPRFieldConfig, Long> {

    /**
     * Find configuration for a specific entity field.
     *
     * @param entityName Entity class name (e.g., "User")
     * @param fieldName Field name (e.g., "loginCount")
     * @return Configuration if exists
     */
    Optional<GDPRFieldConfig> findByEntityNameAndFieldName(String entityName, String fieldName);

    /**
     * Find all fields marked as PII.
     *
     * @param isPii true to find PII fields, false for non-PII
     * @return List of configurations
     */
    List<GDPRFieldConfig> findByIsPii(boolean isPii);

    /**
     * Find all configurations for a specific entity.
     *
     * @param entityName Entity class name
     * @return List of field configurations
     */
    List<GDPRFieldConfig> findByEntityName(String entityName);

    /**
     * Check if a field has runtime configuration.
     *
     * @param entityName Entity class name
     * @param fieldName Field name
     * @return true if configuration exists
     */
    boolean existsByEntityNameAndFieldName(String entityName, String fieldName);
}
