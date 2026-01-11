package com.gdpr.poc.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a class as containing GDPR-protected data.
 * Any class annotated with @GDPREntity will be automatically scanned
 * for GDPR compliance operations.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface GDPREntity {
    /**
     * Description of the entity for audit purposes
     */
    String description() default "";

    /**
     * Whether this entity requires explicit consent
     */
    boolean requiresConsent() default true;
}
