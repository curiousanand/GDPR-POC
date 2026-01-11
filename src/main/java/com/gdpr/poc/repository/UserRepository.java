package com.gdpr.poc.repository;

import com.gdpr.poc.demo.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * JPA Repository for User entity.
 * Provides database access methods for User CRUD operations.
 */
@Repository
public interface UserRepository extends JpaRepository<User, String> {

    /**
     * Find user by user ID
     */
    Optional<User> findByUserId(String userId);

    /**
     * Find all users by account status
     */
    List<User> findByAccountStatus(String status);

    /**
     * Find users by email
     */
    Optional<User> findByEmail(String email);

    /**
     * Check if user exists by user ID
     */
    boolean existsByUserId(String userId);

    /**
     * Delete user by user ID
     */
    @Transactional
    @Modifying
    void deleteByUserId(String userId);
}
