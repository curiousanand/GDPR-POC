package com.gdpr.poc.model;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Represents exported GDPR data for a data subject.
 * This is returned when a user exercises their "Right to Data Portability".
 */
public class GDPRDataExport {
    private String subjectId;
    private LocalDateTime exportDate;
    private Map<String, Map<String, Object>> data;

    public GDPRDataExport(String subjectId) {
        this.subjectId = subjectId;
        this.exportDate = LocalDateTime.now();
        this.data = new HashMap<>();
    }

    public void addEntityData(String entityName, Map<String, Object> entityData) {
        this.data.put(entityName, entityData);
    }

    public String getSubjectId() {
        return subjectId;
    }

    public void setSubjectId(String subjectId) {
        this.subjectId = subjectId;
    }

    public LocalDateTime getExportDate() {
        return exportDate;
    }

    public void setExportDate(LocalDateTime exportDate) {
        this.exportDate = exportDate;
    }

    public Map<String, Map<String, Object>> getData() {
        return data;
    }

    public void setData(Map<String, Map<String, Object>> data) {
        this.data = data;
    }

    @Override
    public String toString() {
        return "GDPRDataExport{" +
                "subjectId='" + subjectId + '\'' +
                ", exportDate=" + exportDate +
                ", data=" + data +
                '}';
    }
}
