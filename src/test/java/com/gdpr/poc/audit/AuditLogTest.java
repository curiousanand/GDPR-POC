package com.gdpr.poc.audit;

import org.junit.Before;
import org.junit.Test;

import java.time.LocalDateTime;

import static org.junit.Assert.*;

/**
 * Test suite for AuditLog model.
 */
public class AuditLogTest {

    private AuditLog auditLog;

    @Before
    public void setUp() {
        auditLog = new AuditLog(
            "USER_001",
            AuditLog.GDPROperation.DATA_EXPORT,
            "User",
            "admin@example.com"
        );
    }

    @Test
    public void testAuditLog_Creation_Success() {
        // Assert
        assertNotNull("Audit log should not be null", auditLog);
        assertEquals("USER_001", auditLog.getSubjectId());
        assertEquals(AuditLog.GDPROperation.DATA_EXPORT, auditLog.getOperation());
        assertEquals("User", auditLog.getEntityType());
        assertEquals("admin@example.com", auditLog.getPerformedBy());
        assertTrue("Default success should be true", auditLog.isSuccess());
        assertNotNull("Timestamp should be set", auditLog.getTimestamp());
    }

    @Test
    public void testAllGDPROperations_EnumValues() {
        // Assert all enum values are accessible
        assertNotNull(AuditLog.GDPROperation.DATA_EXPORT);
        assertNotNull(AuditLog.GDPROperation.DATA_DELETION);
        assertNotNull(AuditLog.GDPROperation.DATA_ANONYMIZATION);
        assertNotNull(AuditLog.GDPROperation.CONSENT_GRANTED);
        assertNotNull(AuditLog.GDPROperation.CONSENT_REVOKED);
        assertNotNull(AuditLog.GDPROperation.DATA_ACCESS);
        assertNotNull(AuditLog.GDPROperation.DATA_RECTIFICATION);
    }

    @Test
    public void testSetSuccess_False() {
        // Act
        auditLog.setSuccess(false);

        // Assert
        assertFalse("Success should be false", auditLog.isSuccess());
    }

    @Test
    public void testSetDetails_Success() {
        // Act
        auditLog.setDetails("Export completed successfully with 100 records");

        // Assert
        assertEquals("Export completed successfully with 100 records", auditLog.getDetails());
    }

    @Test
    public void testToString_ContainsAllFields() {
        // Arrange
        auditLog.setDetails("Test details");

        // Act
        String result = auditLog.toString();

        // Assert
        assertNotNull("toString should not be null", result);
        assertTrue("Should contain operation", result.contains("DATA_EXPORT"));
        assertTrue("Should contain subjectId", result.contains("USER_001"));
        assertTrue("Should contain entityType", result.contains("User"));
        assertTrue("Should contain performedBy", result.contains("admin@example.com"));
        assertTrue("Should contain success", result.contains("true"));
        assertTrue("Should contain details", result.contains("Test details"));
    }

    @Test
    public void testSettersAndGetters() {
        // Arrange
        LocalDateTime newTime = LocalDateTime.now().plusHours(1);

        // Act
        auditLog.setSubjectId("USER_002");
        auditLog.setOperation(AuditLog.GDPROperation.DATA_DELETION);
        auditLog.setEntityType("Order");
        auditLog.setTimestamp(newTime);
        auditLog.setPerformedBy("system@example.com");
        auditLog.setSuccess(false);
        auditLog.setDetails("Deletion failed");

        // Assert
        assertEquals("USER_002", auditLog.getSubjectId());
        assertEquals(AuditLog.GDPROperation.DATA_DELETION, auditLog.getOperation());
        assertEquals("Order", auditLog.getEntityType());
        assertEquals(newTime, auditLog.getTimestamp());
        assertEquals("system@example.com", auditLog.getPerformedBy());
        assertFalse(auditLog.isSuccess());
        assertEquals("Deletion failed", auditLog.getDetails());
    }

    @Test
    public void testDifferentOperations_CreateLogs() {
        // Test all GDPR operations can be logged
        AuditLog exportLog = new AuditLog("U1", AuditLog.GDPROperation.DATA_EXPORT, "User", "admin");
        AuditLog deleteLog = new AuditLog("U1", AuditLog.GDPROperation.DATA_DELETION, "User", "admin");
        AuditLog anonymizeLog = new AuditLog("U1", AuditLog.GDPROperation.DATA_ANONYMIZATION, "User", "admin");
        AuditLog consentGrantLog = new AuditLog("U1", AuditLog.GDPROperation.CONSENT_GRANTED, "User", "admin");
        AuditLog consentRevokeLog = new AuditLog("U1", AuditLog.GDPROperation.CONSENT_REVOKED, "User", "admin");
        AuditLog accessLog = new AuditLog("U1", AuditLog.GDPROperation.DATA_ACCESS, "User", "admin");
        AuditLog rectifyLog = new AuditLog("U1", AuditLog.GDPROperation.DATA_RECTIFICATION, "User", "admin");

        // Assert all created successfully
        assertNotNull(exportLog);
        assertNotNull(deleteLog);
        assertNotNull(anonymizeLog);
        assertNotNull(consentGrantLog);
        assertNotNull(consentRevokeLog);
        assertNotNull(accessLog);
        assertNotNull(rectifyLog);

        // Verify operations are set correctly
        assertEquals(AuditLog.GDPROperation.DATA_EXPORT, exportLog.getOperation());
        assertEquals(AuditLog.GDPROperation.DATA_DELETION, deleteLog.getOperation());
        assertEquals(AuditLog.GDPROperation.DATA_ANONYMIZATION, anonymizeLog.getOperation());
        assertEquals(AuditLog.GDPROperation.CONSENT_GRANTED, consentGrantLog.getOperation());
        assertEquals(AuditLog.GDPROperation.CONSENT_REVOKED, consentRevokeLog.getOperation());
        assertEquals(AuditLog.GDPROperation.DATA_ACCESS, accessLog.getOperation());
        assertEquals(AuditLog.GDPROperation.DATA_RECTIFICATION, rectifyLog.getOperation());
    }

    @Test
    public void testTimestamp_SetAtCreation() {
        // Arrange
        LocalDateTime before = LocalDateTime.now().minusSeconds(1);
        LocalDateTime after = LocalDateTime.now().plusSeconds(1);

        // Act
        AuditLog newLog = new AuditLog("U1", AuditLog.GDPROperation.DATA_EXPORT, "User", "admin");

        // Assert
        LocalDateTime timestamp = newLog.getTimestamp();
        assertTrue("Timestamp should be after 'before'", timestamp.isAfter(before));
        assertTrue("Timestamp should be before 'after'", timestamp.isBefore(after));
    }
}
