package com.gdpr.poc.service;

import com.gdpr.poc.audit.AuditLog;
import com.gdpr.poc.demo.Order;
import com.gdpr.poc.demo.User;
import com.gdpr.poc.model.GDPRDataExport;
import org.junit.Before;
import org.junit.Test;

import java.util.List;
import java.util.Map;

import static org.junit.Assert.*;

/**
 * Comprehensive test suite for GDPRService.
 * Tests all GDPR compliance operations including export, deletion,
 * anonymization, consent management, and audit logging.
 */
public class GDPRServiceTest {

    private GDPRService gdprService;
    private User testUser;
    private Order testOrder;

    @Before
    public void setUp() {
        gdprService = new GDPRService();

        // Create test user
        testUser = new User(
            "TEST_USER_001",
            "John Test",
            "john.test@example.com",
            "555-TEST-001",
            "123 Test Street, Test City",
            "1990-01-01",
            "192.168.1.1"
        );

        // Create test order
        testOrder = new Order(
            "TEST_USER_001",
            "ORDER_001",
            "123 Test Street, Test City",
            "****-****-****-9999",
            "Test Product 1, Test Product 2",
            999.99
        );
    }

    @Test
    public void testRegisterEntity_ValidEntity_Success() {
        // Act
        gdprService.registerEntity(testUser);

        // Assert - Export should work after registration
        try {
            GDPRDataExport export = gdprService.exportData("TEST_USER_001");
            assertNotNull("Export should not be null", export);
            assertEquals("TEST_USER_001", export.getSubjectId());
        } catch (Exception e) {
            fail("Export failed after registration: " + e.getMessage());
        }
    }

    @Test(expected = IllegalArgumentException.class)
    public void testRegisterEntity_InvalidEntity_ThrowsException() {
        // Create an object without @GDPREntity annotation
        String invalidEntity = "This is not a GDPR entity";

        // Act - Should throw exception
        gdprService.registerEntity(invalidEntity);
    }

    @Test
    public void testExportData_SingleEntity_Success() throws Exception {
        // Arrange
        gdprService.registerEntity(testUser);

        // Act
        GDPRDataExport export = gdprService.exportData("TEST_USER_001");

        // Assert
        assertNotNull("Export should not be null", export);
        assertEquals("Subject ID should match", "TEST_USER_001", export.getSubjectId());
        assertNotNull("Export date should be set", export.getExportDate());

        Map<String, Map<String, Object>> data = export.getData();
        assertNotNull("Data map should not be null", data);
        assertTrue("Should contain User entity", data.containsKey("User"));

        Map<String, Object> userData = data.get("User");
        assertEquals("John Test", userData.get("fullName"));
        assertEquals("john.test@example.com", userData.get("email"));
        assertEquals("555-TEST-001", userData.get("phoneNumber"));
    }

    @Test
    public void testExportData_MultipleEntities_Success() throws Exception {
        // Arrange
        gdprService.registerEntity(testUser);
        gdprService.registerEntity(testOrder);

        // Act
        GDPRDataExport export = gdprService.exportData("TEST_USER_001");

        // Assert
        Map<String, Map<String, Object>> data = export.getData();
        assertTrue("Should contain User entity", data.containsKey("User"));
        assertTrue("Should contain Order entity", data.containsKey("Order"));

        Map<String, Object> orderData = data.get("Order");
        assertEquals("123 Test Street, Test City", orderData.get("shippingAddress"));
        assertEquals("****-****-****-9999", orderData.get("paymentMethod"));
    }

    @Test
    public void testExportDataAsJson_ValidData_ReturnsJson() throws Exception {
        // Arrange
        gdprService.registerEntity(testUser);

        // Act
        String jsonExport = gdprService.exportDataAsJson("TEST_USER_001");

        // Assert
        assertNotNull("JSON export should not be null", jsonExport);
        assertTrue("JSON should contain subjectId", jsonExport.contains("TEST_USER_001"));
        assertTrue("JSON should contain email", jsonExport.contains("john.test@example.com"));
        assertTrue("JSON should contain fullName", jsonExport.contains("John Test"));
    }

    @Test
    public void testExportData_NonExistentUser_EmptyExport() throws Exception {
        // Arrange
        gdprService.registerEntity(testUser);

        // Act
        GDPRDataExport export = gdprService.exportData("NON_EXISTENT_USER");

        // Assert
        assertNotNull("Export should not be null", export);
        assertTrue("Data should be empty for non-existent user", export.getData().isEmpty());
    }

