package com.gdpr.poc.repository;

import com.gdpr.poc.demo.Order;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * JPA Repository for Order entity.
 * Provides database access methods for Order CRUD operations.
 */
@Repository
public interface OrderRepository extends JpaRepository<Order, String> {

    /**
     * Find all orders for a specific user
     */
    List<Order> findByUserId(String userId);

    /**
     * Find orders by status
     */
    List<Order> findByOrderStatus(String status);

    /**
     * Count orders for a user
     */
    long countByUserId(String userId);

    /**
     * Delete all orders for a user
     */
    @Transactional
    @Modifying
    void deleteByUserId(String userId);
}
