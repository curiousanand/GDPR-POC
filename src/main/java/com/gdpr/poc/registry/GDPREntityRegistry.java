package com.gdpr.poc.registry;

import com.gdpr.poc.annotations.GDPREntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Registry that maintains metadata for all GDPR entities.
 * Automatically discovers entities at application startup.
 *
 * This is the KEY component that enables zero-code-change architecture:
 * - Scans for @GDPREntity classes
 * - Finds their repositories
 * - Stores metadata for automatic processing
 */
@Component
public class GDPREntityRegistry {

    private static final Logger logger = LoggerFactory.getLogger(GDPREntityRegistry.class);

    @Autowired
    private ApplicationContext applicationContext;

    private final Map<String, GDPREntityMetadata> entities = new HashMap<>();

    /**
     * Initialize the registry after Spring context is fully loaded.
     * This runs automatically at application startup.
     */
    @EventListener
    public void onApplicationEvent(ContextRefreshedEvent event) {
        logger.info("========================================");
        logger.info("Initializing GDPR Entity Registry...");
        logger.info("========================================");

        discoverGDPREntities();

        logger.info("========================================");
        logger.info("GDPR Entity Registry initialized");
        logger.info("Registered {} GDPR entities", entities.size());
        entities.keySet().forEach(name -> logger.info("  - {}", name));
        logger.info("========================================");
    }

    /**
     * Discover all GDPR entities and their repositories
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private void discoverGDPREntities() {
        // Get all JpaRepository beans
        Map<String, JpaRepository> repositories = applicationContext.getBeansOfType(JpaRepository.class);

        for (JpaRepository<?, ?> repository : repositories.values()) {
            // Get the entity class from the repository
            Class<?> entityClass = getEntityClassFromRepository(repository);

            if (entityClass != null && entityClass.isAnnotationPresent(GDPREntity.class)) {
                registerEntity(entityClass, repository);
            }
        }
    }

    /**
     * Get the entity class from a repository instance
     */
    private Class<?> getEntityClassFromRepository(JpaRepository<?, ?> repository) {
        try {
            // Get the repository interface
            Class<?>[] interfaces = repository.getClass().getInterfaces();

            for (Class<?> iface : interfaces) {
                // Check if it's a JpaRepository
                if (JpaRepository.class.isAssignableFrom(iface)) {
                    // Get generic type parameters
                    java.lang.reflect.Type[] genericInterfaces = iface.getGenericInterfaces();

                    for (java.lang.reflect.Type genericInterface : genericInterfaces) {
                        if (genericInterface instanceof java.lang.reflect.ParameterizedType) {
                            java.lang.reflect.ParameterizedType paramType = (java.lang.reflect.ParameterizedType) genericInterface;
                            java.lang.reflect.Type[] typeArgs = paramType.getActualTypeArguments();

                            if (typeArgs.length > 0 && typeArgs[0] instanceof Class) {
                                return (Class<?>) typeArgs[0];
                            }
                        }
                    }
                }
            }

            // Fallback: try to get from repository's own generic interfaces
            java.lang.reflect.Type[] genericInterfaces = repository.getClass().getGenericInterfaces();
            for (java.lang.reflect.Type genericInterface : genericInterfaces) {
                if (genericInterface instanceof java.lang.reflect.ParameterizedType) {
                    java.lang.reflect.ParameterizedType paramType = (java.lang.reflect.ParameterizedType) genericInterface;

                    if (paramType.getRawType().equals(JpaRepository.class) ||
                        JpaRepository.class.isAssignableFrom((Class<?>) paramType.getRawType())) {
                        java.lang.reflect.Type[] typeArgs = paramType.getActualTypeArguments();

                        if (typeArgs.length > 0 && typeArgs[0] instanceof Class) {
                            return (Class<?>) typeArgs[0];
                        }
                    }
                }
            }
        } catch (Exception e) {
            logger.debug("Could not extract entity class from repository", e);
        }

        return null;
    }

    /**
     * Register a single GDPR entity
     */
    private void registerEntity(Class<?> entityClass, JpaRepository<?, ?> repository) {
        try {
            GDPREntityMetadata metadata = new GDPREntityMetadata(entityClass, repository);
            entities.put(entityClass.getSimpleName(), metadata);
            logger.info("✓ Registered GDPR entity: {} (subject field: {})",
                    metadata.getEntityName(), metadata.getSubjectFieldName());
        } catch (Exception e) {
            logger.error("✗ Failed to register GDPR entity: {}", entityClass.getSimpleName(), e);
        }
    }

    /**
     * Get metadata for a specific entity type
     */
    public GDPREntityMetadata getEntity(String entityName) {
        return entities.get(entityName);
    }

    /**
     * Get all registered GDPR entities
     */
    public Collection<GDPREntityMetadata> getAllEntities() {
        return entities.values();
    }

    /**
     * Get list of all entity names
     */
    public Set<String> getAllEntityNames() {
        return entities.keySet();
    }

    /**
     * Check if an entity is registered
     */
    public boolean hasEntity(String entityName) {
        return entities.containsKey(entityName);
    }

    /**
     * Get count of registered entities
     */
    public int getEntityCount() {
        return entities.size();
    }
}
