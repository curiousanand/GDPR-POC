package com.gdpr.poc.controller;

import com.gdpr.poc.audit.AuditLog;
import com.gdpr.poc.demo.Order;
import com.gdpr.poc.demo.User;
import com.gdpr.poc.model.GDPRDataExport;
import com.gdpr.poc.registry.GDPREntityManager;
import com.gdpr.poc.repository.OrderRepository;
import com.gdpr.poc.repository.UserRepository;
import com.gdpr.poc.service.GDPRService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import javax.validation.constraints.NotBlank;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * REST Controller for GDPR compliance operations.
 */
@RestController
@RequestMapping("/api/gdpr")
@CrossOrigin(origins = "*")
public class GDPRController {

    private static final Logger logger = LoggerFactory.getLogger(GDPRController.class);

    @Autowired
    private GDPRService gdprService;

    @Autowired
    private GDPREntityManager entityManager;

    @PersistenceContext
    private EntityManager jpaEntityManager;

    // Keep these for backward compatibility with specific endpoint methods
    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OrderRepository orderRepository;

    /**
     * Welcome endpoint
     */
    @GetMapping
    public ResponseEntity<Map<String, Object>> welcome() {
        Map<String, Object> response = new HashMap<>();
        response.put("message", "GDPR POC API");
        response.put("version", "1.0.0");
        response.put("endpoints", Map.of(
            "List Users", "GET /api/gdpr/users",
            "Export Data", "GET /api/gdpr/export/{userId}",
            "Anonymize Data", "POST /api/gdpr/anonymize/{userId}",
            "Delete Data", "DELETE /api/gdpr/delete/{userId}",
            "Record Consent", "POST /api/gdpr/consent/{userId}?entityType=User&consent=true&purpose=Test",
            "Check Consent", "GET /api/gdpr/consent/{userId}/{entityType}",
            "Get Audit Logs", "GET /api/gdpr/audit/{userId}"
        ));
        return ResponseEntity.ok(response);
    }

    @GetMapping("/users")
    public ResponseEntity<List<User>> getAllUsers() {
        return ResponseEntity.ok(userRepository.findAll());
    }

