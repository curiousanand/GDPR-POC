package com.gdpr.poc.service;

import com.gdpr.poc.model.GDPRFieldConfig;
import com.gdpr.poc.repository.GDPRFieldConfigRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for GDPRFieldConfigService.
 * Tests the runtime PII configuration service logic.
 */
public class GDPRFieldConfigServiceTest {

    @Mock
    private GDPRFieldConfigRepository configRepository;

    @InjectMocks
    private GDPRFieldConfigService configService;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    // ========== getConfig Tests ==========

    @Test
    public void testGetConfig_ExistingConfig_ReturnsConfig() {
        GDPRFieldConfig config = new GDPRFieldConfig("User", "email", true, "CONTACT_INFO", "admin", "Test");
        when(configRepository.findByEntityNameAndFieldName("User", "email")).thenReturn(Optional.of(config));

        Optional<GDPRFieldConfig> result = configService.getConfig("User", "email");

        assertTrue(result.isPresent());
        assertEquals("email", result.get().getFieldName());
        assertTrue(result.get().isPii());
    }

    @Test
    public void testGetConfig_NonExistingConfig_ReturnsEmpty() {
        when(configRepository.findByEntityNameAndFieldName("User", "nonexistent")).thenReturn(Optional.empty());

        Optional<GDPRFieldConfig> result = configService.getConfig("User", "nonexistent");

        assertFalse(result.isPresent());
    }

    // ========== markAsPii Tests ==========

    @Test
    public void testMarkAsPii_NewField_CreatesConfig() {
        when(configRepository.findByEntityNameAndFieldName("User", "loginCount")).thenReturn(Optional.empty());
        when(configRepository.save(any(GDPRFieldConfig.class))).thenAnswer(invocation -> invocation.getArgument(0));

        GDPRFieldConfig result = configService.markAsPii("User", "loginCount", "BEHAVIORAL",
                true, true, "0", "Login count field", "admin", "Testing");

        assertNotNull(result);
        assertTrue(result.isPii());
        assertEquals("loginCount", result.getFieldName());
        assertEquals("BEHAVIORAL", result.getDataCategory());
        verify(configRepository, times(1)).save(any(GDPRFieldConfig.class));
    }

    @Test
    public void testMarkAsPii_ExistingField_UpdatesConfig() {
        GDPRFieldConfig existing = new GDPRFieldConfig("User", "loginCount", false, "NONE", "admin", "Old");
        when(configRepository.findByEntityNameAndFieldName("User", "loginCount")).thenReturn(Optional.of(existing));
        when(configRepository.save(any(GDPRFieldConfig.class))).thenAnswer(invocation -> invocation.getArgument(0));

        GDPRFieldConfig result = configService.markAsPii("User", "loginCount", "BEHAVIORAL",
                true, true, "0", "Updated description", "admin2", "Update");

        assertNotNull(result);
        assertTrue(result.isPii());
        assertEquals("BEHAVIORAL", result.getDataCategory());
        assertEquals("admin2", result.getUpdatedBy());
        verify(configRepository, times(1)).save(existing);
    }

