package com.gdpr.poc.registry;

import com.gdpr.poc.annotations.GDPRSubject;
import org.springframework.data.jpa.repository.JpaRepository;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * Metadata about a GDPR entity.
 * Contains information needed to automatically process any entity
 * without hardcoding entity-specific logic.
 */
public class GDPREntityMetadata {
    private final Class<?> entityClass;
    private final String entityName;
    private final Field subjectField;
    private final JpaRepository<?, ?> repository;
    private final Method findBySubjectMethod;
    private final Method deleteBySubjectMethod;

    public GDPREntityMetadata(Class<?> entityClass, JpaRepository<?, ?> repository) {
        this.entityClass = entityClass;
        this.entityName = entityClass.getSimpleName();
        this.repository = repository;
        this.subjectField = findSubjectField(entityClass);

        // Find repository methods dynamically
        this.findBySubjectMethod = findRepositoryMethod("findBy" + capitalize(subjectField.getName()));
        this.deleteBySubjectMethod = findRepositoryMethod("deleteBy" + capitalize(subjectField.getName()));
    }

    /**
     * Find the field marked with @GDPRSubject annotation
     */
    private Field findSubjectField(Class<?> clazz) {
        for (Field field : clazz.getDeclaredFields()) {
            if (field.isAnnotationPresent(GDPRSubject.class)) {
                field.setAccessible(true);
                return field;
            }
        }
        throw new IllegalStateException("No @GDPRSubject field found in " + clazz.getName());
    }

    /**
     * Find repository method by name
     */
    private Method findRepositoryMethod(String methodName) {
        try {
            return repository.getClass().getMethod(methodName, String.class);
        } catch (NoSuchMethodException e) {
            // Method might not exist (e.g., deleteByUserId might not be defined)
            return null;
        }
    }

    /**
     * Find all entities for a given subject ID
     */
    @SuppressWarnings("unchecked")
    public List<Object> findBySubject(String subjectId) {
        try {
            if (findBySubjectMethod != null) {
                Object result = findBySubjectMethod.invoke(repository, subjectId);
                if (result instanceof List) {
                    return (List<Object>) result;
                } else if (result instanceof java.util.Optional) {
                    // Handle Optional<Entity> return type
                    java.util.Optional<?> optional = (java.util.Optional<?>) result;
                    List<Object> list = new ArrayList<>();
                    optional.ifPresent(list::add);
                    return list;
                } else if (result != null) {
                    // Single result wrapped in list
                    List<Object> list = new ArrayList<>();
                    list.add(result);
                    return list;
                }
            }
            return new ArrayList<>();
        } catch (Exception e) {
            throw new RuntimeException("Failed to find entities for subject: " + subjectId, e);
        }
    }

    /**
     * Delete all entities for a given subject ID
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void deleteBySubject(String subjectId) {
        try {
            if (deleteBySubjectMethod != null) {
                deleteBySubjectMethod.invoke(repository, subjectId);
            } else {
                // Fallback: Find and delete manually
                List<Object> entities = findBySubject(subjectId);
                for (Object entity : entities) {
                    // Raw type cast to work with generic repository
                    ((JpaRepository) repository).delete(entity);
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to delete entities for subject: " + subjectId, e);
        }
    }

    /**
     * Get the subject ID from an entity instance
     */
    public String getSubjectId(Object entity) {
        try {
            Object value = subjectField.get(entity);
            return value != null ? value.toString() : null;
        } catch (IllegalAccessException e) {
            throw new RuntimeException("Failed to get subject ID from entity", e);
        }
    }

    private String capitalize(String str) {
        if (str == null || str.isEmpty()) {
            return str;
        }
        return Character.toUpperCase(str.charAt(0)) + str.substring(1);
    }

    // Getters

    public Class<?> getEntityClass() {
        return entityClass;
    }

    public String getEntityName() {
        return entityName;
    }

    public Field getSubjectField() {
        return subjectField;
    }

    public String getSubjectFieldName() {
        return subjectField.getName();
    }

    public JpaRepository<?, ?> getRepository() {
        return repository;
    }

    @Override
    public String toString() {
        return "GDPREntityMetadata{" +
                "entityName='" + entityName + '\'' +
                ", subjectField='" + subjectField.getName() + '\'' +
                '}';
    }
}
