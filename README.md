# API Coverage Analyzer

Spring Boot application to compare Swagger/OpenAPI endpoints with endpoints detected in Java automation projects (uploaded as ZIP files).

## Highlights

- Upload any Java automation project ZIP and analyze coverage against Swagger UI or OpenAPI docs URLs.
- Coverage statuses: COVERED, PARTIAL, MISSING.
- Diagnostic details for unmatched endpoints:
  - reason
  - matchedPathVariants
  - matchedMethods
- Smart scanner support for common test patterns:
  - direct HTTP client calls
  - helper methods
  - exchange calls with HttpMethod
  - fluent uri calls
  - RequestSpecification + wrapper calls
- UI capabilities:
  - Summary ring + hover details
  - Details filtering and search
  - Sortable columns
  - Collapsible sections

## Screenshot

![API Coverage Analyzer Home](docs/screenshots/home.png)

![API Coverage Analyzer Analysis Result](docs/screenshots/analysis-result.png)

## Tech Stack

- Java 21
- Spring Boot
- Maven
- Lombok
- Jackson
- Static HTML/CSS/JS frontend

## Run Locally

```bash
cd api-coverage-analyzer
mvn spring-boot:run
```

If running from parent directory:

```bash
mvn -f api-coverage-analyzer/pom.xml spring-boot:run
```

App URL:

- http://localhost:8080/

## Main API

### Health

- GET /health

### Swagger Parse

- GET /swagger/endpoints?url=...

### Upload ZIP

- POST /upload
- multipart field: file

### Analyze

- POST /analyze
- multipart fields:
  - file
  - swaggerUrl

Response schema:

```json
{
  "summary": {
    "total": 0,
    "covered": 0,
    "missing": 0,
    "partial": 0
  },
  "details": [
    {
      "path": "string",
      "method": "string",
      "status": "COVERED | PARTIAL | MISSING",
      "operationId": "string",
      "reason": "string",
      "matchedPathVariants": ["string"],
      "matchedMethods": ["string"]
    }
  ],
  "suggestions": ["string"]
}
```

### Export Last Result

- GET /export

### Debug Unmatched

- GET /debug/unmatched?status=ALL|MISSING|PARTIAL

## Coverage Rules

- COVERED: path + method matched.
- PARTIAL: path matched, method did not match.
- MISSING: no path match.

Path normalization includes placeholder normalization, for example {id} and {supplier_id} are treated as path variables.

## Adapter Config (For New Frameworks)

Method aliasing is configurable at:

- src/main/resources/coverage-adapters.properties

Example:

```properties
coverage.method.aliases=fetch:GET,create:POST,update:PUT,remove:DELETE
```

This helps onboard new automation wrappers without Java code changes.

## Useful Commands

Package build:

```bash
mvn -DskipTests package
```

## Known Limits

- Scanner is pattern-based (regex-driven), not a full Java AST engine.
- Extremely dynamic endpoint generation can still require adapter tuning.
- Result quality depends on network accessibility of target Swagger/OpenAPI endpoints.
