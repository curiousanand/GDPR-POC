package com.gdpr.poc.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gdpr.poc.model.GDPRFieldConfig;
import com.gdpr.poc.repository.GDPRFieldConfigRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration tests for GDPRConfigController.
 * Tests the runtime PII configuration API.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class GDPRConfigControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private GDPRFieldConfigRepository configRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private javax.persistence.EntityManager entityManager;

    @BeforeEach
    public void setup() {
        // Clear any existing configs including those from DataInitializer
        configRepository.deleteAll();
        entityManager.flush();
        entityManager.clear();
    }

    // ========== Health Check Endpoint ==========

    @Test
    public void testHealth_ReturnsOk() throws Exception {
        mockMvc.perform(get("/api/gdpr/config/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UP"))
            .andExpect(jsonPath("$.service").value("GDPR Runtime Configuration"));
    }

    // ========== Mark Field as PII Endpoint ==========

    @Test
    public void testMarkAsPii_ValidRequest_CreatesConfig() throws Exception {
        Map<String, Object> request = new HashMap<>();
        request.put("entityName", "User");
        request.put("fieldName", "loginCount");
        request.put("dataCategory", "BEHAVIORAL");
        request.put("exportable", true);
        request.put("anonymizable", true);
        request.put("anonymizationValue", "0");
        request.put("description", "Login count");
        request.put("changedBy", "admin");
        request.put("reason", "Testing");

        mockMvc.perform(post("/api/gdpr/config/mark-as-pii")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(jsonPath("$.field").value("User.loginCount"));

        // Verify database
        var config = configRepository.findByEntityNameAndFieldName("User", "loginCount");
        assertTrue(config.isPresent());
        assertTrue(config.get().isPii());
    }

    @Test
    public void testMarkAsPii_MinimalRequest_UsesDefaults() throws Exception {
        Map<String, Object> request = new HashMap<>();
        request.put("entityName", "User");
        request.put("fieldName", "accountStatus");  // Real field from User class

        mockMvc.perform(post("/api/gdpr/config/mark-as-pii")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.success").value(true));

        // Verify defaults were applied
        var config = configRepository.findByEntityNameAndFieldName("User", "accountStatus");
        assertTrue(config.isPresent());
        assertEquals("BEHAVIORAL", config.get().getDataCategory());
    }

    @Test
    public void testMarkAsPii_MissingEntityName_Returns400() throws Exception {
        Map<String, Object> request = new HashMap<>();
        request.put("fieldName", "testField");

        mockMvc.perform(post("/api/gdpr/config/mark-as-pii")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").exists());
    }

    @Test
    public void testMarkAsPii_BooleanAsString_ParsesCorrectly() throws Exception {
        Map<String, Object> request = new HashMap<>();
        request.put("entityName", "User");
        request.put("fieldName", "fullName");  // Real field from User class
        request.put("exportable", "true");
        request.put("anonymizable", "false");

        mockMvc.perform(post("/api/gdpr/config/mark-as-pii")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk());

        var config = configRepository.findByEntityNameAndFieldName("User", "fullName");
        assertTrue(config.isPresent());
        assertTrue(config.get().isExportable());
        assertFalse(config.get().isAnonymizable());
    }

    @Test
    public void testMarkAsPii_UpdateExisting_ModifiesConfig() throws Exception {
        // Create initial config using real field
        GDPRFieldConfig initial = new GDPRFieldConfig("User", "phoneNumber", true, "BEHAVIORAL", "admin", "Initial");
        configRepository.save(initial);
        configRepository.flush();

        // Update with new values
        Map<String, Object> request = new HashMap<>();
        request.put("entityName", "User");
        request.put("fieldName", "phoneNumber");
        request.put("dataCategory", "CONTACT_INFO");
        request.put("changedBy", "admin2");
        request.put("reason", "Updated");

        mockMvc.perform(post("/api/gdpr/config/mark-as-pii")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk());

        var config = configRepository.findByEntityNameAndFieldName("User", "phoneNumber");
        assertTrue(config.isPresent());
        assertEquals("CONTACT_INFO", config.get().getDataCategory());
    }

    // ========== Remove PII Marking Endpoint ==========

    @Test
    public void testRemovePii_ExistingConfig_UpdatesConfig() throws Exception {
        // Create PII config first using real field
        GDPRFieldConfig config = new GDPRFieldConfig("User", "address", true, "BEHAVIORAL", "admin", "Test");
        configRepository.save(config);
        configRepository.flush();

        Map<String, Object> request = new HashMap<>();
        request.put("entityName", "User");
        request.put("fieldName", "address");
        request.put("changedBy", "admin");
        request.put("reason", "No longer PII");

        mockMvc.perform(post("/api/gdpr/config/remove-pii")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(jsonPath("$.field").value("User.address"));

        // Verify it's no longer marked as PII
        var updated = configRepository.findByEntityNameAndFieldName("User", "address");
        assertTrue(updated.isPresent());
        assertFalse(updated.get().isPii());
    }

    @Test
    public void testRemovePii_MissingFields_Returns400() throws Exception {
        Map<String, Object> request = new HashMap<>();
        request.put("entityName", "User");

        mockMvc.perform(post("/api/gdpr/config/remove-pii")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").exists());
    }

    // ========== Get All PII Fields Endpoint ==========

    @Test
    public void testGetAllPiiFields_ReturnsAllPiiFields() throws Exception {
        // Create multiple PII configs
        configRepository.save(new GDPRFieldConfig("User", "email", true, "CONTACT_INFO", "admin", "Test"));
        configRepository.save(new GDPRFieldConfig("User", "phoneNumber", true, "CONTACT_INFO", "admin", "Test"));
        configRepository.save(new GDPRFieldConfig("User", "loginCount", false, "BEHAVIORAL", "admin", "Test"));
        configRepository.flush();

        mockMvc.perform(get("/api/gdpr/config/pii-fields"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.count").value(2))
            .andExpect(jsonPath("$.fields", hasSize(2)));
    }

    @Test
    public void testGetAllPiiFields_NoPiiFields_ReturnsEmpty() throws Exception {
        mockMvc.perform(get("/api/gdpr/config/pii-fields"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.count").value(0))
            .andExpect(jsonPath("$.fields", hasSize(0)));
    }

    // ========== Get Field Config Endpoint ==========

    @Test
    public void testGetFieldConfig_ExistingField_ReturnsConfig() throws Exception {
        GDPRFieldConfig config = new GDPRFieldConfig("User", "email", true, "CONTACT_INFO", "admin", "Test");
        configRepository.save(config);
        configRepository.flush();

        mockMvc.perform(get("/api/gdpr/config/field")
                .param("entity", "User")
                .param("field", "email"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isPii").value(true))
            .andExpect(jsonPath("$.dataCategory").value("CONTACT_INFO"));
    }

    @Test
    public void testGetFieldConfig_NonExistingField_ReturnsDefaultMetadata() throws Exception {
        mockMvc.perform(get("/api/gdpr/config/field")
                .param("entity", "User")
                .param("field", "nonexistent"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isPii").exists());
    }

    // ========== Get Entity Configs Endpoint ==========

    @Test
    public void testGetEntityConfigs_ReturnsAllConfigsForEntity() throws Exception {
        configRepository.save(new GDPRFieldConfig("User", "email", true, "CONTACT_INFO", "admin", "Test"));
        configRepository.save(new GDPRFieldConfig("User", "phoneNumber", true, "CONTACT_INFO", "admin", "Test"));
        configRepository.save(new GDPRFieldConfig("Order", "shippingAddress", true, "CONTACT_INFO", "admin", "Test"));
        configRepository.flush();

        mockMvc.perform(get("/api/gdpr/config/entity/User"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.entityName").value("User"))
            .andExpect(jsonPath("$.count").value(2))
            .andExpect(jsonPath("$.configurations", hasSize(2)));
    }

    @Test
    public void testGetEntityConfigs_NoConfigs_ReturnsEmpty() throws Exception {
        mockMvc.perform(get("/api/gdpr/config/entity/NonExistent"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.count").value(0))
            .andExpect(jsonPath("$.configurations", hasSize(0)));
    }

    // ========== Get Entity Fields With Status Endpoint ==========

    @Test
    public void testGetAllFieldsWithStatus_ReturnsAllFields() throws Exception {
        // Note: This requires the entity to be registered with the registry
        // The test may return empty if User is not registered in test context
        mockMvc.perform(get("/api/gdpr/config/entity-fields/User"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.entityName").value("User"))
            .andExpect(jsonPath("$.fields").isArray());
    }

    // ========== Delete Field Config Endpoint ==========

    @Test
    public void testDeleteFieldConfig_ExistingConfig_DeletesSuccessfully() throws Exception {
        configRepository.save(new GDPRFieldConfig("User", "dateOfBirth", true, "BEHAVIORAL", "admin", "Test"));
        configRepository.flush();

        mockMvc.perform(delete("/api/gdpr/config/field")
                .param("entity", "User")
                .param("field", "dateOfBirth"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(jsonPath("$.field").value("User.dateOfBirth"));

        // Verify it's deleted
        assertFalse(configRepository.findByEntityNameAndFieldName("User", "dateOfBirth").isPresent());
    }

    @Test
    public void testDeleteFieldConfig_NonExistingConfig_StillReturnsOk() throws Exception {
        mockMvc.perform(delete("/api/gdpr/config/field")
                .param("entity", "User")
                .param("field", "nonexistent"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.success").value(true));
    }

    // ========== Clear Cache Endpoint ==========

    @Test
    public void testClearCache_ReturnsSuccess() throws Exception {
        mockMvc.perform(post("/api/gdpr/config/clear-cache"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(jsonPath("$.message").value("Cache cleared successfully"));
    }

    // ========== Sync From Annotations Endpoint ==========

    @Test
    public void testSyncFromAnnotations_ReturnsCount() throws Exception {
        mockMvc.perform(post("/api/gdpr/config/sync-from-annotations")
                .param("syncedBy", "testAdmin"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(jsonPath("$.syncedBy").value("testAdmin"))
            .andExpect(jsonPath("$.syncedCount").exists());
    }

    @Test
    public void testSyncFromAnnotations_DefaultSyncedBy_UsesAdmin() throws Exception {
        mockMvc.perform(post("/api/gdpr/config/sync-from-annotations"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.syncedBy").value("admin"));
    }

    // ========== Integration Workflow Tests ==========

    @Test
    public void testCompleteWorkflow_MarkRemoveAndQuery() throws Exception {
        // Step 1: Mark field as PII using real field
        Map<String, Object> markRequest = new HashMap<>();
        markRequest.put("entityName", "User");
        markRequest.put("fieldName", "ipAddress");  // Real field from User class
        markRequest.put("dataCategory", "BEHAVIORAL");

        mockMvc.perform(post("/api/gdpr/config/mark-as-pii")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(markRequest)))
            .andExpect(status().isOk());

        // Step 2: Verify it appears in PII fields list
        mockMvc.perform(get("/api/gdpr/config/pii-fields"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.count").value(greaterThanOrEqualTo(1)));

        // Step 3: Query specific field config
        mockMvc.perform(get("/api/gdpr/config/field")
                .param("entity", "User")
                .param("field", "ipAddress"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isPii").value(true));

        // Step 4: Remove PII marking
        Map<String, Object> removeRequest = new HashMap<>();
        removeRequest.put("entityName", "User");
        removeRequest.put("fieldName", "ipAddress");
        removeRequest.put("reason", "Test completed");

        mockMvc.perform(post("/api/gdpr/config/remove-pii")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(removeRequest)))
            .andExpect(status().isOk());

        // Step 5: Verify it no longer appears in PII fields list
        var config = configRepository.findByEntityNameAndFieldName("User", "ipAddress");
        assertTrue(config.isPresent());
        assertFalse(config.get().isPii());

        // Step 6: Delete the config entirely
        mockMvc.perform(delete("/api/gdpr/config/field")
                .param("entity", "User")
                .param("field", "ipAddress"))
            .andExpect(status().isOk());

        // Step 7: Verify deletion
        assertFalse(configRepository.findByEntityNameAndFieldName("User", "ipAddress").isPresent());
    }

    @Test
    public void testMultipleEntitiesManagement() throws Exception {
        // Create configs for multiple entities using real fields
        Map<String, Object> userRequest = new HashMap<>();
        userRequest.put("entityName", "User");
        userRequest.put("fieldName", "loginCount");  // Real User field

        Map<String, Object> orderRequest = new HashMap<>();
        orderRequest.put("entityName", "Order");
        orderRequest.put("fieldName", "items");  // Real Order field

        mockMvc.perform(post("/api/gdpr/config/mark-as-pii")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(userRequest)))
            .andExpect(status().isOk());

        mockMvc.perform(post("/api/gdpr/config/mark-as-pii")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(orderRequest)))
            .andExpect(status().isOk());

        // Verify User configs
        mockMvc.perform(get("/api/gdpr/config/entity/User"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.count").value(greaterThanOrEqualTo(1)));

        // Verify Order configs
        mockMvc.perform(get("/api/gdpr/config/entity/Order"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.count").value(greaterThanOrEqualTo(1)));
    }
}
