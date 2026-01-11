package com.gdpr.poc.model;

import org.junit.Before;
import org.junit.Test;

import java.time.LocalDateTime;

import static org.junit.Assert.*;

/**
 * Test suite for ConsentRecord model.
 */
public class ConsentRecordTest {

    private ConsentRecord consentRecord;

    @Before
    public void setUp() {
        consentRecord = new ConsentRecord(
            "USER_001",
            "User",
            true,
            "Account management"
        );
    }

    @Test
    public void testConsentRecord_Creation_Success() {
        // Assert
        assertNotNull("Consent record should not be null", consentRecord);
        assertEquals("USER_001", consentRecord.getSubjectId());
        assertEquals("User", consentRecord.getEntityType());
        assertTrue("Consent should be given", consentRecord.isConsentGiven());
        assertEquals("Account management", consentRecord.getPurpose());
        assertNotNull("Consent date should be set", consentRecord.getConsentDate());
    }

    @Test
    public void testIsValid_WithConsent_ReturnsTrue() {
        // Act & Assert
        assertTrue("Valid consent should return true", consentRecord.isValid());
    }

    @Test
    public void testIsValid_WithoutConsent_ReturnsFalse() {
        // Arrange
        ConsentRecord noConsent = new ConsentRecord("USER_001", "User", false, "Test");

        // Act & Assert
        assertFalse("No consent should return false", noConsent.isValid());
    }

    @Test
    public void testIsValid_ExpiredConsent_ReturnsFalse() {
        // Arrange
        consentRecord.setExpiryDate(LocalDateTime.now().minusDays(1));

        // Act & Assert
        assertFalse("Expired consent should return false", consentRecord.isValid());
    }

    @Test
    public void testIsValid_FutureExpiry_ReturnsTrue() {
        // Arrange
        consentRecord.setExpiryDate(LocalDateTime.now().plusDays(30));

        // Act & Assert
        assertTrue("Future expiry should return true", consentRecord.isValid());
    }

    @Test
    public void testIsValid_NoExpiry_ReturnsTrue() {
        // Arrange - No expiry date set (null)

        // Act & Assert
        assertTrue("No expiry date should return true if consent given", consentRecord.isValid());
    }

    @Test
    public void testToString_ContainsAllFields() {
        // Act
        String result = consentRecord.toString();

        // Assert
        assertNotNull("toString should not be null", result);
        assertTrue("Should contain subjectId", result.contains("USER_001"));
        assertTrue("Should contain entityType", result.contains("User"));
        assertTrue("Should contain consentGiven", result.contains("true"));
        assertTrue("Should contain purpose", result.contains("Account management"));
    }

    @Test
    public void testSettersAndGetters() {
        // Arrange
        LocalDateTime newDate = LocalDateTime.now().plusDays(10);

        // Act
        consentRecord.setSubjectId("USER_002");
        consentRecord.setEntityType("Order");
        consentRecord.setConsentGiven(false);
        consentRecord.setPurpose("Updated purpose");
        consentRecord.setExpiryDate(newDate);

        // Assert
        assertEquals("USER_002", consentRecord.getSubjectId());
        assertEquals("Order", consentRecord.getEntityType());
        assertFalse(consentRecord.isConsentGiven());
        assertEquals("Updated purpose", consentRecord.getPurpose());
        assertEquals(newDate, consentRecord.getExpiryDate());
    }
}
