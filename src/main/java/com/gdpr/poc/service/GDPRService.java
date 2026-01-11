package com.gdpr.poc.service;

import com.gdpr.poc.annotations.GDPREntity;
import com.gdpr.poc.annotations.GDPRSubject;
import com.gdpr.poc.audit.AuditLog;
import com.gdpr.poc.model.ConsentRecord;
import com.gdpr.poc.model.GDPRDataExport;
import com.gdpr.poc.model.GDPRFieldConfig;
import com.gdpr.poc.repository.AuditLogRepository;
import com.gdpr.poc.repository.ConsentRecordRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.hibernate.proxy.HibernateProxy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.lang.reflect.Field;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Core GDPR Service for compliance operations.
 *
 * Configuration priority: Database > Annotation > Default
 */
@Service
public class GDPRService {
    private static final Logger logger = LoggerFactory.getLogger(GDPRService.class);

    // In-memory storage for entity registration (still needed for entity operations)
    private final Map<String, List<Object>> entityStore = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper;

    // Database repositories for persistent storage
    @Autowired
    private ConsentRecordRepository consentRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    // Runtime configuration service (optional)
    @Autowired(required = false)
    @Lazy
    private GDPRFieldConfigService fieldConfigService;

    public GDPRService() {
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        this.objectMapper.enable(SerializationFeature.INDENT_OUTPUT);
    }

    /**
     * Register a GDPR entity for tracking
     */
    public void registerEntity(Object entity) {
        // Get the actual entity class (unwrap Hibernate proxy if needed)
        Class<?> entityClass = getActualEntityClass(entity);

        if (!entityClass.isAnnotationPresent(GDPREntity.class)) {
            throw new IllegalArgumentException("Entity must be annotated with @GDPREntity");
        }

        String entityType = entityClass.getSimpleName();
        entityStore.computeIfAbsent(entityType, k -> new ArrayList<>()).add(entity);

        logger.info("Registered GDPR entity: {}", entityType);
    }

    /**
     * Clear entity store to prevent memory leak.
     * Should be called after each GDPR operation completes.
     */
    public void clearEntityStore() {
        entityStore.clear();
        logger.debug("Entity store cleared");
    }

    /**
     * Get the actual entity class, unwrapping Hibernate proxies if needed.
     */
    private Class<?> getActualEntityClass(Object entity) {
        if (entity instanceof HibernateProxy) {
            // Unwrap Hibernate proxy to get the real entity class
            return ((HibernateProxy) entity).getHibernateLazyInitializer().getPersistentClass();
        }
        return entity.getClass();
    }

    /**
     * Record user consent for data processing.
     *
     * GDPR Article 7: Conditions for consent
     * - Must be able to demonstrate consent was given
     * - Must be as easy to withdraw as to give consent
     */
    public void recordConsent(String subjectId, String entityType, boolean consent, String purpose) {
        // Check if consent record already exists
        Optional<ConsentRecord> existingConsent =
            consentRepository.findBySubjectIdAndEntityType(subjectId, entityType);

        ConsentRecord record;
        if (existingConsent.isPresent()) {
            // Update existing record
            record = existingConsent.get();
            record.setConsentGiven(consent);
            record.setPurpose(purpose);
            record.setConsentDate(java.time.LocalDateTime.now());
        } else {
            // Create new record
            record = new ConsentRecord(subjectId, entityType, consent, purpose);
        }

        // Persist to database
        consentRepository.save(record);

        AuditLog.GDPROperation operation = consent ?
            AuditLog.GDPROperation.CONSENT_GRANTED :
            AuditLog.GDPROperation.CONSENT_REVOKED;

        logAudit(subjectId, operation, entityType, "System");
        logger.info("Consent {} for subject: {}, entity: {}",
            consent ? "granted" : "revoked", subjectId, entityType);
    }

    /**
     * Check if user has given consent.
     */
    public boolean hasConsent(String subjectId, String entityType) {
        Optional<ConsentRecord> record =
            consentRepository.findBySubjectIdAndEntityType(subjectId, entityType);
        return record.isPresent() && record.get().isValid();
    }

