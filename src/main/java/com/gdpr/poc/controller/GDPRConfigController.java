package com.gdpr.poc.controller;

import com.gdpr.poc.model.GDPRFieldConfig;
import com.gdpr.poc.service.GDPRFieldConfigService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * REST API for runtime GDPR field configuration.
 */
@RestController
@RequestMapping("/api/gdpr/config")
public class GDPRConfigController {

    private static final Logger logger = LoggerFactory.getLogger(GDPRConfigController.class);

    @Autowired
    private GDPRFieldConfigService configService;

    /**
     * Mark a field as PII at runtime.
     *
     * Example:
     * POST /api/gdpr/config/mark-as-pii
     * {
     *   "entityName": "User",
     *   "fieldName": "loginCount",
     *   "dataCategory": "BEHAVIORAL",
     *   "exportable": true,
     *   "anonymizable": true,
     *   "anonymizationValue": "0",
     *   "description": "Login count tracks user behavior",
     *   "changedBy": "admin",
     *   "reason": "Compliance audit requirement"
     * }
     */
    @PostMapping("/mark-as-pii")
    public ResponseEntity<?> markFieldAsPii(@RequestBody Map<String, Object> request) {
        try {
            String entityName = (String) request.get("entityName");
            String fieldName = (String) request.get("fieldName");
            String dataCategory = (String) request.getOrDefault("dataCategory", "BEHAVIORAL");

            // Safe type conversion for boolean fields
            boolean exportable = parseBooleanSafely(request.get("exportable"), true);
            boolean anonymizable = parseBooleanSafely(request.get("anonymizable"), true);

            String anonymizationValue = (String) request.get("anonymizationValue");
            String description = (String) request.get("description");
            String changedBy = (String) request.getOrDefault("changedBy", "system");
            String reason = (String) request.get("reason");

            // Validate required fields
            if (entityName == null || fieldName == null) {
                return ResponseEntity.badRequest()
                        .body(error("entityName and fieldName are required"));
            }

            // Mark as PII
            GDPRFieldConfig config = configService.markAsPii(
                    entityName, fieldName, dataCategory,
                    exportable, anonymizable, anonymizationValue,
                    description, changedBy, reason
            );

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "Field marked as PII successfully");
            response.put("field", entityName + "." + fieldName);
            response.put("config", config);

            logger.info("Marked field as PII: {}.{}", entityName, fieldName);

            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException e) {
            logger.error("Validation error: {}", e.getMessage());
            return ResponseEntity.badRequest()
                    .body(error(e.getMessage()));
        } catch (Exception e) {
            logger.error("Error marking field as PII", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(error("Failed to mark field as PII: " + e.getMessage()));
        }
    }

    /**
     * Remove PII marking from a field.
     *
     * Example:
     * POST /api/gdpr/config/remove-pii
     * {
     *   "entityName": "User",
     *   "fieldName": "loginCount",
     *   "changedBy": "admin",
     *   "reason": "Field no longer considered PII"
     * }
     */
    @PostMapping("/remove-pii")
    public ResponseEntity<?> removePiiMarking(@RequestBody Map<String, Object> request) {
        try {
            String entityName = (String) request.get("entityName");
            String fieldName = (String) request.get("fieldName");
            String changedBy = (String) request.getOrDefault("changedBy", "system");
            String reason = (String) request.get("reason");

            if (entityName == null || fieldName == null) {
                return ResponseEntity.badRequest()
                        .body(error("entityName and fieldName are required"));
            }

            GDPRFieldConfig config = configService.removePiiMarking(
                    entityName, fieldName, changedBy, reason
            );

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "PII marking removed successfully");
            response.put("field", entityName + "." + fieldName);
            response.put("config", config);

            logger.info("Removed PII marking: {}.{}", entityName, fieldName);

            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException e) {
            logger.error("Validation error: {}", e.getMessage());
            return ResponseEntity.badRequest()
                    .body(error(e.getMessage()));
        } catch (Exception e) {
            logger.error("Error removing PII marking", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(error("Failed to remove PII marking: " + e.getMessage()));
        }
    }

