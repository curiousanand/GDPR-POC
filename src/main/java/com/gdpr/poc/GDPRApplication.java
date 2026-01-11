package com.gdpr.poc;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

/**
 * Spring Boot Application for GDPR POC.
 *
 * Features:
 * - REST API for GDPR operations (export, delete, anonymize)
 * - H2 In-memory database with dummy data
 * - Automatic GDPR compliance
 * - RUNTIME CONFIGURATION via database (no code changes needed!)
 * - Caching for performance
 *
 * Access:
 * - API: http://localhost:8080/api/gdpr
 * - Config API: http://localhost:8080/api/gdpr/config
 * - H2 Console: http://localhost:8080/h2-console
 * - Swagger UI (if enabled): http://localhost:8080/swagger-ui.html
 */
@SpringBootApplication
@EnableCaching
public class GDPRApplication {

    public static void main(String[] args) {
        SpringApplication.run(GDPRApplication.class, args);
        System.out.println("\n" +
            "========================================\n" +
            "  GDPR POC Application Started!  \n" +
            "========================================\n" +
            "API Base URL: http://localhost:8080/api/gdpr\n" +
            "H2 Console:   http://localhost:8080/h2-console\n" +
            "  JDBC URL:   jdbc:h2:mem:gdprdb\n" +
            "  Username:   sa\n" +
            "  Password:   \n" +
            "========================================\n");
    }
}
