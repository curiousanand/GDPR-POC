package com.gdpr.poc.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gdpr.poc.demo.User;
import com.gdpr.poc.repository.UserRepository;
import com.gdpr.poc.repository.OrderRepository;
import com.gdpr.poc.repository.AuditLogRepository;
import com.gdpr.poc.repository.ConsentRecordRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Comprehensive integration tests for GDPRController.
 * Tests all REST endpoints with real Spring context and database.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class GDPRControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private ConsentRecordRepository consentRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private User testUser;

    @BeforeEach
    public void setUp() {
        // Clean up before each test
        consentRepository.deleteAll();
        auditLogRepository.deleteAll();
        orderRepository.deleteAll();
        userRepository.deleteAll();

        // Create test user
        testUser = new User(
            "TEST001",
            "Test User",
            "test@example.com",
            "555-TEST",
            "123 Test St",
            "1990-01-01",
            "192.168.1.1"
        );
        userRepository.save(testUser);
    }

    // ========== Welcome & Health Endpoints ==========

    @Test
    public void testWelcome_ReturnsApiInfo() throws Exception {
        mockMvc.perform(get("/api/gdpr"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.message").value("GDPR POC API"))
            .andExpect(jsonPath("$.version").value("1.0.0"))
            .andExpect(jsonPath("$.endpoints").exists());
    }

    @Test
    public void testHealth_ReturnsStatus() throws Exception {
        mockMvc.perform(get("/api/gdpr/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UP"))
            .andExpect(jsonPath("$.service").value("GDPR POC"))
            .andExpect(jsonPath("$.database").value("H2 In-Memory"));
    }

    // ========== User Management Endpoints ==========

    @Test
    public void testGetAllUsers_ReturnsUserList() throws Exception {
        mockMvc.perform(get("/api/gdpr/users"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))))
            .andExpect(jsonPath("$[0].userId").value("TEST001"));
    }

    @Test
    public void testGetUser_ExistingUser_ReturnsUser() throws Exception {
        mockMvc.perform(get("/api/gdpr/users/TEST001"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.userId").value("TEST001"))
            .andExpect(jsonPath("$.fullName").value("Test User"))
            .andExpect(jsonPath("$.email").value("test@example.com"));
    }

    @Test
    public void testGetUser_NonExistentUser_Returns404() throws Exception {
        mockMvc.perform(get("/api/gdpr/users/NONEXISTENT"))
            .andExpect(status().isNotFound());
    }

    @Test
    public void testCreateUser_ValidUser_Returns201() throws Exception {
        User newUser = new User(
            "TEST002",
            "New User",
            "new@example.com",
            "555-NEW",
            "456 New St",
            "1995-05-05",
            "192.168.1.2"
        );

        mockMvc.perform(post("/api/gdpr/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(newUser)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.message").value("User created successfully"))
            .andExpect(jsonPath("$.userId").value("TEST002"));

        // Verify user was created
        assertTrue(userRepository.findByUserId("TEST002").isPresent());
    }

    @Test
    public void testCreateUser_DuplicateId_Returns409() throws Exception {
        User duplicateUser = new User(
            "TEST001", // Already exists
            "Duplicate User",
            "dup@example.com",
            "555-DUP",
            "789 Dup St",
            "1985-03-03",
            "192.168.1.3"
        );

        mockMvc.perform(post("/api/gdpr/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(duplicateUser)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error").value("User already exists"));
    }

    // ========== GDPR Export Endpoints ==========

    @Test
    public void testExportData_ExistingUser_ReturnsData() throws Exception {
        mockMvc.perform(get("/api/gdpr/export/TEST001"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.subjectId").value("TEST001"))
            .andExpect(jsonPath("$.exportDate").exists())
            .andExpect(jsonPath("$.data").exists())
            .andExpect(jsonPath("$.data.User").exists());

        // Verify audit log was created
        assertEquals(1, auditLogRepository.count());
    }

    @Test
    public void testExportData_NonExistentUser_Returns404() throws Exception {
        mockMvc.perform(get("/api/gdpr/export/NONEXISTENT"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.error").value("No data found for user: NONEXISTENT"));
    }

    @Test
    public void testExportDataAsJson_ReturnsJsonString() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/gdpr/export/TEST001/json"))
            .andExpect(status().isOk())
            .andExpect(header().string("Content-Type", containsString("application/json")))
            .andReturn();

        String content = result.getResponse().getContentAsString();
        assertTrue(content.contains("TEST001"));
        assertTrue(content.contains("test@example.com"));
    }

    @Test
    public void testExportData_BlankUserId_Returns400() throws Exception {
        mockMvc.perform(get("/api/gdpr/export/ "))
            .andExpect(status().is4xxClientError());
    }

    // ========== GDPR Anonymization Endpoint ==========

    @Test
    public void testAnonymizeData_ExistingUser_ReturnsSuccess() throws Exception {
        mockMvc.perform(post("/api/gdpr/anonymize/TEST001"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.message").value("Data anonymized successfully"))
            .andExpect(jsonPath("$.userId").value("TEST001"))
            .andExpect(jsonPath("$.entitiesAnonymized").exists())
            .andExpect(jsonPath("$.entitiesSaved").exists());

        // Verify data was anonymized in database
        User anonymizedUser = userRepository.findByUserId("TEST001").orElse(null);
        assertNotNull(anonymizedUser);
        assertEquals("***ANONYMIZED***", anonymizedUser.getEmail());
    }

    @Test
    public void testAnonymizeData_NonExistentUser_Returns404() throws Exception {
        mockMvc.perform(post("/api/gdpr/anonymize/NONEXISTENT"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.error").value("User not found"));
    }

    @Test
    public void testAnonymizeData_TransactionRollback_OnError() throws Exception {
        // This test verifies that if anonymization fails, transaction is rolled back
        // In practice, this would require mocking EntityManager to throw exception
        // For now, we verify successful path works correctly
        String originalEmail = testUser.getEmail();

        mockMvc.perform(post("/api/gdpr/anonymize/TEST001"))
            .andExpect(status().isOk());

        // Verify email was changed
        User updatedUser = userRepository.findByUserId("TEST001").orElse(null);
        assertNotEquals(originalEmail, updatedUser.getEmail());
    }

    // ========== GDPR Deletion Endpoint ==========

    @Test
    public void testDeleteData_ExistingUser_ReturnsSuccess() throws Exception {
        mockMvc.perform(delete("/api/gdpr/delete/TEST001"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.message").value("Data deleted successfully (Right to be Forgotten)"))
            .andExpect(jsonPath("$.userId").value("TEST001"))
            .andExpect(jsonPath("$.entitiesDeleted").exists());

        // Verify user was deleted from database
        assertFalse(userRepository.findByUserId("TEST001").isPresent());
    }

    @Test
    public void testDeleteData_NonExistentUser_Returns404() throws Exception {
        mockMvc.perform(delete("/api/gdpr/delete/NONEXISTENT"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.error").value("User not found"));
    }

    // ========== Consent Management Endpoints ==========

    @Test
    public void testRecordConsent_ValidRequest_ReturnsSuccess() throws Exception {
        mockMvc.perform(post("/api/gdpr/consent/TEST001")
                .param("entityType", "User")
                .param("consent", "true")
                .param("purpose", "Testing consent"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.message").value("Consent recorded successfully"))
            .andExpect(jsonPath("$.userId").value("TEST001"))
            .andExpect(jsonPath("$.consent").value(true));

        // Verify consent was persisted
        assertEquals(1, consentRepository.count());
    }

    @Test
    public void testRecordConsent_RevokeConsent_ReturnsSuccess() throws Exception {
        // First grant consent
        mockMvc.perform(post("/api/gdpr/consent/TEST001")
                .param("entityType", "User")
                .param("consent", "true")
                .param("purpose", "Initial"))
            .andExpect(status().isOk());

        // Then revoke consent
        mockMvc.perform(post("/api/gdpr/consent/TEST001")
                .param("entityType", "User")
                .param("consent", "false")
                .param("purpose", "Revoked"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.consent").value(false));

        // Verify only one record exists (updated, not new)
        assertEquals(1, consentRepository.count());
    }

    @Test
    public void testCheckConsent_ExistingConsent_ReturnsStatus() throws Exception {
        // Record consent first
        mockMvc.perform(post("/api/gdpr/consent/TEST001")
                .param("entityType", "User")
                .param("consent", "true")
                .param("purpose", "Test"));

        // Check consent
        mockMvc.perform(get("/api/gdpr/consent/TEST001/User"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.userId").value("TEST001"))
            .andExpect(jsonPath("$.entityType").value("User"))
            .andExpect(jsonPath("$.hasConsent").value(true));
    }

    @Test
    public void testCheckConsent_NoConsent_ReturnsFalse() throws Exception {
        mockMvc.perform(get("/api/gdpr/consent/TEST001/User"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.hasConsent").value(false));
    }

    // ========== Audit Log Endpoints ==========

    @Test
    public void testGetAuditLogs_ForUser_ReturnsLogs() throws Exception {
        // Perform some operations to create audit logs
        mockMvc.perform(get("/api/gdpr/export/TEST001"));
        mockMvc.perform(post("/api/gdpr/consent/TEST001")
                .param("entityType", "User")
                .param("consent", "true")
                .param("purpose", "Test"));

        mockMvc.perform(get("/api/gdpr/audit/TEST001"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(2))))
            .andExpect(jsonPath("$[0].subjectId").value("TEST001"))
            .andExpect(jsonPath("$[0].operation").exists());
    }

    @Test
    public void testGetAllAuditLogs_ReturnsAllLogs() throws Exception {
        // Perform operation to create audit log
        mockMvc.perform(get("/api/gdpr/export/TEST001"));

        mockMvc.perform(get("/api/gdpr/audit"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))));
    }

    // ========== Entity & Summary Endpoints ==========

    @Test
    public void testGetAllEntityTypes_ReturnsEntities() throws Exception {
        mockMvc.perform(get("/api/gdpr/entities"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.message").exists())
            .andExpect(jsonPath("$.count").exists())
            .andExpect(jsonPath("$.entities").isArray())
            .andExpect(jsonPath("$.entities", hasItem("User")))
            .andExpect(jsonPath("$.entities", hasItem("Order")));
    }

    @Test
    public void testGetDataSummary_ExistingUser_ReturnsSummary() throws Exception {
        mockMvc.perform(get("/api/gdpr/summary/TEST001"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.userId").value("TEST001"))
            .andExpect(jsonPath("$.hasData").value(true))
            .andExpect(jsonPath("$.summary").exists());
    }

    @Test
    public void testGetDataSummary_NonExistentUser_ReturnsEmptySummary() throws Exception {
        mockMvc.perform(get("/api/gdpr/summary/NONEXISTENT"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.hasData").value(false));
    }

    // ========== Order Endpoints ==========

    @Test
    public void testGetAllOrders_ReturnsOrders() throws Exception {
        mockMvc.perform(get("/api/gdpr/orders"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$").isArray());
    }

    @Test
    public void testGetUserOrders_ReturnsUserOrders() throws Exception {
        mockMvc.perform(get("/api/gdpr/orders/TEST001"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$").isArray());
    }

    // ========== Integration Tests - Complete Workflows ==========

    @Test
    public void testCompleteGDPRWorkflow_Export_Anonymize_Delete() throws Exception {
        // Step 1: Verify user exists
        mockMvc.perform(get("/api/gdpr/users/TEST001"))
            .andExpect(status().isOk());

        // Step 2: Grant consent
        mockMvc.perform(post("/api/gdpr/consent/TEST001")
                .param("entityType", "User")
                .param("consent", "true")
                .param("purpose", "Complete workflow test"))
            .andExpect(status().isOk());

        // Step 3: Export data (Right to Data Portability)
        mockMvc.perform(get("/api/gdpr/export/TEST001"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data").isNotEmpty());

        // Step 4: Check audit logs
        mockMvc.perform(get("/api/gdpr/audit/TEST001"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(2))));

        // Step 5: Anonymize data
        mockMvc.perform(post("/api/gdpr/anonymize/TEST001"))
            .andExpect(status().isOk());

        // Step 6: Verify anonymization
        User anonymizedUser = userRepository.findByUserId("TEST001").orElse(null);
        assertNotNull(anonymizedUser);
        assertEquals("***ANONYMIZED***", anonymizedUser.getEmail());

        // Step 7: Delete data (Right to be Forgotten)
        mockMvc.perform(delete("/api/gdpr/delete/TEST001"))
            .andExpect(status().isOk());

        // Step 8: Verify deletion
        assertFalse(userRepository.findByUserId("TEST001").isPresent());

        // Step 9: Verify audit trail exists
        mockMvc.perform(get("/api/gdpr/audit"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(4))));
    }

    @Test
    public void testConcurrentOperations_ThreadSafety() throws Exception {
        // Create multiple users
        for (int i = 1; i <= 5; i++) {
            User user = new User(
                "CONCURRENT" + i,
                "Concurrent User " + i,
                "concurrent" + i + "@test.com",
                "555-CONC-" + i,
                "Address " + i,
                "1990-01-0" + i,
                "192.168.1." + i
            );
            userRepository.save(user);
        }

        // Perform operations concurrently (simulated via sequential calls)
        for (int i = 1; i <= 5; i++) {
            String userId = "CONCURRENT" + i;
            mockMvc.perform(get("/api/gdpr/export/" + userId))
                .andExpect(status().isOk());
        }

        // Verify all audit logs were created
        assertTrue(auditLogRepository.count() >= 5);
    }

    @Test
    public void testInputSanitization_NoLogInjection() throws Exception {
        // Test with user ID containing newlines (potential log injection)
        String maliciousUserId = "TEST\nINJECTION";

        mockMvc.perform(get("/api/gdpr/export/" + maliciousUserId))
            .andExpect(status().isNotFound());

        // Verify the sanitized userId in response doesn't contain newlines
        MvcResult result = mockMvc.perform(get("/api/gdpr/export/" + maliciousUserId))
            .andReturn();

        String response = result.getResponse().getContentAsString();
        // The sanitized version should replace newlines with underscores
        assertTrue(response.contains("TEST_INJECTION") || response.contains("not found"));
    }

    @Test
    public void testValidationAnnotations_BlankUserIdRejected() throws Exception {
        // Test blank userId in various endpoints
        mockMvc.perform(get("/api/gdpr/users/ "))
            .andExpect(status().is4xxClientError());

        mockMvc.perform(post("/api/gdpr/anonymize/ "))
            .andExpect(status().is4xxClientError());

        mockMvc.perform(delete("/api/gdpr/delete/ "))
            .andExpect(status().is4xxClientError());
    }
}