    /**
     * Export all data for a subject (Right to Data Portability)
     */
    public GDPRDataExport exportData(String subjectId) throws Exception {
        logger.debug("Beginning data export process for subject: {}", subjectId);
        GDPRDataExport export = new GDPRDataExport(subjectId);
        List<String> affectedEntities = new ArrayList<>();
        int totalFieldsExported = 0;

        logger.trace("Processing {} entity types in entity store", entityStore.size());
        for (Map.Entry<String, List<Object>> entry : entityStore.entrySet()) {
            String entityType = entry.getKey();
            List<Object> entities = entry.getValue();
            logger.trace("Checking {} entities of type: {}", entities.size(), entityType);

            for (Object entity : entities) {
                if (matchesSubject(entity, subjectId)) {
                    logger.debug("Found matching entity of type: {}", entityType);
                    Map<String, Object> exportedFields = extractExportableFields(entity);
                    if (!exportedFields.isEmpty()) {
                        export.addEntityData(entityType, exportedFields);
                        totalFieldsExported += exportedFields.size();
                        if (!affectedEntities.contains(entityType)) {
                            affectedEntities.add(entityType);
                            logger.debug("Added {} exportable fields from {}", exportedFields.size(), entityType);
                        }
                    }
                }
            }
        }

        logger.info("Export process completed - {} entity types, {} total fields exported",
                   affectedEntities.size(), totalFieldsExported);

        // Create single audit log with all affected entities
        if (!affectedEntities.isEmpty()) {
            logger.debug("Creating audit log for export operation");
            logAuditWithEntities(subjectId, AuditLog.GDPROperation.DATA_EXPORT, affectedEntities, "System");
        }

        // Clear entity store to prevent memory leak
        clearEntityStore();

        return export;
    }

    /**
     * Export data as JSON string
     */
    public String exportDataAsJson(String subjectId) throws Exception {
        GDPRDataExport export = exportData(subjectId);
        return objectMapper.writeValueAsString(export);
    }

    /**
     * Delete all data for a subject (Right to Erasure / Right to be Forgotten)
     */
    public int deleteData(String subjectId) throws Exception {
        logger.info("Deleting data for subject: {}", subjectId);
        int deletedCount = 0;
        List<String> affectedEntities = new ArrayList<>();

        for (Map.Entry<String, List<Object>> entry : entityStore.entrySet()) {
            String entityType = entry.getKey();
            List<Object> entities = entry.getValue();

            int beforeSize = entities.size();
            entities.removeIf(entity -> {
                try {
                    return matchesSubject(entity, subjectId);
                } catch (Exception e) {
                    logger.error("Error matching subject during deletion", e);
                    return false;
                }
            });
            int afterSize = entities.size();

            // Track affected entities
            if (beforeSize > afterSize) {
                affectedEntities.add(entityType);
                deletedCount += (beforeSize - afterSize);
            }
        }

        // Create single audit log with all affected entities
        if (!affectedEntities.isEmpty()) {
            logAuditWithEntities(subjectId, AuditLog.GDPROperation.DATA_DELETION, affectedEntities, "System");
        }

        // Clear entity store to prevent memory leak
        clearEntityStore();

        return deletedCount;
    }