    /**
     * Get all fields marked as PII at runtime.
     *
     * GET /api/gdpr/config/pii-fields
     */
    @GetMapping("/pii-fields")
    public ResponseEntity<?> getAllPiiFields() {
        try {
            List<GDPRFieldConfig> piiFields = configService.getAllPiiFields();

            Map<String, Object> response = new HashMap<>();
            response.put("count", piiFields.size());
            response.put("fields", piiFields);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("Error retrieving PII fields", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(error("Failed to retrieve PII fields: " + e.getMessage()));
        }
    }

    /**
     * Get configuration for a specific field.
     *
     * GET /api/gdpr/config/field?entity=User&field=loginCount
     */
    @GetMapping("/field")
    public ResponseEntity<?> getFieldConfig(
            @RequestParam String entity,
            @RequestParam String field) {
        try {
            Map<String, Object> metadata = configService.getFieldMetadata(entity, field);

            return ResponseEntity.ok(metadata);

        } catch (Exception e) {
            logger.error("Error retrieving field config", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(error("Failed to retrieve field config: " + e.getMessage()));
        }
    }

    /**
     * Get all configurations for an entity.
     *
     * GET /api/gdpr/config/entity/User
     */
    @GetMapping("/entity/{entityName}")
    public ResponseEntity<?> getEntityConfigs(@PathVariable String entityName) {
        try {
            List<GDPRFieldConfig> configs = configService.getEntityConfigs(entityName);

            Map<String, Object> response = new HashMap<>();
            response.put("entityName", entityName);
            response.put("count", configs.size());
            response.put("configurations", configs);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("Error retrieving entity configs", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(error("Failed to retrieve entity configs: " + e.getMessage()));
        }
    }

    /**
     * Get all fields for an entity with their current PII status.
     * This shows BOTH annotation-based and runtime-configured PII fields.
     *
     * GET /api/gdpr/config/entity-fields/User
     */
    @GetMapping("/entity-fields/{entityName}")
    public ResponseEntity<?> getAllFieldsWithStatus(@PathVariable String entityName) {
        try {
            List<Map<String, Object>> fields = configService.getAllFieldsWithStatus(entityName);

            Map<String, Object> response = new HashMap<>();
            response.put("entityName", entityName);
            response.put("count", fields.size());
            response.put("fields", fields);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("Error retrieving entity fields", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(error("Failed to retrieve entity fields: " + e.getMessage()));
        }
    }

    /**
     * Delete runtime configuration for a field.
     *
     * DELETE /api/gdpr/config/field?entity=User&field=loginCount
     */
    @DeleteMapping("/field")
    public ResponseEntity<?> deleteFieldConfig(
            @RequestParam String entity,
            @RequestParam String field) {
        try {
            configService.deleteConfig(entity, field);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "Configuration deleted successfully");
            response.put("field", entity + "." + field);

            logger.info("Deleted config: {}.{}", entity, field);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("Error deleting field config", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(error("Failed to delete field config: " + e.getMessage()));
        }
    }

    /**
     * Clear cache (use after bulk updates).
     *
     * POST /api/gdpr/config/clear-cache
     */
    @PostMapping("/clear-cache")
    public ResponseEntity<?> clearCache() {
        try {
            configService.clearCache();

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "Cache cleared successfully");

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("Error clearing cache", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(error("Failed to clear cache: " + e.getMessage()));
        }
    }

    /**
     * Sync annotation-based PII fields to database (one-time migration).
     *
     * POST /api/gdpr/config/sync-from-annotations
     *
     * This is a migration tool to import @GDPRData annotated fields
     * into the database for full runtime control.
     */
    @PostMapping("/sync-from-annotations")
    public ResponseEntity<?> syncFromAnnotations(@RequestParam(defaultValue = "admin") String syncedBy) {
        try {
            int syncedCount = configService.syncFromAnnotations(syncedBy);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "Synced annotation-based PII fields to database");
            response.put("syncedCount", syncedCount);
            response.put("syncedBy", syncedBy);

            logger.info("Synced {} annotation-based fields to database", syncedCount);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("Error syncing from annotations", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(error("Failed to sync from annotations: " + e.getMessage()));
        }
    }

    /**
     * Health check for config service.
     *
     * GET /api/gdpr/config/health
     */
    @GetMapping("/health")
    public ResponseEntity<?> health() {
        Map<String, Object> response = new HashMap<>();
        response.put("status", "UP");
        response.put("service", "GDPR Runtime Configuration");

        return ResponseEntity.ok(response);
    }

    // Helper method for error responses
    private Map<String, Object> error(String message) {
        Map<String, Object> error = new HashMap<>();
        error.put("success", false);
        error.put("error", message);
        return error;
    }

    /**
     * Safely parse boolean values from request parameters.
     * Handles both Boolean objects and String representations.
     *
     * @param value The value to parse (can be Boolean, String, or null)
     * @param defaultValue The default value if parsing fails or value is null
     * @return The parsed boolean value
     */
    private boolean parseBooleanSafely(Object value, boolean defaultValue) {
        if (value == null) {
            return defaultValue;
        }

        if (value instanceof Boolean) {
            return (Boolean) value;
        }

        if (value instanceof String) {
            String strValue = ((String) value).toLowerCase().trim();
            if ("true".equals(strValue) || "1".equals(strValue) || "yes".equals(strValue)) {
                return true;
            }
            if ("false".equals(strValue) || "0".equals(strValue) || "no".equals(strValue)) {
                return false;
            }
        }

        // If we can't parse it, log a warning and return default
        logger.warn("Could not parse boolean value: {} (type: {}), using default: {}",
                value, value.getClass().getSimpleName(), defaultValue);
        return defaultValue;
    }
}