    @Test
    public void testAnonymizeData_ValidUser_Success() throws Exception {
        // Arrange
        gdprService.registerEntity(testUser);
        String originalEmail = testUser.getEmail();
        String originalName = testUser.getFullName();

        // Act
        int anonymizedCount = gdprService.anonymizeData("TEST_USER_001");

        // Assert
        assertEquals("Should anonymize 1 entity", 1, anonymizedCount);

        // Verify data is anonymized
        assertNotEquals("Email should be anonymized", originalEmail, testUser.getEmail());
        assertNotEquals("Name should be anonymized", originalName, testUser.getFullName());
        assertEquals("Custom anonymization value", "***-***-****", testUser.getPhoneNumber());
    }

    @Test
    public void testAnonymizeData_MultipleEntities_Success() throws Exception {
        // Arrange
        gdprService.registerEntity(testUser);
        gdprService.registerEntity(testOrder);

        // Act
        int anonymizedCount = gdprService.anonymizeData("TEST_USER_001");

        // Assert
        assertEquals("Should anonymize 2 entities", 2, anonymizedCount);

        // Verify User is anonymized
        assertEquals("***ANONYMIZED***", testUser.getEmail());

        // Verify Order is anonymized
        assertEquals("***ANONYMIZED***", testOrder.getShippingAddress());
    }

    @Test
    public void testDeleteData_ValidUser_Success() throws Exception {
        // Arrange
        gdprService.registerEntity(testUser);
        gdprService.registerEntity(testOrder);

        // Verify data exists before deletion
        GDPRDataExport beforeExport = gdprService.exportData("TEST_USER_001");
        assertFalse("Data should exist before deletion", beforeExport.getData().isEmpty());

        // Act
        gdprService.deleteData("TEST_USER_001");

        // Assert - Data should be removed after deletion
        GDPRDataExport afterExport = gdprService.exportData("TEST_USER_001");
        assertTrue("Data should be empty after deletion", afterExport.getData().isEmpty());
    }

    @Test
    public void testRecordConsent_ValidConsent_Success() {
        // Act
        gdprService.recordConsent("TEST_USER_001", "User", true, "Account management");

        // Assert
        assertTrue("Consent should be recorded", gdprService.hasConsent("TEST_USER_001", "User"));
    }

    @Test
    public void testRecordConsent_RevokeConsent_Success() {
        // Arrange - Grant consent first
        gdprService.recordConsent("TEST_USER_001", "User", true, "Account management");
        assertTrue("Consent should be granted", gdprService.hasConsent("TEST_USER_001", "User"));

        // Act - Revoke consent
        gdprService.recordConsent("TEST_USER_001", "User", false, "User requested revocation");

        // Assert
        assertFalse("Consent should be revoked", gdprService.hasConsent("TEST_USER_001", "User"));
    }

    @Test
    public void testHasConsent_NoConsentRecorded_ReturnsFalse() {
        // Act & Assert
        assertFalse("Should return false for no consent",
            gdprService.hasConsent("TEST_USER_001", "User"));
    }

    @Test
    public void testHasConsent_DifferentEntityTypes_Independent() {
        // Arrange
        gdprService.recordConsent("TEST_USER_001", "User", true, "User data");
        gdprService.recordConsent("TEST_USER_001", "Order", false, "Order data");

        // Assert - Consents are independent per entity type
        assertTrue("User consent should be granted", gdprService.hasConsent("TEST_USER_001", "User"));
        assertFalse("Order consent should be revoked", gdprService.hasConsent("TEST_USER_001", "Order"));
    }

    @Test
    public void testAuditLog_DataExport_LogCreated() throws Exception {
        // Arrange
        gdprService.registerEntity(testUser);

        // Act
        gdprService.exportData("TEST_USER_001");

        // Assert
        List<AuditLog> logs = gdprService.getAuditLogs("TEST_USER_001");
        assertFalse("Audit logs should not be empty", logs.isEmpty());

        AuditLog exportLog = logs.stream()
            .filter(log -> log.getOperation() == AuditLog.GDPROperation.DATA_EXPORT)
            .findFirst()
            .orElse(null);

        assertNotNull("Export audit log should exist", exportLog);
        assertEquals("TEST_USER_001", exportLog.getSubjectId());
        assertEquals(AuditLog.GDPROperation.DATA_EXPORT, exportLog.getOperation());
        assertTrue("Operation should be successful", exportLog.isSuccess());
    }

