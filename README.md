# Contact Management System

Full-stack contact manager built for the 10Pearls Shine program (Java + React).

## Tech Stack

- Backend: Java 21, Spring Boot, Spring Data JPA
- Security: Spring Security, BCrypt, JWT (HS256)
- Rate Limiting: Caffeine
- Database: MySQL
- Frontend: React.js (planned)
- Testing: JUnit, MockMvc, AssertJ, Mockito
- Logging: SLF4J
- Quality Tools: SonarQube (planned)

## Project Structure

- `backend/` - Spring Boot API
- `frontend/` - React application

## Project Progress

### PR #1 - Project Setup (Merged)

- Initial project structure and Git configuration.

### PR #3 - Backend Skeleton (Merged)

- Spring Boot setup and database configuration.
- Environment-based database credentials.

### PR #2 - Database Entities (Merged)

- JPA entities, relationships and repositories.
- Separate test database configuration.
- Repository and entity tests.

### PR #4 - Global Exception Handling (Merged)

- Centralized exception handling.
- Standardized API error responses.
- HTTP 400, 404, 405, 409, 415 and 500 handling.
- Exception logging and MockMvc tests.

### PR #5 - Contact CRUD API (Merged)

- REST endpoints for contact management.
- Request and response DTOs.
- Service-layer business logic.
- Request and nested field validation.
- User-scoped repository queries.
- Cross-user access prevention.
- Invalid path parameter handling.
- Pessimistic locking for concurrent contact updates and deletions.
- Localhost-only default server configuration.
- HTTPS-enabled production profile.
- Service unit tests, API integration tests and database concurrency testing.

### PR #6 - User Registration and JWT Authentication

- User registration with BCrypt password hashing.
- Email-based authentication and normalization.
- Duplicate email and phone prevention.
- JWT generation and validation using HS256.
- Mandatory JWT subject and expiration claims.
- JWT issuer and signature validation.
- Stateless authentication.
- Replacement of HTTP Basic and session-based CSRF protection.
- Authentication endpoint rate limiting.
- Prevention of authentication response caching.
- Generic invalid credential responses.
- Authentication integration and rate-limiter reliability tests.

### PR #7 - Contact Search, Pagination and Sorting

- User-scoped search by first name, last name, full name, email and phone.
- Bounded pagination with deterministic sorting and page metadata.
- Literal wildcard escaping and validated query parameters.
- Batch fetching of email and phone collections to reduce N+1 queries.
- Search, pagination, sorting and ownership integration tests against MySQL.

## REST API Endpoints

| Method | Endpoint | Authentication | Success Status |
|--------|----------|----------------|----------------|
| POST | `/api/auth/register` | Public | 201 |
| POST | `/api/auth/login` | Public | 200 |
| POST | `/api/contacts` | JWT | 201 |
| GET | `/api/contacts` | JWT | 200 |
| GET | `/api/contacts/{id}` | JWT | 200 |
| PUT | `/api/contacts/{id}` | JWT | 200 |
| DELETE | `/api/contacts/{id}` | JWT | 204 |

Contacts are scoped to the authenticated user. Access to another user's contact returns HTTP 404.

PUT requests replace the contact's email and phone collections.

Pessimistic write locking serializes competing contact updates and deletions to prevent inconsistent collection replacements.

## Contact Search and Pagination

GET `/api/contacts` accepts the following optional query parameters:

| Parameter | Default | Allowed values |
|-----------|---------|----------------|
| `search` | Empty | Up to 100 characters |
| `page` | `0` | Non-negative integer (zero-based) |
| `size` | `20` | 1–100 |
| `sortBy` | `firstName` | `id`, `firstName`, `lastName`, `title` |
| `direction` | `asc` | `asc`, `desc` (case-insensitive) |

Example: `GET /api/contacts?search=ali&page=0&size=20&sortBy=firstName&direction=asc`

Search trims surrounding whitespace and matches substrings of first name, last name, full name, email or phone. Name and email matching is case-insensitive. The characters `%`, `_` and `!` are treated literally. Blank search lists owned contacts. Sorting uses database collation; non-ID sort fields use ascending ID as a tie-breaker. Invalid parameters or offsets above 2,147,483,647 return HTTP 400.

**Breaking response change:** The list endpoint now returns a page object instead of a bare JSON array, including when no query parameters are supplied.

Example response for no matching contacts:

```json
{
  "content": [],
  "page": 0,
  "size": 20,
  "totalElements": 0,
  "totalPages": 0,
  "first": true,
  "last": true
}
```

