package com.gdpr.poc.registry;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * High-level manager for GDPR entity operations.
 *
 * This provides a simple API that works with ANY entity type:
 * - findAllEntitiesForUser(userId) - Finds ALL entities for a user
 * - deleteAllEntitiesForUser(userId) - Deletes ALL entities for a user
 *
 * NO MATTER how many entity types you add, these methods work automatically!
 *
 * This is the KEY to zero-code-change architecture.
 */
@Service
public class GDPREntityManager {

    private static final Logger logger = LoggerFactory.getLogger(GDPREntityManager.class);

    @Autowired
    private GDPREntityRegistry registry;

    /**
     * Find ALL entities for a given user across ALL entity types.
     *
     * Example: For user "USR001", this might return:
     * - 1 User entity
     * - 2 Order entities
     * - 3 Payment entities
     * - 1 Address entity
     *
     * All automatically discovered, no code changes needed!
     */
    public List<Object> findAllEntitiesForUser(String userId) {
        List<Object> allEntities = new ArrayList<>();

        logger.debug("Finding all entities for user: {}", userId);

        for (GDPREntityMetadata metadata : registry.getAllEntities()) {
            try {
                List<Object> entities = metadata.findBySubject(userId);
                if (!entities.isEmpty()) {
                    logger.debug("  Found {} {} entities", entities.size(), metadata.getEntityName());
                    allEntities.addAll(entities);
                }
            } catch (Exception e) {
                logger.error("Error finding {} entities for user {}", metadata.getEntityName(), userId, e);
            }
        }

        logger.debug("Total entities found for user {}: {}", userId, allEntities.size());
        return allEntities;
    }

    /**
     * Delete ALL entities for a given user across ALL entity types.
     *
     * This implements the "Right to be Forgotten" - complete data erasure.
     */
    public int deleteAllEntitiesForUser(String userId) {
        int deletedCount = 0;

        logger.info("Deleting all entities for user: {}", userId);

        for (GDPREntityMetadata metadata : registry.getAllEntities()) {
            try {
                List<Object> entities = metadata.findBySubject(userId);
                if (!entities.isEmpty()) {
                    metadata.deleteBySubject(userId);
                    deletedCount += entities.size();
                    logger.info("  Deleted {} {} entities", entities.size(), metadata.getEntityName());
                }
            } catch (Exception e) {
                logger.error("Error deleting {} entities for user {}", metadata.getEntityName(), userId, e);
            }
        }

        logger.info("Total entities deleted for user {}: {}", userId, deletedCount);
        return deletedCount;
    }

    /**
     * Get a summary of all entities for a user.
     *
     * Returns: Map<EntityType, Count>
     * Example: {"User": 1, "Order": 2, "Payment": 3}
     */
    public Map<String, Integer> getEntitySummary(String userId) {
        Map<String, Integer> summary = new HashMap<>();

        for (GDPREntityMetadata metadata : registry.getAllEntities()) {
            try {
                List<Object> entities = metadata.findBySubject(userId);
                summary.put(metadata.getEntityName(), entities.size());
            } catch (Exception e) {
                logger.error("Error getting summary for {}", metadata.getEntityName(), e);
                summary.put(metadata.getEntityName(), 0);
            }
        }

        return summary;
    }

    /**
     * Check if a user has any data in the system
     */
    public boolean hasAnyData(String userId) {
        for (GDPREntityMetadata metadata : registry.getAllEntities()) {
            try {
                List<Object> entities = metadata.findBySubject(userId);
                if (!entities.isEmpty()) {
                    return true;
                }
            } catch (Exception e) {
                logger.error("Error checking data for {}", metadata.getEntityName(), e);
            }
        }
        return false;
    }

    /**
     * Get list of all registered GDPR entity types
     */
    public List<String> getAllEntityTypes() {
        return new ArrayList<>(registry.getAllEntityNames());
    }

    /**
     * Get detailed information about all entities for a user
     */
    public Map<String, List<Object>> getAllEntitiesGrouped(String userId) {
        Map<String, List<Object>> grouped = new HashMap<>();

        for (GDPREntityMetadata metadata : registry.getAllEntities()) {
            try {
                List<Object> entities = metadata.findBySubject(userId);
                grouped.put(metadata.getEntityName(), entities);
            } catch (Exception e) {
                logger.error("Error getting {} entities", metadata.getEntityName(), e);
                grouped.put(metadata.getEntityName(), new ArrayList<>());
            }
        }

        return grouped;
    }
}
