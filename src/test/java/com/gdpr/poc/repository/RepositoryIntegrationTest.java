package com.gdpr.poc.repository;

import com.gdpr.poc.audit.AuditLog;
import com.gdpr.poc.demo.Order;
import com.gdpr.poc.demo.User;
import com.gdpr.poc.model.ConsentRecord;
import com.gdpr.poc.model.GDPRFieldConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Comprehensive repository tests for all data access layers.
 * Tests JPA queries, persistence, and database integrity.
 */
@DataJpaTest
@ActiveProfiles("test")
public class RepositoryIntegrationTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private ConsentRecordRepository consentRecordRepository;

    @Autowired
    private GDPRFieldConfigRepository fieldConfigRepository;

    @BeforeEach
    public void setUp() {
        // Clean up before each test
        consentRecordRepository.deleteAll();
        auditLogRepository.deleteAll();
        orderRepository.deleteAll();
        userRepository.deleteAll();
        fieldConfigRepository.deleteAll();
    }

    // ========== User Repository Tests ==========

    @Test
    public void testUserRepository_SaveAndFindByUserId() {
        User user = new User(
            "USR001",
            "John Doe",
            "john@example.com",
            "555-1234",
            "123 Main St",
            "1990-01-01",
            "192.168.1.1"
        );

        userRepository.save(user);
        entityManager.flush();

        Optional<User> found = userRepository.findByUserId("USR001");
        assertTrue(found.isPresent());
        assertEquals("John Doe", found.get().getFullName());
        assertEquals("john@example.com", found.get().getEmail());
    }

    @Test
    public void testUserRepository_FindByUserId_NotFound() {
        Optional<User> found = userRepository.findByUserId("NONEXISTENT");
        assertFalse(found.isPresent());
    }

    @Test
    public void testUserRepository_FindAll() {
        User user1 = new User("USR001", "User 1", "user1@test.com", "555-0001", "Address 1", "1990-01-01", "192.168.1.1");
        User user2 = new User("USR002", "User 2", "user2@test.com", "555-0002", "Address 2", "1991-02-02", "192.168.1.2");

        userRepository.saveAll(Arrays.asList(user1, user2));
        entityManager.flush();

        List<User> users = userRepository.findAll();
        assertEquals(2, users.size());
    }

    @Test
    public void testUserRepository_DeleteByUserId() {
        User user = new User("USR001", "Delete Test", "delete@test.com", "555-DEL", "Address", "1990-01-01", "192.168.1.1");
        userRepository.save(user);
        entityManager.flush();

        userRepository.deleteByUserId("USR001");
        entityManager.flush();

        assertFalse(userRepository.findByUserId("USR001").isPresent());
    }

    // ========== Order Repository Tests ==========

    @Test
    public void testOrderRepository_SaveAndFindByUserId() {
        Order order1 = new Order("USR001", "ORD001", "123 Ship St", "****-1234", "Item 1", 99.99);
        Order order2 = new Order("USR001", "ORD002", "456 Ship St", "****-5678", "Item 2", 149.99);

        orderRepository.saveAll(Arrays.asList(order1, order2));
        entityManager.flush();

        List<Order> orders = orderRepository.findByUserId("USR001");
        assertEquals(2, orders.size());
    }

    @Test
    public void testOrderRepository_FindByUserId_Empty() {
        List<Order> orders = orderRepository.findByUserId("NONEXISTENT");
        assertTrue(orders.isEmpty());
    }

    @Test
    public void testOrderRepository_DeleteByUserId() {
        Order order1 = new Order("USR001", "ORD001", "Address", "****-1234", "Item", 99.99);
        Order order2 = new Order("USR002", "ORD002", "Address", "****-5678", "Item", 149.99);

        orderRepository.saveAll(Arrays.asList(order1, order2));
        entityManager.flush();

        orderRepository.deleteByUserId("USR001");
        entityManager.flush();

        assertEquals(0, orderRepository.findByUserId("USR001").size());
        assertEquals(1, orderRepository.findByUserId("USR002").size());
    }

    // ========== Audit Log Repository Tests ==========

    @Test
    public void testAuditLogRepository_SaveAndFindBySubjectId() {
        AuditLog log = new AuditLog(
            "USR001",
            AuditLog.GDPROperation.DATA_EXPORT,
            Arrays.asList("User", "Order"),
            "System"
        );

        auditLogRepository.save(log);
        entityManager.flush();

        List<AuditLog> logs = auditLogRepository.findBySubjectIdOrderByTimestampDesc("USR001");
        assertEquals(1, logs.size());
        assertEquals(AuditLog.GDPROperation.DATA_EXPORT, logs.get(0).getOperation());
    }

    @Test
    public void testAuditLogRepository_FindByOperation() {
        AuditLog exportLog = new AuditLog("USR001", AuditLog.GDPROperation.DATA_EXPORT, Arrays.asList("User"), "System");
        AuditLog deleteLog = new AuditLog("USR001", AuditLog.GDPROperation.DATA_DELETION, Arrays.asList("User"), "System");

        auditLogRepository.saveAll(Arrays.asList(exportLog, deleteLog));
        entityManager.flush();

        List<AuditLog> exports = auditLogRepository.findByOperationOrderByTimestampDesc(AuditLog.GDPROperation.DATA_EXPORT);
        assertEquals(1, exports.size());
    }

    @Test
    public void testAuditLogRepository_FindByTimestampRange() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime yesterday = now.minusDays(1);
        LocalDateTime tomorrow = now.plusDays(1);

        AuditLog log = new AuditLog("USR001", AuditLog.GDPROperation.DATA_EXPORT, Arrays.asList("User"), "System");
        auditLogRepository.save(log);
        entityManager.flush();

        List<AuditLog> logs = auditLogRepository.findByTimestampBetweenOrderByTimestampDesc(yesterday, tomorrow);
        assertEquals(1, logs.size());
    }

    @Test
    public void testAuditLogRepository_FindAll_OrderedByTimestamp() {
        try {
            AuditLog log1 = new AuditLog("USR001", AuditLog.GDPROperation.DATA_EXPORT, Arrays.asList("User"), "System");
            Thread.sleep(10); // Small delay to ensure different timestamps
            AuditLog log2 = new AuditLog("USR002", AuditLog.GDPROperation.DATA_DELETION, Arrays.asList("User"), "System");

            auditLogRepository.saveAll(Arrays.asList(log1, log2));
            entityManager.flush();

            List<AuditLog> logs = auditLogRepository.findAllByOrderByTimestampDesc();
            assertEquals(2, logs.size());
            // Most recent should be first
            assertEquals("USR002", logs.get(0).getSubjectId());
        } catch (InterruptedException e) {
            fail("Test interrupted");
        }
    }

    @Test
    public void testAuditLogRepository_CountByOperation() {
        AuditLog log1 = new AuditLog("USR001", AuditLog.GDPROperation.DATA_EXPORT, Arrays.asList("User"), "System");
        AuditLog log2 = new AuditLog("USR002", AuditLog.GDPROperation.DATA_EXPORT, Arrays.asList("User"), "System");
        AuditLog log3 = new AuditLog("USR003", AuditLog.GDPROperation.DATA_DELETION, Arrays.asList("User"), "System");

        auditLogRepository.saveAll(Arrays.asList(log1, log2, log3));
        entityManager.flush();

        long exportCount = auditLogRepository.countByOperation(AuditLog.GDPROperation.DATA_EXPORT);
        long deleteCount = auditLogRepository.countByOperation(AuditLog.GDPROperation.DATA_DELETION);

        assertEquals(2, exportCount);
        assertEquals(1, deleteCount);
    }

    // ========== Consent Record Repository Tests ==========

    @Test
    public void testConsentRepository_SaveAndFind() {
        ConsentRecord consent = new ConsentRecord("USR001", "User", true, "Account management");
        consentRecordRepository.save(consent);
        entityManager.flush();

        Optional<ConsentRecord> found = consentRecordRepository.findBySubjectIdAndEntityType("USR001", "User");
        assertTrue(found.isPresent());
        assertTrue(found.get().isConsentGiven());
        assertEquals("Account management", found.get().getPurpose());
    }

    @Test
    public void testConsentRepository_UpdateExisting() {
        ConsentRecord consent = new ConsentRecord("USR001", "User", true, "Initial consent");
        consentRecordRepository.save(consent);
        entityManager.flush();

        // Update the same consent
        ConsentRecord updated = consentRecordRepository.findBySubjectIdAndEntityType("USR001", "User").orElse(null);
        assertNotNull(updated);
        updated.setConsentGiven(false);
        updated.setPurpose("Consent revoked");
        consentRecordRepository.save(updated);
        entityManager.flush();

        // Verify only one record exists
        assertEquals(1, consentRecordRepository.count());

        // Verify it was updated
        ConsentRecord found = consentRecordRepository.findBySubjectIdAndEntityType("USR001", "User").orElse(null);
        assertNotNull(found);
        assertFalse(found.isConsentGiven());
        assertEquals("Consent revoked", found.getPurpose());
    }

    @Test
    public void testConsentRepository_UniqueConstraint() {
        ConsentRecord consent1 = new ConsentRecord("USR001", "User", true, "Purpose 1");
        consentRecordRepository.save(consent1);
        entityManager.flush();

        // Try to save another consent with same subjectId and entityType
        ConsentRecord consent2 = new ConsentRecord("USR001", "User", false, "Purpose 2");

        assertThrows(Exception.class, () -> {
            consentRecordRepository.save(consent2);
            entityManager.flush();
        });
    }

    @Test
    public void testConsentRepository_ExistsCheck() {
        ConsentRecord consent = new ConsentRecord("USR001", "User", true, "Test");
        consentRecordRepository.save(consent);
        entityManager.flush();

        assertTrue(consentRecordRepository.existsBySubjectIdAndEntityType("USR001", "User"));
        assertFalse(consentRecordRepository.existsBySubjectIdAndEntityType("USR001", "Order"));
    }

    @Test
    public void testConsentRepository_DifferentEntityTypes() {
        ConsentRecord userConsent = new ConsentRecord("USR001", "User", true, "User data");
        ConsentRecord orderConsent = new ConsentRecord("USR001", "Order", false, "Order data");

        consentRecordRepository.saveAll(Arrays.asList(userConsent, orderConsent));
        entityManager.flush();

        assertEquals(2, consentRecordRepository.count());
        assertTrue(consentRecordRepository.findBySubjectIdAndEntityType("USR001", "User").get().isConsentGiven());
        assertFalse(consentRecordRepository.findBySubjectIdAndEntityType("USR001", "Order").get().isConsentGiven());
    }

    // ========== GDPR Field Config Repository Tests ==========

    @Test
    public void testFieldConfigRepository_SaveAndFind() {
        GDPRFieldConfig config = new GDPRFieldConfig();
        config.setEntityName("User");
        config.setFieldName("email");
        config.setPii(true);
        config.setDataCategory("CONTACT_INFO");
        config.setExportable(true);
        config.setAnonymizable(true);

        fieldConfigRepository.save(config);
        entityManager.flush();

        Optional<GDPRFieldConfig> found = fieldConfigRepository.findByEntityNameAndFieldName("User", "email");
        assertTrue(found.isPresent());
        assertTrue(found.get().isPii());
        assertEquals("CONTACT_INFO", found.get().getDataCategory());
    }

    @Test
    public void testFieldConfigRepository_FindByEntity() {
        GDPRFieldConfig config1 = createFieldConfig("User", "email", true);
        GDPRFieldConfig config2 = createFieldConfig("User", "fullName", true);
        GDPRFieldConfig config3 = createFieldConfig("Order", "shippingAddress", true);

        fieldConfigRepository.saveAll(Arrays.asList(config1, config2, config3));
        entityManager.flush();

        List<GDPRFieldConfig> userConfigs = fieldConfigRepository.findByEntityName("User");
        assertEquals(2, userConfigs.size());
    }

    @Test
    public void testFieldConfigRepository_FindByPiiStatus() {
        GDPRFieldConfig piiField = createFieldConfig("User", "email", true);
        GDPRFieldConfig nonPiiField = createFieldConfig("User", "accountStatus", false);

        fieldConfigRepository.saveAll(Arrays.asList(piiField, nonPiiField));
        entityManager.flush();

        List<GDPRFieldConfig> piiFields = fieldConfigRepository.findByIsPii(true);
        assertEquals(1, piiFields.size());
        assertEquals("email", piiFields.get(0).getFieldName());
    }

    @Test
    public void testFieldConfigRepository_ExistsCheck() {
        GDPRFieldConfig config = createFieldConfig("User", "email", true);
        fieldConfigRepository.save(config);
        entityManager.flush();

        assertTrue(fieldConfigRepository.existsByEntityNameAndFieldName("User", "email"));
        assertFalse(fieldConfigRepository.existsByEntityNameAndFieldName("User", "nonexistent"));
    }

    @Test
    public void testFieldConfigRepository_DeleteByEntity() {
        GDPRFieldConfig config1 = createFieldConfig("User", "email", true);
        GDPRFieldConfig config2 = createFieldConfig("User", "fullName", true);
        GDPRFieldConfig config3 = createFieldConfig("Order", "shippingAddress", true);

        fieldConfigRepository.saveAll(Arrays.asList(config1, config2, config3));
        entityManager.flush();

        // Delete all User configs
        List<GDPRFieldConfig> userConfigs = fieldConfigRepository.findByEntityName("User");
        fieldConfigRepository.deleteAll(userConfigs);
        entityManager.flush();

        assertEquals(0, fieldConfigRepository.findByEntityName("User").size());
        assertEquals(1, fieldConfigRepository.findByEntityName("Order").size());
    }

    // ========== Database Integrity Tests ==========

    @Test
    public void testCascadeDelete_UserAndOrders() {
        // Note: This tests if manual deletion works correctly
        // Cascade behavior depends on entity configuration

        User user = new User("USR001", "Test User", "test@test.com", "555-TEST", "Address", "1990-01-01", "192.168.1.1");
        Order order = new Order("USR001", "ORD001", "Address", "****-1234", "Item", 99.99);

        userRepository.save(user);
        orderRepository.save(order);
        entityManager.flush();

        // Manually delete orders then user
        orderRepository.deleteByUserId("USR001");
        userRepository.deleteByUserId("USR001");
        entityManager.flush();

        assertFalse(userRepository.findByUserId("USR001").isPresent());
        assertTrue(orderRepository.findByUserId("USR001").isEmpty());
    }

    @Test
    public void testIndexPerformance_AuditLogQuery() {
        // Create many audit logs
        for (int i = 0; i < 100; i++) {
            AuditLog log = new AuditLog(
                "USR" + (i % 10),
                AuditLog.GDPROperation.DATA_EXPORT,
                Arrays.asList("User"),
                "System"
            );
            auditLogRepository.save(log);
        }
        entityManager.flush();

        // Query should be fast due to indexes
        long startTime = System.currentTimeMillis();
        List<AuditLog> logs = auditLogRepository.findBySubjectIdOrderByTimestampDesc("USR5");
        long endTime = System.currentTimeMillis();

        assertFalse(logs.isEmpty());
        assertTrue((endTime - startTime) < 1000, "Query should be fast with indexes");
    }

    // ========== Helper Methods ==========

    private GDPRFieldConfig createFieldConfig(String entityName, String fieldName, boolean isPii) {
        GDPRFieldConfig config = new GDPRFieldConfig();
        config.setEntityName(entityName);
        config.setFieldName(fieldName);
        config.setPii(isPii);
        config.setDataCategory("PERSONAL_INFO");
        config.setExportable(true);
        config.setAnonymizable(true);
        return config;
    }
}