`content` contains the existing contact response objects. Pages beyond the available results return HTTP 200 with empty content and pagination metadata. Search results and counts are restricted to the authenticated user. Multiple matching fields or child records do not duplicate contacts.

Email and phone collections use Hibernate batch fetching with a batch size of 100. A local SQL check for a 20-contact page after clearing the persistence context showed five SELECT statements (user lookup, contact page, count, email batch and phone batch). This is a query-count check, not a latency benchmark. Substring searches and large offsets may become expensive as data grows.

## User Registration

POST `/api/auth/register`

```json
{
  "firstName": "Ali",
  "lastName": "Arshad",
  "email": "ali@example.com",
  "phone": "+923001234567",
  "password": "ExamplePassword123!"
}
```

### Registration Validation

- First and last names are required and limited to 100 characters.
- Email is required and must have a valid format.
- Phone number is optional.
- Passwords must contain at least 8 characters and must not exceed 72 UTF-8 bytes.
- Duplicate email addresses or phone numbers return HTTP 409.
- Email addresses are normalized before registration.
- Login prioritizes the original email lookup, with a case-insensitive fallback.
- Ambiguous email matches are rejected to protect account identity.

## User Login

POST `/api/auth/login`

```json
{
  "email": "ali@example.com",
  "password": "ExamplePassword123!"
}
```

Example response:

```json
{
  "accessToken": "<JWT_ACCESS_TOKEN>",
  "tokenType": "Bearer",
  "expiresIn": 1800
}
```

Include the access token in the Authorization header when accessing protected endpoints:

```http
Authorization: Bearer <JWT_ACCESS_TOKEN>
```

Invalid credentials, missing tokens, expired tokens and invalid tokens return HTTP 401.

## Contact Example Request

POST `/api/contacts`

```json
{
  "firstName": "Ali",
  "lastName": "Arshad",
  "title": "Developer",
  "emails": [
    {
      "email": "ali@example.com",
      "label": "WORK"
    }
  ],
  "phones": [
    {
      "phoneNumber": "+923001234567",
      "label": "PERSONAL"
    }
  ]
}
```

### Contact Validation Rules

- First and last names are required.
- Names and title have a maximum length of 100 characters.
- Email addresses must have a valid format.
- Phone numbers must contain 7 to 15 digits with an optional leading plus sign.
- Email and phone labels must be WORK, PERSONAL, HOME or OTHER.
- Email and phone collections are required but may be empty.
- Each collection supports a maximum of 20 entries.

## Authentication and Security

- JWT-based stateless authentication.
- HS256 signatures using a Base64-encoded secret of at least 256 bits.
- Access tokens expire after 30 minutes, subject to validator clock skew.
- Token issuer, signature, expiration and subject are validated.
- BCrypt password hashing and verification.
- Contact ownership is resolved from the authenticated identity.
- HTTP Basic authentication and form login are disabled.
- CSRF protection is disabled because authentication uses explicit Bearer headers rather than authentication cookies.
- Successful login responses use `Cache-Control: no-store`.
- The default server binds to `127.0.0.1` for local development.
- The production profile enables HTTPS on port 8443.
- Case-insensitive email authentication preserves existing account identity.
- Phone numbers are normalized with a leading plus sign to prevent format-based duplicates.

### Known Security Limitations

- Email and phone ownership verification is not implemented.
- HTTP 409 duplicate responses may reveal account existence.
- Rate limiting reduces abuse but does not eliminate these risks.
- Before deployment, audit existing email case collisions and resolve them while preserving user IDs and contact ownership.
- Email verification and secure account recovery are planned security enhancements.

### Authentication Rate Limiting

| Endpoint | Requests per IP per 60-second window |
|----------|-------------------------------------:|
| Login | 5 |
| Registration | 3 |

- All matching POST requests count toward the limit, including successful requests.
- Limits are independent for each endpoint and client IP.
- Excess requests return HTTP 429 with a Retry-After header.
- Concurrent requests are handled atomically.
- The cache is bounded to 10,000 entries.
- Forwarded IP headers are not directly trusted by the filter.

The current implementation uses an in-memory, single-instance rate limiter. Limits reset on application restart, and cache eviction may remove rate-limit entries. Shared IP addresses may share the same limits.

Distributed deployments require a shared rate-limiting mechanism and trusted proxy configuration.

The Retry-After header currently provides a conservative 60-second retry interval.

### JWT Secret Configuration

Generate a random 256-bit Base64-encoded secret in Windows CMD:

```cmd
for /f "delims=" %i in ('powershell -NoProfile -Command "$b=New-Object byte[] 32; [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)"') do @set "JWT_SECRET=%i"
```

Use a securely managed, persistent secret for production deployments.

