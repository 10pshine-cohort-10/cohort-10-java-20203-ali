# Contact Management System

Full-stack contact manager built for the 10Pearls Shine program (Java + React).

## Tech Stack

- Backend: Java 21, Spring Boot, Spring Data JPA
- Security: Spring Security, BCrypt, HTTP Basic (JWT planned)
- Database: MySQL
- Frontend: React.js (planned)
- Testing: JUnit, MockMvc, AssertJ, Mockito
- Logging: SLF4J
- Quality Tools: SonarQube (planned)

## Project Structure

- `backend/` - Spring Boot API
- `frontend/` - React application

## Project Progress

### PR #1 - Project Setup
- Initial project structure and Git configuration.

### PR #3 - Backend Skeleton
- Spring Boot setup and database configuration.
- Environment-based database credentials.

### PR #2 - Database Entities
- JPA entities, relationships and repositories.
- Separate test database configuration.
- Repository and entity tests.

### PR #4 - Global Exception Handling
- Centralized exception handling.
- Standardized API error responses.
- HTTP 400, 404, 405, 409, 415 and 500 handling.
- Exception logging and MockMvc tests.

### PR #5 - Contact CRUD API (Pending Review)
- REST endpoints for contact management.
- Request and response DTOs.
- Service-layer business logic.
- Request and nested field validation.
- User-scoped repository queries.
- Database-backed HTTP Basic authentication.
- BCrypt password verification.
- Cross-user access prevention.
- CSRF protection and token retrieval.
- Invalid path parameter handling.
- Service unit tests and API integration tests.

## REST API Endpoints

| Method | Endpoint | Description | Success Status |
|--------|----------|-------------|----------------|
| GET | `/api/csrf` | Retrieve CSRF token | 200 |
| POST | `/api/contacts` | Create contact | 201 |
| GET | `/api/contacts` | List owned contacts | 200 |
| GET | `/api/contacts/{id}` | Retrieve contact | 200 |
| PUT | `/api/contacts/{id}` | Update contact | 200 |
| DELETE | `/api/contacts/{id}` | Delete contact | 204 |

All API endpoints require authentication.

Contacts are scoped to the authenticated user. Access to another user's contact returns HTTP 404.

PUT requests replace the contact's email and phone collections.

## Example Request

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

### Validation Rules

- First and last names are required.
- Names and title have a maximum length of 100 characters.
- Email addresses must have a valid format.
- Phone numbers must contain 7 to 15 digits with an optional leading plus sign.
- Email and phone labels must be WORK, PERSONAL, HOME or OTHER.
- Email and phone collections are required but may be empty.
- Each collection supports a maximum of 20 entries.

## Authentication and Security

- HTTP Basic authentication is currently used.
- Authentication uses existing user email addresses.
- Passwords are verified using BCrypt.
- Contact ownership is resolved from the authenticated identity.
- CSRF protection remains enabled for state-changing requests.
- JWT authentication is pending.
- User registration is not yet implemented.
- HTTPS is required when deploying HTTP Basic authentication outside local development.

### CSRF Token

Get a CSRF token from `/api/csrf` using Basic authentication. For POST, PUT and DELETE requests, send the token in the `X-CSRF-TOKEN` header along with the same `JSESSIONID` cookie.

Basic authentication is required on every request. The session is only used for CSRF protection.

Missing or invalid tokens return HTTP 403. Retrieve a new token if the session expires.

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
```

Run the test suite from the project root:

```cmd
cd backend
mvnw.cmd clean test
```

The test profile uses `create-drop` exclusively for the dedicated test database.

Never reuse application database credentials for testing.

Automated test runners must also provision the test database and supply the dedicated credentials before execution.

Environment variables configured using `set` apply only to the current CMD session.

## Test Coverage

| Test Category | Tests |
|---------------|------:|
| Application context | 1 |
| Entity tests | 2 |
| Repository tests | 3 |
| Global exception handling | 8 |
| Contact service unit tests | 10 |
| Contact API integration tests | 16 |
| Total | 40 |

Integration tests cover CRUD operations, authentication, contact ownership, request validation, CSRF token retrieval and protected write operations.

## Status

In progress.

### Planned Work

- User registration and JWT authentication.
- Contact searching and pagination.
- React frontend integration.
- Additional testing and code quality improvements.
- SonarQube integration.