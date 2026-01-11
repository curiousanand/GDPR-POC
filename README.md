# GDPR Compliance Framework

A Java-based framework that handles GDPR compliance automatically using annotations. The idea is simple: tag your data once, and the framework takes care of all the compliance requirements.

## What It Does

This framework helps you comply with GDPR regulations without writing repetitive code for every new field or entity. Instead of manually updating your export, deletion, and anonymization logic every time you add a new user field, you just annotate it once and you're done.

## How It Works

There are three ways to mark data as personally identifiable:

1. **Annotations** - Add `@GDPRData` to fields in your code
2. **Auto-discovery** - Entities with `@GDPREntity` are automatically found at startup
3. **Runtime configuration** - Mark fields as PII through an API call, no code changes or restarts needed

The third option is the interesting one. Let's say legal tells you that IP addresses are now considered PII in your region. Instead of changing code, running tests, and deploying, you just make an API call and it's done. Takes about a minute.

## What You Can Do

**Export user data**
Returns all personal data for a user in JSON format. Useful for data portability requests.

**Delete user data**
Permanently removes all records associated with a user.

**Anonymize data**
Replaces personal information with placeholder values. Keeps the data structure intact for analytics but removes identifiable information.

**Manage consent**
Track and verify user consent for different types of data processing.

**Audit logs**
Every operation gets logged automatically - who did what, when, and to which data.

**Runtime PII marking**
Add or remove PII tags on fields through the API without touching code.

## Quick Start

Start the application:
```bash
mvn spring-boot:run
```

The API will be available at `http://localhost:8080/api/gdpr`

Try exporting user data:
```bash
curl http://localhost:8080/api/gdpr/export/USR001
```

Mark a field as PII at runtime:
```bash
curl -X POST http://localhost:8080/api/gdpr/config/mark-as-pii \
  -H "Content-Type: application/json" \
  -d '{"entityName":"User","fieldName":"loginCount","dataCategory":"BEHAVIORAL"}'
```

## Database Console

The H2 database console is available at `http://localhost:8080/h2-console`

Connection details:
- JDBC URL: `jdbc:h2:mem:gdprdb`
- Username: `sa`
- Password: (leave blank)

## Adding GDPR Compliance to Your Entities

```java
@Entity
@GDPREntity
public class User {

    @GDPRSubject
    private String userId;

    @GDPRData(
        category = DataCategory.CONTACT,
        exportable = true,
        anonymizable = true
    )
    private String email;

    // regular fields don't need annotations
    private String accountStatus;
}
```

That's it. The framework will handle exports, deletions, and anonymization automatically.

## Tech Stack

- Java 11
- Spring Boot 2.7.14
- Maven
- H2 Database (easily switchable to PostgreSQL or MySQL)
- Spring Data JPA

## Testing

Run the tests:
```bash
mvn test
```

All 36 tests should pass in about 3-4 seconds.

## Documentation

Detailed documentation is in the `/docs` folder:
- Architecture details
- Complete API reference
- Design decisions
- Usage examples

## What This Solves

Normally, when you need to add GDPR compliance, you end up with a lot of repetitive code. Every time you add a new field to your User entity, you need to:
- Update the export method
- Update the deletion logic
- Update the anonymization logic
- Update the tests
- Deploy everything

With this framework, you just add an annotation (or make an API call) and it's handled automatically. New fields get included in exports, deletions, and anonymization without any additional code.

The runtime configuration feature is particularly useful for emergency compliance changes. If regulations change or your legal team updates what counts as PII, you can make the change immediately without going through a full deployment cycle.

## Current Status

This is a proof of concept demonstrating the approach. For production use, you'd want to add:
- Authentication and authorization
- A production database instead of H2
- Rate limiting on the APIs
- More comprehensive error handling
- Monitoring and alerting

The core framework is solid and all the main GDPR features are implemented and tested.