    @Test
    public void testAuditLog_ConsentGranted_LogCreated() {
        // Act
        gdprService.recordConsent("TEST_USER_001", "User", true, "Account management");

        // Assert
        List<AuditLog> logs = gdprService.getAuditLogs("TEST_USER_001");
        assertFalse("Audit logs should not be empty", logs.isEmpty());

        AuditLog consentLog = logs.stream()
            .filter(log -> log.getOperation() == AuditLog.GDPROperation.CONSENT_GRANTED)
            .findFirst()
            .orElse(null);

        assertNotNull("Consent audit log should exist", consentLog);
        assertEquals(AuditLog.GDPROperation.CONSENT_GRANTED, consentLog.getOperation());
    }

    @Test
    public void testAuditLog_Anonymization_LogCreated() throws Exception {
        // Arrange
        gdprService.registerEntity(testUser);

        // Act
        gdprService.anonymizeData("TEST_USER_001");

        // Assert
        List<AuditLog> logs = gdprService.getAuditLogs("TEST_USER_001");
        AuditLog anonymizeLog = logs.stream()
            .filter(log -> log.getOperation() == AuditLog.GDPROperation.DATA_ANONYMIZATION)
            .findFirst()
            .orElse(null);

        assertNotNull("Anonymization audit log should exist", anonymizeLog);
        assertEquals(AuditLog.GDPROperation.DATA_ANONYMIZATION, anonymizeLog.getOperation());
    }

    @Test
    public void testAuditLog_Deletion_LogCreated() throws Exception {
        // Arrange
        gdprService.registerEntity(testUser);

        // Act
        gdprService.deleteData("TEST_USER_001");

        // Assert
        List<AuditLog> logs = gdprService.getAuditLogs("TEST_USER_001");
        AuditLog deleteLog = logs.stream()
            .filter(log -> log.getOperation() == AuditLog.GDPROperation.DATA_DELETION)
            .findFirst()
            .orElse(null);

        assertNotNull("Deletion audit log should exist", deleteLog);
        assertEquals(AuditLog.GDPROperation.DATA_DELETION, deleteLog.getOperation());
    }

    @Test
    public void testGetAllAuditLogs_MultipleOperations_ReturnsAll() throws Exception {
        // Arrange
        gdprService.registerEntity(testUser);
        gdprService.recordConsent("TEST_USER_001", "User", true, "Test");
        gdprService.exportData("TEST_USER_001");
        gdprService.anonymizeData("TEST_USER_001");

        // Act
        List<AuditLog> allLogs = gdprService.getAllAuditLogs();

        // Assert
        assertFalse("All audit logs should not be empty", allLogs.isEmpty());
        assertTrue("Should have at least 3 logs", allLogs.size() >= 3);
    }

    @Test
    public void testCompleteWorkflow_Export_Anonymize_Delete() throws Exception {
        // Step 1: Register and grant consent
        gdprService.registerEntity(testUser);
        gdprService.registerEntity(testOrder);
        gdprService.recordConsent("TEST_USER_001", "User", true, "Full workflow test");

        // Step 2: Export data (Right to Data Portability)
        GDPRDataExport export = gdprService.exportData("TEST_USER_001");
        assertNotNull("Export should succeed", export);
        assertFalse("Export should contain data", export.getData().isEmpty());

        // Step 3: Anonymize data
        int anonymizedCount = gdprService.anonymizeData("TEST_USER_001");
        assertEquals("Should anonymize 2 entities", 2, anonymizedCount);
        assertEquals("Email should be anonymized", "***ANONYMIZED***", testUser.getEmail());

        // Step 4: Delete data (Right to be Forgotten)
        gdprService.deleteData("TEST_USER_001");
        GDPRDataExport afterDelete = gdprService.exportData("TEST_USER_001");
        assertTrue("No data should remain", afterDelete.getData().isEmpty());

        // Step 5: Verify audit trail
        List<AuditLog> logs = gdprService.getAuditLogs("TEST_USER_001");
        assertTrue("Should have audit logs for all operations", logs.size() >= 4);
    }

