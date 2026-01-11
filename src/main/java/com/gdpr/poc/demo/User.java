package com.gdpr.poc.demo;

import com.gdpr.poc.annotations.DataCategory;
import com.gdpr.poc.annotations.GDPRData;
import com.gdpr.poc.annotations.GDPREntity;
import com.gdpr.poc.annotations.GDPRSubject;

import javax.persistence.*;

/**
 * Sample User entity demonstrating GDPR annotations + JPA.
 * Notice how we combine:
 * - JPA annotations (@Entity, @Id) for database persistence
 * - GDPR annotations (@GDPREntity, @GDPRData) for compliance
 *
 * The framework automatically handles all compliance operations!
 */
@Entity
@Table(name = "users")
@GDPREntity(description = "User account information", requiresConsent = true)
public class User {

    @Id
    @GDPRSubject
    @Column(name = "user_id", unique = true, nullable = false)
    private String userId;

    @GDPRData(
        category = DataCategory.IDENTITY,
        exportable = true,
        anonymizable = true,
        description = "User's full name"
    )
    private String fullName;

    @GDPRData(
        category = DataCategory.CONTACT,
        exportable = true,
        anonymizable = true,
        description = "User's email address"
    )
    private String email;

    @GDPRData(
        category = DataCategory.CONTACT,
        exportable = true,
        anonymizable = true,
        anonymizationValue = "***-***-****",
        description = "User's phone number"
    )
    private String phoneNumber;

    @GDPRData(
        category = DataCategory.CONTACT,
        exportable = true,
        anonymizable = true,
        description = "User's home address"
    )
    private String address;

    @GDPRData(
        category = DataCategory.IDENTITY,
        exportable = true,
        anonymizable = false,
        description = "Date of birth"
    )
    private String dateOfBirth;

    @GDPRData(
        category = DataCategory.ONLINE_IDENTIFIER,
        exportable = true,
        anonymizable = true,
        description = "Last known IP address"
    )
    private String ipAddress;

    // Non-GDPR fields (not tagged) - these won't be included in exports/anonymization
    @Column(name = "account_status")
    private String accountStatus;

    @Column(name = "login_count")
    private int loginCount;

    // Default constructor required by JPA
    public User() {
    }

    public User(String userId, String fullName, String email, String phoneNumber,
                String address, String dateOfBirth, String ipAddress) {
        this.userId = userId;
        this.fullName = fullName;
        this.email = email;
        this.phoneNumber = phoneNumber;
        this.address = address;
        this.dateOfBirth = dateOfBirth;
        this.ipAddress = ipAddress;
        this.accountStatus = "ACTIVE";
        this.loginCount = 0;
    }

    // Getters and Setters

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public void setPhoneNumber(String phoneNumber) {
        this.phoneNumber = phoneNumber;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getDateOfBirth() {
        return dateOfBirth;
    }

    public void setDateOfBirth(String dateOfBirth) {
        this.dateOfBirth = dateOfBirth;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public void setIpAddress(String ipAddress) {
        this.ipAddress = ipAddress;
    }

    public String getAccountStatus() {
        return accountStatus;
    }

    public void setAccountStatus(String accountStatus) {
        this.accountStatus = accountStatus;
    }

    public int getLoginCount() {
        return loginCount;
    }

    public void setLoginCount(int loginCount) {
        this.loginCount = loginCount;
    }

    /**
     * toString with PII masked for security.
     * NEVER log PII data in plain text!
     *
     * GDPR Article 32: Security of processing - minimize exposure of personal data
     */
    @Override
    public String toString() {
        return "User{" +
                "userId='" + userId + '\'' +
                ", fullName='" + maskPII(fullName) + '\'' +
                ", email='" + maskEmail(email) + '\'' +
                ", phoneNumber='" + maskPhone(phoneNumber) + '\'' +
                ", address='" + maskPII(address) + '\'' +
                ", dateOfBirth='" + maskPII(dateOfBirth) + '\'' +
                ", ipAddress='" + maskIP(ipAddress) + '\'' +
                ", accountStatus='" + accountStatus + '\'' +
                ", loginCount=" + loginCount +
                '}';
    }

    // Helper methods to mask PII in toString()
    private String maskPII(String value) {
        if (value == null || value.length() <= 4) {
            return "***";
        }
        return "***" + value.substring(value.length() - 2);
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return "***@***.***";
        }
        String[] parts = email.split("@");
        return parts[0].charAt(0) + "***@" + parts[1];
    }

    private String maskPhone(String phone) {
        if (phone == null || phone.length() < 4) {
            return "***-***-****";
        }
        return "***-***-" + phone.substring(phone.length() - 4);
    }

    private String maskIP(String ip) {
        if (ip == null || !ip.contains(".")) {
            return "***.***.***.***";
        }
        String[] parts = ip.split("\\.");
        return "***.***.***." + (parts.length > 0 ? parts[parts.length - 1] : "***");
    }
}
