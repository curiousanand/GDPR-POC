package com.gdpr.poc.service;

import com.gdpr.poc.model.GDPRFieldConfig;
import com.gdpr.poc.repository.GDPRFieldConfigRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Field;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Service for managing GDPR field configuration at runtime.
 *
 * KEY FEATURES:
 * - Mark fields as PII without code changes
 * - Remove PII marking dynamically
 * - Cached for performance
 * - Full audit trail
 */
@Service
public class GDPRFieldConfigService {

    private static final Logger logger = LoggerFactory.getLogger(GDPRFieldConfigService.class);

    @Autowired
    private GDPRFieldConfigRepository configRepository;

    /**
     * Get runtime configuration for a field (cached).
     *
     * Cache key: entityName:fieldName
     * Example: User:loginCount
     */
    @Cacheable(value = "gdprFieldConfig", key = "#entityName + ':' + #fieldName")
    public Optional<GDPRFieldConfig> getConfig(String entityName, String fieldName) {
        return configRepository.findByEntityNameAndFieldName(entityName, fieldName);
    }

    /**
     * Mark a field as PII at runtime.
     *
     * NO CODE CHANGES NEEDED - just call this API!
     *
     * @param entityName Entity class name (e.g., "User")
     * @param fieldName Field name (e.g., "loginCount")
     * @param dataCategory GDPR category ("BEHAVIORAL", "CONTACT", etc.)
     * @param exportable Should be included in exports
     * @param anonymizable Should be anonymized
     * @param anonymizationValue Custom anonymization value
     * @param description Human-readable description
     * @param changedBy Who made this change
     * @param reason Why this change was made
     * @return Updated configuration
     */
    @Transactional
    @CacheEvict(value = "gdprFieldConfig", key = "#entityName + ':' + #fieldName")
    public GDPRFieldConfig markAsPii(String entityName, String fieldName,
                                     String dataCategory, boolean exportable,
                                     boolean anonymizable, String anonymizationValue,
                                     String description, String changedBy, String reason) {

        // Validate field exists
        validateFieldExists(entityName, fieldName);

        // Check if this is a @GDPRSubject field (primary key) - warn if trying to make it anonymizable
        if (anonymizable && isSubjectField(entityName, fieldName)) {
            logger.warn("Attempted to mark @GDPRSubject field {}.{} as anonymizable - forcing anonymizable=false",
                entityName, fieldName);
            anonymizable = false; // Force it to false for subject fields
            if (description == null || description.isEmpty()) {
                description = "Primary key field - cannot be anonymized";
            }
        }

        // Find or create config
        Optional<GDPRFieldConfig> existing =
                configRepository.findByEntityNameAndFieldName(entityName, fieldName);

        GDPRFieldConfig config;
        if (existing.isPresent()) {
            // Update existing
            config = existing.get();
            config.setPii(true);
            config.setDataCategory(dataCategory);
            config.setExportable(exportable);
            config.setAnonymizable(anonymizable);
            config.setAnonymizationValue(anonymizationValue);
            config.setDescription(description);
            config.setUpdatedBy(changedBy);
            config.setUpdatedAt(LocalDateTime.now());
            config.setChangeReason(reason);

            logger.info("Updated PII config: {}.{} -> PII=true", entityName, fieldName);
        } else {
            // Create new
            config = new GDPRFieldConfig(entityName, fieldName, true, dataCategory,
                    changedBy, reason);
            config.setExportable(exportable);
            config.setAnonymizable(anonymizable);
            config.setAnonymizationValue(anonymizationValue);
            config.setDescription(description);

            logger.info("Created PII config: {}.{} -> PII=true", entityName, fieldName);
        }

        return configRepository.save(config);
    }

    /**
     * Remove PII marking from a field.
     *
     * Field reverts to annotation-based config or non-PII.
     *
     * @param entityName Entity class name
     * @param fieldName Field name
     * @param changedBy Who made this change
     * @param reason Why this change was made
     * @return Updated configuration
     */
    @Transactional
    @CacheEvict(value = "gdprFieldConfig", key = "#entityName + ':' + #fieldName")
    public GDPRFieldConfig removePiiMarking(String entityName, String fieldName,
                                            String changedBy, String reason) {

        Optional<GDPRFieldConfig> existing =
                configRepository.findByEntityNameAndFieldName(entityName, fieldName);

        if (existing.isEmpty()) {
            throw new IllegalArgumentException(
                    "No configuration found for " + entityName + "." + fieldName);
        }

        GDPRFieldConfig config = existing.get();
        config.setPii(false);
        config.setUpdatedBy(changedBy);
        config.setUpdatedAt(LocalDateTime.now());
        config.setChangeReason(reason);

        logger.info("Removed PII marking: {}.{} -> PII=false", entityName, fieldName);

        return configRepository.save(config);
    }