Changing the signing secret invalidates previously issued tokens. Never commit or share actual JWT secrets.

### Production HTTPS Configuration

Non-local deployments must use the production profile with a valid, trusted TLS certificate. Do not expose the local development HTTP listener through a plaintext proxy.

Configure the SSL environment variables in Windows CMD:

```cmd
set "SSL_KEY_STORE=C:\path\to\certificate.p12"
set "SSL_KEY_STORE_PASSWORD=YOUR_KEYSTORE_PASSWORD"
```

After configuring the database and JWT environment variables, start the backend from the project root:

```cmd
cd backend
mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=prod
```

The production profile uses HTTPS on port 8443 and does not configure an additional HTTP listener.

HTTPS configuration was previously verified during the Contact CRUD milestone:

- Unauthenticated HTTPS requests returned HTTP 401.
- Plaintext HTTP requests on port 8443 were rejected.
- No HTTP listener was available on port 8080.

Self-signed certificates are intended only for local testing. Never commit private keys, keystores or SSL passwords.

## Database Setup

Create a dedicated application database and restricted MySQL user:

```sql
CREATE DATABASE IF NOT EXISTS contactdb;

CREATE USER 'contact_app'@'localhost'
IDENTIFIED BY 'YOUR_APP_PASSWORD';

GRANT ALL PRIVILEGES ON `contactdb`.*
TO 'contact_app'@'localhost';
```

Configure the application environment variables in Windows CMD:

```cmd
set "DB_URL=jdbc:mysql://localhost:3306/contactdb"
set "DB_USERNAME=contact_app"
set "DB_PASSWORD=YOUR_APP_PASSWORD"
```

Replace password placeholders with strong, unique passwords.

Configure `JWT_SECRET` as described above.

Start the local development server from the project root:

```cmd
cd backend
mvnw.cmd spring-boot:run
```

Local API base URL:

```text
http://127.0.0.1:8080
```

Never commit actual database credentials to version control.

## Test Database Setup

Create a dedicated test database and restricted MySQL user:

```sql
CREATE DATABASE IF NOT EXISTS contactdb_test;

CREATE USER 'contact_test'@'localhost'
IDENTIFIED BY 'YOUR_TEST_PASSWORD';

GRANT ALL PRIVILEGES ON `contactdb_test`.*
TO 'contact_test'@'localhost';
```

Configure test environment variables in Windows CMD:

```cmd
set "TEST_DB_USERNAME=contact_test"
set "TEST_DB_PASSWORD=YOUR_TEST_PASSWORD"

for /f "delims=" %i in ('powershell -NoProfile -Command "$b=New-Object byte[] 32; [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)"') do @set "TEST_JWT_SECRET=%i"
```

Run the test suite from the project root:

```cmd
cd backend
mvnw.cmd clean test
```

The test profile uses `create-drop` exclusively for the dedicated test database.

Never reuse application database credentials or JWT secrets for testing.

Automated test runners must provision the test database and supply the required environment variables before execution.

Environment variables configured using `set` apply only to the current CMD session.

## Test Coverage

| Test Category | Tests |
|---------------|------:|
| Application context | 1 |
| Entity tests | 2 |
| Repository tests | 3 |
| Global exception handling | 8 |
| Contact service unit tests | 19 |
| Contact API integration tests | 16 |
| Contact search integration tests | 22 |
| Contact concurrency integration test | 1 |
| Authentication integration tests | 25 |
| Rate-limiter reliability tests | 7 |
| User details service unit tests | 5 |
| **Total** | **109** |

Latest full regression result (December 24, 2026, before the final test-fixture adjustment):

- Tests run: 109
- Failures: 0
- Errors: 0
- Skipped: 0
- Build: SUCCESS

Integration tests cover CRUD operations, authentication, contact ownership, request validation, JWT validation and protected write operations.

Search integration tests cover name, email and phone matching, literal wildcards, pagination metadata, sorting, ownership isolation and invalid parameters. The adjusted batch-fetch test also passed separately.

Rate-limiter tests cover concurrent requests, expiration, independent limits and forwarded header handling.

The database concurrency test verifies that competing contact updates do not produce mixed email and phone collections.

## Local Runtime Verification

| Scenario | Result |
|----------|--------|
| Unauthenticated contact access | HTTP 401 |
| User registration | HTTP 201 |
| Valid login | Bearer token issued |
| Authenticated contact access | HTTP 200 |
| Invalid credentials | HTTP 401 |
| Rate-limit exceeded | HTTP 429 |

## Status

In progress.

### Planned Work

- React frontend integration.
- Additional testing and code quality improvements.
- SonarQube integration.
- Final project documentation.