    @Test
    public void testNonExportableFields_NotIncludedInExport() throws Exception {
        // Arrange
        gdprService.registerEntity(testUser);
        testUser.setAccountStatus("PREMIUM");
        testUser.setLoginCount(42);

        // Act
        GDPRDataExport export = gdprService.exportData("TEST_USER_001");

        // Assert
        Map<String, Object> userData = export.getData().get("User");
        assertNotNull("User data should exist", userData);

        // These fields don't have @GDPRData annotation, so they shouldn't be exported
        assertFalse("accountStatus should not be exported", userData.containsKey("accountStatus"));
        assertFalse("loginCount should not be exported", userData.containsKey("loginCount"));

        // These fields have @GDPRData annotation, so they should be exported
        assertTrue("email should be exported", userData.containsKey("email"));
        assertTrue("fullName should be exported", userData.containsKey("fullName"));
    }

    // ========== NEW TESTS: Single Log for Multiple Entities ==========

    @Test
    public void testExportData_MultipleEntities_CreatesSingleAuditLog() throws Exception {
        // Arrange
        gdprService.registerEntity(testUser);
        gdprService.registerEntity(testOrder);

        // Get initial audit log count
        int initialLogCount = gdprService.getAllAuditLogs().size();

        // Act
        gdprService.exportData("TEST_USER_001");

        // Assert - Only ONE new audit log should be created
        List<AuditLog> allLogs = gdprService.getAllAuditLogs();
        assertEquals("Should create exactly one new audit log", initialLogCount + 1, allLogs.size());

        // Find the export log
        AuditLog exportLog = allLogs.stream()
            .filter(log -> log.getOperation() == AuditLog.GDPROperation.DATA_EXPORT)
            .filter(log -> log.getSubjectId().equals("TEST_USER_001"))
            .findFirst()
            .orElse(null);

        assertNotNull("Export audit log should exist", exportLog);

        // Verify the log contains BOTH entities in the affectedEntities list
        List<String> affectedEntities = exportLog.getAffectedEntities();
        assertNotNull("Affected entities list should not be null", affectedEntities);
        assertEquals("Should have 2 affected entities", 2, affectedEntities.size());
        assertTrue("Should contain User entity", affectedEntities.contains("User"));
        assertTrue("Should contain Order entity", affectedEntities.contains("Order"));

        // Verify legacy entityType field for backward compatibility
        String entityType = exportLog.getEntityType();
        assertNotNull("EntityType should not be null", entityType);
        assertTrue("EntityType should contain User", entityType.contains("User"));
        assertTrue("EntityType should contain Order", entityType.contains("Order"));
    }

    @Test
    public void testDeleteData_MultipleEntities_CreatesSingleAuditLog() throws Exception {
        // Arrange
        gdprService.registerEntity(testUser);
        gdprService.registerEntity(testOrder);

        // Get initial audit log count
        int initialLogCount = gdprService.getAllAuditLogs().size();

        // Act
        gdprService.deleteData("TEST_USER_001");

        // Assert - Only ONE new audit log should be created
        List<AuditLog> allLogs = gdprService.getAllAuditLogs();
        assertEquals("Should create exactly one new audit log", initialLogCount + 1, allLogs.size());

        // Find the deletion log
        AuditLog deleteLog = allLogs.stream()
            .filter(log -> log.getOperation() == AuditLog.GDPROperation.DATA_DELETION)
            .filter(log -> log.getSubjectId().equals("TEST_USER_001"))
            .findFirst()
            .orElse(null);

        assertNotNull("Deletion audit log should exist", deleteLog);

        // Verify the log contains BOTH entities
        List<String> affectedEntities = deleteLog.getAffectedEntities();
        assertEquals("Should have 2 affected entities", 2, affectedEntities.size());
        assertTrue("Should contain User entity", affectedEntities.contains("User"));
        assertTrue("Should contain Order entity", affectedEntities.contains("Order"));
    }