    /**
     * Delete runtime configuration for a field.
     *
     * Field reverts to annotation-based behavior.
     */
    @Transactional
    @CacheEvict(value = "gdprFieldConfig", key = "#entityName + ':' + #fieldName")
    public void deleteConfig(String entityName, String fieldName) {
        configRepository.findByEntityNameAndFieldName(entityName, fieldName)
                .ifPresent(config -> {
                    configRepository.delete(config);
                    logger.info("Deleted config: {}.{}", entityName, fieldName);
                });
    }

    /**
     * Get all PII fields (runtime marked).
     */
    public List<GDPRFieldConfig> getAllPiiFields() {
        return configRepository.findByIsPii(true);
    }

    /**
     * Get all configurations for an entity.
     */
    public List<GDPRFieldConfig> getEntityConfigs(String entityName) {
        return configRepository.findByEntityName(entityName);
    }

    /**
     * Clear all caches - use after bulk updates.
     */
    @CacheEvict(value = "gdprFieldConfig", allEntries = true)
    public void clearCache() {
        logger.info("Cleared GDPR field config cache");
    }

    /**
     * Check if field is marked as PII at runtime.
     *
     * This is the KEY METHOD used by GDPRService!
     *
     * Priority:
     * 1. Database config (if exists)
     * 2. Annotation config (if @GDPRData present)
     * 3. Default: false (not PII)
     */
    @Cacheable(value = "gdprFieldConfig", key = "#entityName + ':' + #fieldName + ':isPii'")
    public Boolean isFieldPii(String entityName, String fieldName) {
        Optional<GDPRFieldConfig> config = getConfig(entityName, fieldName);
        return config.map(GDPRFieldConfig::isPii).orElse(null); // null = no override, check annotation
    }

    /**
     * Get complete field metadata (runtime + annotation merged).
     */
    public Map<String, Object> getFieldMetadata(String entityName, String fieldName) {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("entityName", entityName);
        metadata.put("fieldName", fieldName);

        Optional<GDPRFieldConfig> config = getConfig(entityName, fieldName);
        if (config.isPresent()) {
            GDPRFieldConfig c = config.get();
            metadata.put("isPii", c.isPii());
            metadata.put("dataCategory", c.getDataCategory());
            metadata.put("exportable", c.isExportable());
            metadata.put("anonymizable", c.isAnonymizable());
            metadata.put("anonymizationValue", c.getAnonymizationValue());
            metadata.put("description", c.getDescription());
            metadata.put("source", "DATABASE");
            metadata.put("updatedBy", c.getUpdatedBy());
            metadata.put("updatedAt", c.getUpdatedAt());
        } else {
            metadata.put("source", "ANNOTATION");
            metadata.put("isPii", "Check annotation");
        }

        return metadata;
    }

    /**
     * Get ALL fields for an entity with their current PII status.
     *
     * 100% DATABASE-DRIVEN:
     * - Shows ONLY database configuration
     * - NO annotation checking
     * - Database is the SINGLE source of truth
     * - All fields default to "Not PII" unless configured in database
     * - Complete control from UI without code changes
     */
    public List<Map<String, Object>> getAllFieldsWithStatus(String entityName) {
        List<Map<String, Object>> fieldsList = new java.util.ArrayList<>();

        try {
            // Load entity class
            Class<?> entityClass = loadEntityClass(entityName);

            // Get all database configs for this entity (ONLY source of truth)
            List<GDPRFieldConfig> databaseConfigs = getEntityConfigs(entityName);
            Map<String, GDPRFieldConfig> configMap = new HashMap<>();
            for (GDPRFieldConfig config : databaseConfigs) {
                configMap.put(config.getFieldName(), config);
            }

            // Iterate through all fields in the entity
            for (Field field : entityClass.getDeclaredFields()) {
                String fieldName = field.getName();
                Map<String, Object> fieldInfo = new HashMap<>();

                fieldInfo.put("fieldName", fieldName);
                fieldInfo.put("fieldType", field.getType().getSimpleName());

                // Check ONLY database config (no annotations)
                GDPRFieldConfig databaseConfig = configMap.get(fieldName);

                if (databaseConfig != null && databaseConfig.isPii()) {
                    // Field is marked as PII in database
                    fieldInfo.put("isPii", true);
                    fieldInfo.put("source", "DATABASE");
                    fieldInfo.put("dataCategory", databaseConfig.getDataCategory());
                    fieldInfo.put("exportable", databaseConfig.isExportable());
                    fieldInfo.put("anonymizable", databaseConfig.isAnonymizable());
                    fieldInfo.put("anonymizationValue", databaseConfig.getAnonymizationValue());
                    fieldInfo.put("updatedBy", databaseConfig.getUpdatedBy());
                    fieldInfo.put("updatedAt", databaseConfig.getUpdatedAt());
                } else {
                    // Not PII (default state)
                    fieldInfo.put("isPii", false);
                    fieldInfo.put("source", "NONE");
                    fieldInfo.put("dataCategory", null);
                    fieldInfo.put("exportable", false);
                    fieldInfo.put("anonymizable", false);
                }

                fieldsList.add(fieldInfo);
            }

        } catch (Exception e) {
            logger.error("Error getting fields for entity: {}", entityName, e);
            throw new RuntimeException("Failed to get fields for entity: " + entityName, e);
        }

        return fieldsList;
    }

