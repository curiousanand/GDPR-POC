package com.gdpr.poc.annotations;

/**
 * Categories of personal data as defined by GDPR
 */
public enum DataCategory {
    /**
     * Basic identity data (name, date of birth, etc.)
     */
    IDENTITY,

    /**
     * Contact information (email, phone, address)
     */
    CONTACT,

    /**
     * Financial data (credit card, bank account, salary)
     */
    FINANCIAL,

    /**
     * Health and medical data
     */
    HEALTH,

    /**
     * Biometric data (fingerprints, facial recognition)
     */
    BIOMETRIC,

    /**
     * Location data (GPS coordinates, IP address)
     */
    LOCATION,

    /**
     * Online identifiers (cookies, device IDs, IP addresses)
     */
    ONLINE_IDENTIFIER,

    /**
     * Employment and professional data
     */
    PROFESSIONAL,

    /**
     * Behavioral and preference data
     */
    BEHAVIORAL,

    /**
     * Special category data (race, religion, political opinions, etc.)
     */
    SENSITIVE,

    /**
     * General personal data not fitting other categories
     */
    GENERAL
}