    /**
     * Anonymize data for a subject (alternative to deletion)
     */
    public int anonymizeData(String subjectId) throws Exception {
        logger.debug("Starting anonymization process for subject: {}", subjectId);
        int anonymizedCount = 0;
        int totalFieldsAnonymized = 0;
        List<String> affectedEntities = new ArrayList<>();

        logger.trace("Scanning {} entity types for anonymization", entityStore.size());
        for (Map.Entry<String, List<Object>> entry : entityStore.entrySet()) {
            String entityType = entry.getKey();
            List<Object> entities = entry.getValue();

            int entityAnonymizedCount = 0;
            for (Object entity : entities) {
                if (matchesSubject(entity, subjectId)) {
                    logger.debug("Anonymizing entity of type: {}", entityType);
                    int fieldsAnonymized = anonymizeEntity(entity);
                    totalFieldsAnonymized += fieldsAnonymized;
                    anonymizedCount++;
                    entityAnonymizedCount++;
                }
            }

            // Track affected entities
            if (entityAnonymizedCount > 0) {
                affectedEntities.add(entityType);
                logger.debug("Anonymized {} entities of type: {}", entityAnonymizedCount, entityType);
            }
        }

        logger.info("Anonymization process completed - {} entities affected, {} fields anonymized",
                   anonymizedCount, totalFieldsAnonymized);

        // Create single audit log with all affected entities
        if (!affectedEntities.isEmpty()) {
            logger.debug("Creating audit log for anonymization operation");
            logAuditWithEntities(subjectId, AuditLog.GDPROperation.DATA_ANONYMIZATION, affectedEntities, "System");
        }

        // Clear entity store to prevent memory leak
        clearEntityStore();

        return anonymizedCount;
    }

    /**
     * Get audit logs for a subject.
     *
     * GDPR Article 15: Right of access by the data subject
     */
    public List<AuditLog> getAuditLogs(String subjectId) {
        return auditLogRepository.findBySubjectIdOrderByTimestampDesc(subjectId);
    }

    /**
     * Get all audit logs.
     *
     * Used for compliance audits and reporting
     */
    public List<AuditLog> getAllAuditLogs() {
        return auditLogRepository.findAllByOrderByTimestampDesc();
    }

    // Private helper methods

    private boolean matchesSubject(Object entity, String subjectId) throws Exception {
        Class<?> entityClass = getActualEntityClass(entity);
        Field subjectField = findSubjectField(entityClass);
        if (subjectField == null) {
            return false;
        }
        subjectField.setAccessible(true);
        Object fieldValue = subjectField.get(entity);
        return fieldValue != null && fieldValue.toString().equals(subjectId);
    }

    private Field findSubjectField(Class<?> clazz) {
        for (Field field : clazz.getDeclaredFields()) {
            if (field.isAnnotationPresent(GDPRSubject.class)) {
                return field;
            }
        }
        return null;
    }

    /**
     * Extract exportable fields based on database configuration.
     * Checks database for PII field marking; defaults to non-PII if not configured.
     */
    private Map<String, Object> extractExportableFields(Object entity) throws Exception {
        Map<String, Object> exportedData = new LinkedHashMap<>();
        Class<?> entityClass = getActualEntityClass(entity);
        String entityName = entityClass.getSimpleName();

        for (Field field : entityClass.getDeclaredFields()) {
            String fieldName = field.getName();

            boolean shouldExport = false;

            if (fieldConfigService != null) {
                try {
                    Optional<GDPRFieldConfig> runtimeConfig =
                        fieldConfigService.getConfig(entityName, fieldName);

                    if (runtimeConfig.isPresent()) {
                        GDPRFieldConfig config = runtimeConfig.get();
                        shouldExport = config.isPii() && config.isExportable();

                        if (shouldExport) {
                            logger.debug("Field {}.{} marked for export",
                                entityName, fieldName);
                        }
                    }
                } catch (Exception e) {
                    logger.warn("Error checking database config for {}.{}", entityName, fieldName, e);
                }
            }

            if (shouldExport) {
                field.setAccessible(true);
                Object value = field.get(entity);
                exportedData.put(fieldName, value);
            }
        }

        return exportedData;
    }