    @Test
    public void testAnonymizeData_MultipleEntities_CreatesSingleAuditLog() throws Exception {
        // Arrange
        gdprService.registerEntity(testUser);
        gdprService.registerEntity(testOrder);

        // Get initial audit log count
        int initialLogCount = gdprService.getAllAuditLogs().size();

        // Act
        gdprService.anonymizeData("TEST_USER_001");

        // Assert - Only ONE new audit log should be created
        List<AuditLog> allLogs = gdprService.getAllAuditLogs();
        assertEquals("Should create exactly one new audit log", initialLogCount + 1, allLogs.size());

        // Find the anonymization log
        AuditLog anonymizeLog = allLogs.stream()
            .filter(log -> log.getOperation() == AuditLog.GDPROperation.DATA_ANONYMIZATION)
            .filter(log -> log.getSubjectId().equals("TEST_USER_001"))
            .findFirst()
            .orElse(null);

        assertNotNull("Anonymization audit log should exist", anonymizeLog);

        // Verify the log contains BOTH entities
        List<String> affectedEntities = anonymizeLog.getAffectedEntities();
        assertEquals("Should have 2 affected entities", 2, affectedEntities.size());
        assertTrue("Should contain User entity", affectedEntities.contains("User"));
        assertTrue("Should contain Order entity", affectedEntities.contains("Order"));
    }

    @Test
    public void testSingleEntity_AuditLogHasOneEntity() throws Exception {
        // Arrange
        gdprService.registerEntity(testUser);

        // Act
        gdprService.exportData("TEST_USER_001");

        // Assert
        List<AuditLog> logs = gdprService.getAuditLogs("TEST_USER_001");
        AuditLog exportLog = logs.stream()
            .filter(log -> log.getOperation() == AuditLog.GDPROperation.DATA_EXPORT)
            .findFirst()
            .orElse(null);

        assertNotNull("Export audit log should exist", exportLog);

        // Verify only one entity is in the list
        List<String> affectedEntities = exportLog.getAffectedEntities();
        assertEquals("Should have 1 affected entity", 1, affectedEntities.size());
        assertEquals("Should contain User entity", "User", affectedEntities.get(0));
    }

    @Test
    public void testMultipleOperations_EachCreatesOwnLog() throws Exception {
        // Arrange
        gdprService.registerEntity(testUser);
        gdprService.registerEntity(testOrder);

        int initialLogCount = gdprService.getAllAuditLogs().size();

        // Act - Perform 3 different operations
        gdprService.exportData("TEST_USER_001");
        gdprService.anonymizeData("TEST_USER_001");
        gdprService.deleteData("TEST_USER_001");

        // Assert - Should create exactly 3 new logs (one per operation)
        List<AuditLog> allLogs = gdprService.getAllAuditLogs();
        assertEquals("Should create 3 new audit logs", initialLogCount + 3, allLogs.size());

        // Each operation should have its own log with multiple entities
        List<AuditLog> userLogs = gdprService.getAuditLogs("TEST_USER_001");
        long exportLogs = userLogs.stream()
            .filter(log -> log.getOperation() == AuditLog.GDPROperation.DATA_EXPORT)
            .count();
        long anonymizeLogs = userLogs.stream()
            .filter(log -> log.getOperation() == AuditLog.GDPROperation.DATA_ANONYMIZATION)
            .count();
        long deleteLogs = userLogs.stream()
            .filter(log -> log.getOperation() == AuditLog.GDPROperation.DATA_DELETION)
            .count();

        assertEquals("Should have exactly 1 export log", 1, exportLogs);
        assertEquals("Should have exactly 1 anonymize log", 1, anonymizeLogs);
        assertEquals("Should have exactly 1 delete log", 1, deleteLogs);
    }

    @Test
    public void testAuditLog_AffectedEntitiesImmutable() throws Exception {
        // Arrange
        gdprService.registerEntity(testUser);
        gdprService.registerEntity(testOrder);

        // Act
        gdprService.exportData("TEST_USER_001");

        // Get the audit log
        List<AuditLog> logs = gdprService.getAuditLogs("TEST_USER_001");
        AuditLog exportLog = logs.stream()
            .filter(log -> log.getOperation() == AuditLog.GDPROperation.DATA_EXPORT)
            .findFirst()
            .orElse(null);

        assertNotNull("Export audit log should exist", exportLog);

        // Try to modify the returned list (should throw exception or have no effect)
        List<String> affectedEntities = exportLog.getAffectedEntities();
        try {
            affectedEntities.add("NewEntity");
            fail("Should not be able to modify the affected entities list");
        } catch (UnsupportedOperationException e) {
            // Expected - the list should be immutable
        }
    }
}