    @Test
    public void testMarkAsPii_InvalidEntityClass_ThrowsException() {
        when(configRepository.findByEntityNameAndFieldName("NonExistent", "field")).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> {
            configService.markAsPii("NonExistent", "field", "BEHAVIORAL",
                    true, true, null, null, "admin", "Test");
        });
    }

    @Test
    public void testMarkAsPii_InvalidFieldName_ThrowsException() {
        when(configRepository.findByEntityNameAndFieldName("User", "nonexistentField")).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> {
            configService.markAsPii("User", "nonexistentField", "BEHAVIORAL",
                    true, true, null, null, "admin", "Test");
        });
    }

    @Test
    public void testMarkAsPii_SubjectField_ForcesAnonymizableFalse() {
        when(configRepository.findByEntityNameAndFieldName("User", "userId")).thenReturn(Optional.empty());
        when(configRepository.save(any(GDPRFieldConfig.class))).thenAnswer(invocation -> invocation.getArgument(0));

        GDPRFieldConfig result = configService.markAsPii("User", "userId", "PERSONAL_INFO",
                true, true, null, null, "admin", "Test");

        assertNotNull(result);
        assertTrue(result.isPii());
        assertFalse(result.isAnonymizable()); // Should be forced to false for subject fields
    }

    // ========== removePiiMarking Tests ==========

    @Test
    public void testRemovePiiMarking_ExistingConfig_UpdatesConfig() {
        GDPRFieldConfig existing = new GDPRFieldConfig("User", "loginCount", true, "BEHAVIORAL", "admin", "Test");
        when(configRepository.findByEntityNameAndFieldName("User", "loginCount")).thenReturn(Optional.of(existing));
        when(configRepository.save(any(GDPRFieldConfig.class))).thenAnswer(invocation -> invocation.getArgument(0));

        GDPRFieldConfig result = configService.removePiiMarking("User", "loginCount", "admin", "No longer needed");

        assertNotNull(result);
        assertFalse(result.isPii());
        assertEquals("No longer needed", result.getChangeReason());
        verify(configRepository, times(1)).save(existing);
    }

    @Test
    public void testRemovePiiMarking_NonExistingConfig_ThrowsException() {
        when(configRepository.findByEntityNameAndFieldName("User", "nonexistent")).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> {
            configService.removePiiMarking("User", "nonexistent", "admin", "Test");
        });
    }

    // ========== getAllPiiFields Tests ==========

    @Test
    public void testGetAllPiiFields_ReturnsOnlyPiiFields() {
        GDPRFieldConfig pii1 = new GDPRFieldConfig("User", "email", true, "CONTACT_INFO", "admin", "Test");
        GDPRFieldConfig pii2 = new GDPRFieldConfig("User", "phone", true, "CONTACT_INFO", "admin", "Test");

        when(configRepository.findByIsPii(true)).thenReturn(Arrays.asList(pii1, pii2));

        List<GDPRFieldConfig> result = configService.getAllPiiFields();

        assertEquals(2, result.size());
        assertTrue(result.stream().allMatch(GDPRFieldConfig::isPii));
    }

    @Test
    public void testGetAllPiiFields_NoPiiFields_ReturnsEmpty() {
        when(configRepository.findByIsPii(true)).thenReturn(Arrays.asList());

        List<GDPRFieldConfig> result = configService.getAllPiiFields();

        assertEquals(0, result.size());
    }

    // ========== getEntityConfigs Tests ==========

    @Test
    public void testGetEntityConfigs_ReturnsAllConfigsForEntity() {
        GDPRFieldConfig config1 = new GDPRFieldConfig("User", "email", true, "CONTACT_INFO", "admin", "Test");
        GDPRFieldConfig config2 = new GDPRFieldConfig("User", "phone", true, "CONTACT_INFO", "admin", "Test");

        when(configRepository.findByEntityName("User")).thenReturn(Arrays.asList(config1, config2));

        List<GDPRFieldConfig> result = configService.getEntityConfigs("User");

        assertEquals(2, result.size());
        assertTrue(result.stream().allMatch(c -> c.getEntityName().equals("User")));
    }

    @Test
    public void testGetEntityConfigs_NoConfigs_ReturnsEmpty() {
        when(configRepository.findByEntityName("Order")).thenReturn(Arrays.asList());

        List<GDPRFieldConfig> result = configService.getEntityConfigs("Order");

        assertEquals(0, result.size());
    }

    // ========== deleteConfig Tests ==========

    @Test
    public void testDeleteConfig_ExistingConfig_DeletesSuccessfully() {
        GDPRFieldConfig config = new GDPRFieldConfig("User", "email", true, "CONTACT_INFO", "admin", "Test");
        when(configRepository.findByEntityNameAndFieldName("User", "email")).thenReturn(Optional.of(config));
        doNothing().when(configRepository).delete(config);

        configService.deleteConfig("User", "email");

        verify(configRepository, times(1)).delete(config);
    }

    @Test
    public void testDeleteConfig_NonExistingConfig_DoesNothing() {
        when(configRepository.findByEntityNameAndFieldName("User", "nonexistent")).thenReturn(Optional.empty());

        configService.deleteConfig("User", "nonexistent");

        verify(configRepository, never()).delete(any());
    }

    // ========== clearCache Tests ==========

    @Test
    public void testClearCache_ExecutesSuccessfully() {
        // Cache clearing is handled by @CacheEvict annotations
        // This test just verifies the method executes without errors
        assertDoesNotThrow(() -> configService.clearCache());
    }

    // ========== isFieldPii Tests ==========

    @Test
    public void testIsFieldPii_ConfiguredAsTrue_ReturnsTrue() {
        GDPRFieldConfig config = new GDPRFieldConfig("User", "email", true, "CONTACT_INFO", "admin", "Test");
        when(configRepository.findByEntityNameAndFieldName("User", "email")).thenReturn(Optional.of(config));

        Boolean result = configService.isFieldPii("User", "email");

        assertTrue(result);
    }

    @Test
    public void testIsFieldPii_ConfiguredAsFalse_ReturnsFalse() {
        GDPRFieldConfig config = new GDPRFieldConfig("User", "loginCount", false, "BEHAVIORAL", "admin", "Test");
        when(configRepository.findByEntityNameAndFieldName("User", "loginCount")).thenReturn(Optional.of(config));

        Boolean result = configService.isFieldPii("User", "loginCount");

        assertFalse(result);
    }

    @Test
    public void testIsFieldPii_NoConfig_ReturnsNull() {
        when(configRepository.findByEntityNameAndFieldName("User", "unconfigured")).thenReturn(Optional.empty());

        Boolean result = configService.isFieldPii("User", "unconfigured");

        assertNull(result); // null means check annotation
    }

    // ========== getFieldMetadata Tests ==========

    @Test
    public void testGetFieldMetadata_WithDatabaseConfig_ReturnsFullMetadata() {
        GDPRFieldConfig config = new GDPRFieldConfig("User", "email", true, "CONTACT_INFO", "admin", "Test");
        when(configRepository.findByEntityNameAndFieldName("User", "email")).thenReturn(Optional.of(config));

        Map<String, Object> result = configService.getFieldMetadata("User", "email");

        assertEquals("User", result.get("entityName"));
        assertEquals("email", result.get("fieldName"));
        assertEquals(true, result.get("isPii"));
        assertEquals("CONTACT_INFO", result.get("dataCategory"));
        assertEquals("DATABASE", result.get("source"));
        assertEquals(true, result.get("exportable"));
        assertEquals(true, result.get("anonymizable"));
    }

    @Test
    public void testGetFieldMetadata_WithoutDatabaseConfig_ReturnsAnnotationSource() {
        when(configRepository.findByEntityNameAndFieldName("User", "unconfigured")).thenReturn(Optional.empty());

        Map<String, Object> result = configService.getFieldMetadata("User", "unconfigured");

        assertEquals("User", result.get("entityName"));
        assertEquals("unconfigured", result.get("fieldName"));
        assertEquals("ANNOTATION", result.get("source"));
    }

    // ========== getAllFieldsWithStatus Tests ==========

    @Test
    public void testGetAllFieldsWithStatus_ValidEntity_ReturnsAllFields() {
        when(configRepository.findByEntityName("User")).thenReturn(Arrays.asList());

        List<Map<String, Object>> result = configService.getAllFieldsWithStatus("User");

        assertNotNull(result);
        assertFalse(result.isEmpty()); // User entity has fields
        assertTrue(result.stream().allMatch(field -> field.containsKey("fieldName")));
        assertTrue(result.stream().allMatch(field -> field.containsKey("isPii")));
        assertTrue(result.stream().allMatch(field -> field.containsKey("fieldType")));
    }

    @Test
    public void testGetAllFieldsWithStatus_WithDatabaseConfigs_MergesCorrectly() {
        GDPRFieldConfig emailConfig = new GDPRFieldConfig("User", "email", true, "CONTACT_INFO", "admin", "Test");
        when(configRepository.findByEntityName("User")).thenReturn(Arrays.asList(emailConfig));

        List<Map<String, Object>> result = configService.getAllFieldsWithStatus("User");

        assertNotNull(result);

        // Find email field
        Optional<Map<String, Object>> emailField = result.stream()
                .filter(f -> "email".equals(f.get("fieldName")))
                .findFirst();

        assertTrue(emailField.isPresent());
        assertEquals(true, emailField.get().get("isPii"));
        assertEquals("DATABASE", emailField.get().get("source"));
        assertEquals("CONTACT_INFO", emailField.get().get("dataCategory"));
    }

    @Test
    public void testGetAllFieldsWithStatus_InvalidEntity_ThrowsException() {
        when(configRepository.findByEntityName("NonExistent")).thenReturn(Arrays.asList());

        assertThrows(RuntimeException.class, () -> {
            configService.getAllFieldsWithStatus("NonExistent");
        });
    }
}