    /**
     * Anonymize entity fields based on database configuration.
     * Anonymization is irreversible per GDPR requirements.
     */
    private int anonymizeEntity(Object entity) throws Exception {
        Class<?> entityClass = getActualEntityClass(entity);
        String entityName = entityClass.getSimpleName();
        int fieldsAnonymized = 0;

        for (Field field : entityClass.getDeclaredFields()) {
            String fieldName = field.getName();

            // Skip subject field (primary key)
            if (field.isAnnotationPresent(GDPRSubject.class)) {
                logger.trace("Skipping subject field {}.{}", entityName, fieldName);
                continue;
            }

            boolean shouldAnonymize = false;
            String customAnonymizationValue = null;

            if (fieldConfigService != null) {
                try {
                    Optional<GDPRFieldConfig> runtimeConfig =
                        fieldConfigService.getConfig(entityName, fieldName);

                    if (runtimeConfig.isPresent()) {
                        GDPRFieldConfig config = runtimeConfig.get();
                        shouldAnonymize = config.isPii() && config.isAnonymizable();
                        customAnonymizationValue = config.getAnonymizationValue();

                        if (shouldAnonymize) {
                            logger.trace("Field {}.{} will be anonymized",
                                entityName, fieldName);
                        }
                    }
                } catch (Exception e) {
                    logger.warn("Error checking database config for {}.{}", entityName, fieldName, e);
                }
            }

            if (shouldAnonymize) {
                field.setAccessible(true);

                // Use custom value if provided, otherwise default
                Object anonymizedValue;
                if (customAnonymizationValue != null && !customAnonymizationValue.isEmpty()) {
                    // Convert string value to appropriate type
                    anonymizedValue = convertToFieldType(customAnonymizationValue, field);
                    logger.trace("Anonymizing {}.{} with custom value", entityName, fieldName);
                } else {
                    anonymizedValue = getDefaultAnonymizedValue(field);
                    logger.trace("Anonymizing {}.{} with default value", entityName, fieldName);
                }

                field.set(entity, anonymizedValue);
                fieldsAnonymized++;
            }
        }

        return fieldsAnonymized;
    }

    /**
     * Get default anonymized value based on field type.
     */
    private Object getDefaultAnonymizedValue(Field field) {
        Class<?> fieldType = field.getType();
        if (fieldType == String.class) {
            return "***ANONYMIZED***";
        } else if (fieldType == int.class || fieldType == Integer.class) {
            return 0;
        } else if (fieldType == long.class || fieldType == Long.class) {
            return 0L;
        } else if (fieldType == boolean.class || fieldType == Boolean.class) {
            return false;
        } else {
            return null;
        }
    }

    /**
     * Convert a string anonymization value to the appropriate field type.
     */
    private Object convertToFieldType(String value, Field field) {
        Class<?> fieldType = field.getType();
        try {
            if (fieldType == String.class) {
                return value;
            } else if (fieldType == int.class || fieldType == Integer.class) {
                return Integer.parseInt(value);
            } else if (fieldType == long.class || fieldType == Long.class) {
                return Long.parseLong(value);
            } else if (fieldType == double.class || fieldType == Double.class) {
                return Double.parseDouble(value);
            } else if (fieldType == float.class || fieldType == Float.class) {
                return Float.parseFloat(value);
            } else if (fieldType == boolean.class || fieldType == Boolean.class) {
                return Boolean.parseBoolean(value);
            } else {
                // For unknown types, try to return as string or null
                logger.warn("Unknown field type {} for anonymization, using string value", fieldType);
                return value;
            }
        } catch (NumberFormatException e) {
            logger.error("Failed to convert anonymization value '{}' to type {}, using default",
                        value, fieldType, e);
            return getDefaultAnonymizedValue(field);
        }
    }

    /**
     * Log audit entry.
     *
     * GDPR Article 5(2): Accountability - must demonstrate compliance
     * GDPR Article 30: Records of processing activities
     */
    private void logAudit(String subjectId, AuditLog.GDPROperation operation,
                         String entityType, String performedBy) {
        AuditLog log = new AuditLog(subjectId, operation, entityType, performedBy);
        auditLogRepository.save(log);
        logger.debug("Audit log saved: {}", log);
    }

    /**
     * Log audit with list of affected entities.
     */
    private void logAuditWithEntities(String subjectId, AuditLog.GDPROperation operation,
                                      List<String> affectedEntities, String performedBy) {
        AuditLog log = new AuditLog(subjectId, operation, affectedEntities, performedBy);
        auditLogRepository.save(log);
        logger.info("Audit log saved for {} with {} affected entities: {}",
            operation, affectedEntities.size(), affectedEntities);
    }
}
