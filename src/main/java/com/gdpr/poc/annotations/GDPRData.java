package com.gdpr.poc.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a field as containing GDPR-protected personal data.
 * Fields with this annotation will be automatically handled during
 * export, anonymization, and deletion operations.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface GDPRData {
    /**
     * Category of personal data
     */
    DataCategory category();

    /**
     * Whether this field can be exported (Right to Data Portability)
     */
    boolean exportable() default true;

    /**
     * Whether this field should be anonymized when user requests deletion
     */
    boolean anonymizable() default true;

    /**
     * Custom anonymization value (e.g., "***DELETED***", "ANONYMIZED")
     * If empty, default anonymization strategy will be used
     */
    String anonymizationValue() default "";

    /**
     * Description of the data for documentation/audit purposes
     */
    String description() default "";
}