    /**
     * Load entity class from various packages.
     */
    private Class<?> loadEntityClass(String entityName) {
        String[] packages = {
            "com.gdpr.poc.model",
            "com.gdpr.poc.demo",
            "com.gdpr.poc"
        };

        for (String pkg : packages) {
            try {
                return Class.forName(pkg + "." + entityName);
            } catch (ClassNotFoundException e) {
                // Try next package
            }
        }

        throw new IllegalArgumentException("Entity class not found: " + entityName);
    }

    /**
     * Check if a field is the @GDPRSubject field (primary key).
     * Subject fields cannot be anonymized as they're used to identify entities.
     */
    private boolean isSubjectField(String entityName, String fieldName) {
        try {
            Class<?> entityClass = loadEntityClass(entityName);
            Field field = entityClass.getDeclaredField(fieldName);
            return field.isAnnotationPresent(com.gdpr.poc.annotations.GDPRSubject.class);
        } catch (Exception e) {
            logger.warn("Error checking if {}.{} is subject field", entityName, fieldName, e);
            return false;
        }
    }

    /**
     * Validate that a field exists in the entity class.
     */
    private void validateFieldExists(String entityName, String fieldName) {
        try {
            // Try multiple package locations
            Class<?> entityClass = null;
            String[] packages = {
                "com.gdpr.poc.model",
                "com.gdpr.poc.demo",
                "com.gdpr.poc"
            };

            for (String pkg : packages) {
                try {
                    entityClass = Class.forName(pkg + "." + entityName);
                    break;
                } catch (ClassNotFoundException e) {
                    // Try next package
                }
            }

            if (entityClass == null) {
                throw new IllegalArgumentException(
                        "Entity class not found: " + entityName);
            }

            // Validate that the field exists (throws NoSuchFieldException if not)
            entityClass.getDeclaredField(fieldName);

            logger.debug("Validated field: {}.{} exists", entityName, fieldName);

        } catch (NoSuchFieldException e) {
            throw new IllegalArgumentException(
                    "Field '" + fieldName + "' does not exist in entity '" + entityName + "'", e);
        }
    }

    /**
     * Sync database with annotation-based configuration.
     *
     * ONE-TIME MIGRATION TOOL:
     * - Scans all entities for @GDPRData annotations
     * - Creates database records for each annotated field
     * - After this, you have 100% database control
     * - Annotations are no longer needed!
     */
    @Transactional
    public int syncFromAnnotations(String syncedBy) {
        int syncedCount = 0;

        try {
            // List of entity classes to scan
            String[] entityNames = {"User", "Order"};

            for (String entityName : entityNames) {
                try {
                    Class<?> entityClass = loadEntityClass(entityName);

                    for (Field field : entityClass.getDeclaredFields()) {
                        // Check if field has @GDPRData annotation
                        if (field.isAnnotationPresent(com.gdpr.poc.annotations.GDPRData.class)) {
                            com.gdpr.poc.annotations.GDPRData annotation =
                                field.getAnnotation(com.gdpr.poc.annotations.GDPRData.class);

                            String fieldName = field.getName();

                            // Check if already exists in database
                            Optional<GDPRFieldConfig> existing =
                                configRepository.findByEntityNameAndFieldName(entityName, fieldName);

                            if (existing.isEmpty()) {
                                // Create new database config from annotation
                                GDPRFieldConfig config = new GDPRFieldConfig(
                                    entityName,
                                    fieldName,
                                    true, // Mark as PII
                                    annotation.category().name(),
                                    syncedBy,
                                    "Synced from @GDPRData annotation"
                                );

                                config.setExportable(annotation.exportable());
                                config.setAnonymizable(annotation.anonymizable());

                                String anonValue = annotation.anonymizationValue();
                                if (anonValue != null && !anonValue.isEmpty()) {
                                    config.setAnonymizationValue(anonValue);
                                }

                                config.setDescription(annotation.description());

                                configRepository.save(config);
                                syncedCount++;

                                logger.info("Synced {}.{} from annotation to database",
                                    entityName, fieldName);
                            }
                        }
                    }
                } catch (Exception e) {
                    logger.error("Error syncing entity: {}", entityName, e);
                }
            }

            // Clear cache after sync
            clearCache();

            logger.info("Successfully synced {} fields from annotations to database", syncedCount);

        } catch (Exception e) {
            logger.error("Error during sync from annotations", e);
            throw new RuntimeException("Failed to sync from annotations", e);
        }

        return syncedCount;
    }
}