    @GetMapping("/users/{userId}")
    public ResponseEntity<User> getUser(@PathVariable @NotBlank(message = "User ID cannot be blank") String userId) {
        return userRepository.findByUserId(userId)
            .map(ResponseEntity::ok)
            .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /**
     * Create a new user
     */
    @PostMapping("/users")
    public ResponseEntity<?> createUser(@RequestBody User user) {
        String sanitizedUserId = sanitizeForLogging(user.getUserId());
        logger.debug("Attempting to create new user: {}", sanitizedUserId);

        try {
            // Check if user ID already exists
            if (userRepository.findByUserId(user.getUserId()).isPresent()) {
                logger.warn("User creation failed - user already exists: {}", sanitizedUserId);
                return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of(
                        "error", "User already exists",
                        "userId", user.getUserId(),
                        "message", "A user with this ID already exists in the system"
                    ));
            }

            logger.debug("Setting default values for user: {}", sanitizedUserId);
            // Set default values if not provided
            if (user.getAccountStatus() == null || user.getAccountStatus().isEmpty()) {
                user.setAccountStatus("ACTIVE");
            }
            if (user.getLoginCount() == 0) {
                user.setLoginCount(0);
            }

            // Save the user
            logger.debug("Persisting new user to database: {}", sanitizedUserId);
            User savedUser = userRepository.save(user);
            logger.info("Successfully created user: {}", sanitizedUserId);

            return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of(
                    "message", "User created successfully",
                    "userId", savedUser.getUserId(),
                    "user", savedUser
                ));
        } catch (Exception e) {
            logger.error("Failed to create user {}: {}", sanitizedUserId, e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("error", "Failed to create user: " + e.getMessage()));
        }
    }

    /**
     * List all orders
     */
    @GetMapping("/orders")
    public ResponseEntity<List<Order>> getAllOrders() {
        logger.debug("Received request to list all orders");
        List<Order> orders = orderRepository.findAll();
        logger.info("Retrieved {} orders from database", orders.size());
        return ResponseEntity.ok(orders);
    }

    /**
     * Get orders for a user
     */
    @GetMapping("/orders/{userId}")
    public ResponseEntity<List<Order>> getUserOrders(@PathVariable @NotBlank(message = "User ID cannot be blank") String userId) {
        String sanitizedUserId = sanitizeForLogging(userId);
        logger.debug("Fetching orders for user: {}", sanitizedUserId);
        List<Order> orders = orderRepository.findByUserId(userId);
        logger.info("Found {} orders for user: {}", orders.size(), sanitizedUserId);
        return ResponseEntity.ok(orders);
    }

    /**
     * Export all data for a user (Right to Data Portability).
     */
    @GetMapping("/export/{userId}")
    @Transactional(readOnly = true)
    public ResponseEntity<?> exportData(@PathVariable @NotBlank(message = "User ID cannot be blank") String userId) {
        String sanitizedUserId = sanitizeForLogging(userId);
        logger.info("Starting data export for user: {} (GDPR Right to Data Portability)", sanitizedUserId);

        try {
            logger.debug("Discovering all GDPR entities for user: {}", sanitizedUserId);
            List<Object> allEntities = entityManager.findAllEntitiesForUser(userId);
            logger.debug("Found {} entities across all types for user: {}", allEntities.size(), sanitizedUserId);

            if (allEntities.isEmpty()) {
                logger.warn("Export request failed - no data exists for user: {}", sanitizedUserId);
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "No data found for user: " + sanitizedUserId));
            }

            // Register all found entities with GDPR service
            logger.debug("Registering {} entities with GDPR service", allEntities.size());
            allEntities.forEach(gdprService::registerEntity);

            // Export data
            logger.debug("Extracting exportable fields from entities");
            GDPRDataExport export = gdprService.exportData(userId);

            if (export.getData().isEmpty()) {
                logger.warn("Export completed but no exportable fields found for user: {}", sanitizedUserId);
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "No data found for user: " + sanitizedUserId));
            }

            logger.info("Data export completed successfully for user: {} - exported {} entity types",
                       sanitizedUserId, export.getData().size());
            return ResponseEntity.ok(export);
        } catch (Exception e) {
            logger.error("Data export operation failed for user {}: {}", sanitizedUserId, e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("error", "Failed to export data: " + e.getMessage()));
        }
    }

    /**
     * Export data as JSON string
     */
    @GetMapping("/export/{userId}/json")
    @Transactional(readOnly = true)
    public ResponseEntity<?> exportDataAsJson(@PathVariable @NotBlank(message = "User ID cannot be blank") String userId) {
        String sanitizedUserId = sanitizeForLogging(userId);
        logger.info("Starting JSON export for user: {}", sanitizedUserId);

        try {
            logger.debug("Discovering and registering GDPR entities");
            List<Object> allEntities = entityManager.findAllEntitiesForUser(userId);
            allEntities.forEach(gdprService::registerEntity);

            logger.debug("Serializing export data to JSON format");
            String jsonExport = gdprService.exportDataAsJson(userId);

            logger.info("JSON export completed successfully for user: {}", sanitizedUserId);
            return ResponseEntity.ok()
                .header("Content-Type", "application/json")
                .body(jsonExport);
        } catch (Exception e) {
            logger.error("JSON export operation failed for user {}: {}", sanitizedUserId, e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("error", "Failed to export data: " + e.getMessage()));
        }
    }

    /**
     * Anonymize user data (soft delete).
     */
    @PostMapping("/anonymize/{userId}")
    @Transactional(rollbackFor = Exception.class)
    public ResponseEntity<?> anonymizeData(@PathVariable @NotBlank(message = "User ID cannot be blank") String userId) {
        String sanitizedUserId = sanitizeForLogging(userId);
        logger.info("Starting data anonymization for user: {} (GDPR compliant soft delete)", sanitizedUserId);

        try {
            logger.debug("Discovering all GDPR entities for user: {}", sanitizedUserId);
            List<Object> allEntities = entityManager.findAllEntitiesForUser(userId);
            logger.debug("Discovered {} entities for anonymization", allEntities.size());

            // Check if user exists
            if (allEntities.isEmpty()) {
                logger.warn("Anonymization request failed - no data exists for user: {}", sanitizedUserId);
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of(
                        "error", "User not found",
                        "userId", sanitizedUserId,
                        "message", "No data exists for the specified user ID"
                    ));
            }

            // Register with GDPR service
            logger.debug("Registering entities with GDPR service for anonymization");
            allEntities.forEach(gdprService::registerEntity);

            // Anonymize
            logger.debug("Anonymizing PII fields across all entities");
            int anonymizedCount = gdprService.anonymizeData(userId);
            logger.debug("Anonymized {} entities - now persisting changes", anonymizedCount);

            // Save anonymized entities back to database
            int savedCount = 0;
            int failedCount = 0;
            StringBuilder errorLog = new StringBuilder();

            for (Object entity : allEntities) {
                try {
                    jpaEntityManager.merge(entity);
                    savedCount++;
                    logger.trace("Persisted anonymized entity: {}", entity.getClass().getSimpleName());
                } catch (Exception e) {
                    failedCount++;
                    String entityType = entity.getClass().getSimpleName();
                    errorLog.append(String.format("%s save failed: %s; ", entityType, e.getMessage()));
                    logger.error("Failed to persist anonymized entity {}: {}", entityType, e.getMessage(), e);
                }
            }

            // If any saves failed, rollback transaction
            if (failedCount > 0) {
                logger.error("Anonymization incomplete - {} entities failed to save, triggering rollback", failedCount);
                throw new RuntimeException(String.format(
                    "Anonymization incomplete: %d entities failed to save. Errors: %s",
                    failedCount, errorLog.toString()
                ));
            }

            logger.info("Anonymization completed successfully for user: {} - {} entities anonymized and saved",
                       sanitizedUserId, savedCount);

            return ResponseEntity.ok(Map.of(
                "message", "Data anonymized successfully",
                "userId", sanitizedUserId,
                "entitiesAnonymized", anonymizedCount,
                "entitiesSaved", savedCount
            ));
        } catch (RuntimeException e) {
            // Transaction will be rolled back automatically
            logger.error("Anonymization operation failed for user {} - transaction rolled back: {}",
                        sanitizedUserId, e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("error", "Failed to anonymize data: " + e.getMessage()));
        } catch (Exception e) {
            logger.error("Unexpected error during anonymization for user {}: {}", sanitizedUserId, e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("error", "Failed to anonymize data: " + e.getMessage()));
        }
    }

    /**
     * Delete user data (Right to be Forgotten).
     */
    @DeleteMapping("/delete/{userId}")
    @Transactional(rollbackFor = Exception.class)
    public ResponseEntity<?> deleteData(@PathVariable @NotBlank(message = "User ID cannot be blank") String userId) {
        String sanitizedUserId = sanitizeForLogging(userId);
        logger.info("Starting data deletion for user: {} (GDPR Right to be Forgotten)", sanitizedUserId);

        try {
            logger.debug("Discovering all GDPR entities for user: {}", sanitizedUserId);
            List<Object> allEntities = entityManager.findAllEntitiesForUser(userId);
            logger.debug("Found {} entities to delete", allEntities.size());

            // Check if user exists
            if (allEntities.isEmpty()) {
                logger.warn("Deletion request failed - no data exists for user: {}", sanitizedUserId);
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of(
                        "error", "User not found",
                        "userId", sanitizedUserId,
                        "message", "No data exists for the specified user ID"
                    ));
            }

            // Register with GDPR service for audit
            logger.debug("Registering entities with GDPR service for audit logging");
            allEntities.forEach(gdprService::registerEntity);
            gdprService.deleteData(userId);

            // Delete from database
            logger.debug("Deleting all entities from database");
            int deletedCount = entityManager.deleteAllEntitiesForUser(userId);

            logger.info("Data deletion completed successfully for user: {} - {} entities permanently removed",
                       sanitizedUserId, deletedCount);

            return ResponseEntity.ok(Map.of(
                "message", "Data deleted successfully (Right to be Forgotten)",
                "userId", sanitizedUserId,
                "entitiesDeleted", deletedCount
            ));
        } catch (RuntimeException e) {
            // Transaction will be rolled back automatically
            logger.error("Deletion operation failed for user {} - transaction rolled back: {}",
                        sanitizedUserId, e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("error", "Failed to delete data: " + e.getMessage()));
        } catch (Exception e) {
            logger.error("Unexpected error during deletion for user {}: {}", sanitizedUserId, e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("error", "Failed to delete data: " + e.getMessage()));
        }
    }

    /**
     * Record user consent.
     */
    @PostMapping("/consent/{userId}")
    @Transactional(rollbackFor = Exception.class)
    public ResponseEntity<?> recordConsent(
        @PathVariable @NotBlank(message = "User ID cannot be blank") String userId,
        @RequestParam @NotBlank(message = "Entity type cannot be blank") String entityType,
        @RequestParam boolean consent,
        @RequestParam(defaultValue = "User requested") String purpose
    ) {
        try {
            String sanitizedUserId = sanitizeForLogging(userId);
            String sanitizedEntityType = sanitizeForLogging(entityType);

            gdprService.recordConsent(userId, entityType, consent, purpose);

            logger.info("Consent {} for user: {}, entity: {}",
                       consent ? "granted" : "revoked", sanitizedUserId, sanitizedEntityType);

            return ResponseEntity.ok(Map.of(
                "message", "Consent recorded successfully",
                "userId", sanitizedUserId,
                "entityType", sanitizedEntityType,
                "consent", consent,
                "purpose", purpose
            ));
        } catch (Exception e) {
            logger.error("Failed to record consent for user {}: {}", userId, e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("error", "Failed to record consent: " + e.getMessage()));
        }
    }

    /**
     * Check if user has given consent
     */
    @GetMapping("/consent/{userId}/{entityType}")
    public ResponseEntity<?> checkConsent(
        @PathVariable @NotBlank(message = "User ID cannot be blank") String userId,
        @PathVariable @NotBlank(message = "Entity type cannot be blank") String entityType
    ) {
        boolean hasConsent = gdprService.hasConsent(userId, entityType);

        return ResponseEntity.ok(Map.of(
            "userId", sanitizeForLogging(userId),
            "entityType", sanitizeForLogging(entityType),
            "hasConsent", hasConsent
        ));
    }

    /**
     * Get audit logs for a specific user
     */
    @GetMapping("/audit/{userId}")
    public ResponseEntity<List<AuditLog>> getAuditLogs(@PathVariable @NotBlank(message = "User ID cannot be blank") String userId) {
        String sanitizedUserId = sanitizeForLogging(userId);
        logger.debug("Retrieving audit logs for user: {}", sanitizedUserId);
        List<AuditLog> logs = gdprService.getAuditLogs(userId);
        logger.info("Retrieved {} audit log entries for user: {}", logs.size(), sanitizedUserId);
        return ResponseEntity.ok(logs);
    }

    /**
     * Get all audit logs
     */
    @GetMapping("/audit")
    public ResponseEntity<List<AuditLog>> getAllAuditLogs() {
        logger.debug("Retrieving all audit logs from database");
        List<AuditLog> logs = gdprService.getAllAuditLogs();
        logger.info("Retrieved {} total audit log entries", logs.size());
        return ResponseEntity.ok(logs);
    }

    /**
     * Health check endpoint
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of(
            "status", "UP",
            "service", "GDPR POC",
            "database", "H2 In-Memory"
        ));
    }

    /**
     * List all GDPR entity types registered in the system.
     */
    @GetMapping("/entities")
    public ResponseEntity<Map<String, Object>> getAllEntityTypes() {
        List<String> entityTypes = entityManager.getAllEntityTypes();
        return ResponseEntity.ok(Map.of(
            "message", "All registered GDPR entities",
            "count", entityTypes.size(),
            "entities", entityTypes
        ));
    }

    /**
     * Get data summary for a user.
     */
    @GetMapping("/summary/{userId}")
    public ResponseEntity<?> getDataSummary(@PathVariable @NotBlank(message = "User ID cannot be blank") String userId) {
        Map<String, Integer> summary = entityManager.getEntitySummary(userId);
        boolean hasData = entityManager.hasAnyData(userId);

        return ResponseEntity.ok(Map.of(
            "userId", sanitizeForLogging(userId),
            "hasData", hasData,
            "summary", summary
        ));
    }

    /**
     * Sanitize input for logging to prevent log injection attacks.
     * Removes newlines and carriage returns that could be used for log forging.
     */
    private String sanitizeForLogging(String input) {
        if (input == null) {
            return "null";
        }
        return input.replaceAll("[\r\n]", "_");
    }
}
