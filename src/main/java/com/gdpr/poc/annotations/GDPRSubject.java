package com.gdpr.poc.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a field as the data subject identifier (typically user ID).
 * This field is used to identify which user's data should be processed
 * during GDPR operations (export, delete, anonymize).
 *
 * Each @GDPREntity must have exactly one field marked with @GDPRSubject.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface GDPRSubject {
}
