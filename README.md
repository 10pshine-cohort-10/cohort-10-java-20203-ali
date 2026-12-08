# Contact Management System

Full-stack contact manager built for the 10Pearls Shine program (Java + React).

## Tech Stack

- Backend: Java 21, Spring Boot, Spring Data JPA
- Security: Spring Security (JWT planned)
- Database: MySQL
- Frontend: React.js (planned)
- Testing: JUnit, MockMvc, AssertJ
- Logging: SLF4J
- Quality Tools: Mockito, SonarQube (planned)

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

## Database and Test Setup

Create a dedicated test database and restricted user in MySQL:

```sql
CREATE DATABASE IF NOT EXISTS contactdb_test;

CREATE USER 'contact_test'@'localhost'
IDENTIFIED BY 'YOUR_TEST_PASSWORD';

GRANT ALL PRIVILEGES ON `contactdb_test`.*
TO 'contact_test'@'localhost';
```

Replace the password placeholder with a strong, unique password.

Set the application environment variables:

- `DB_URL`
- `DB_USERNAME`
- `DB_PASSWORD`

Before running tests, provision the test database and configure the following environment variables in Windows CMD:

```cmd
set "TEST_DB_USERNAME=contact_test"
set "TEST_DB_PASSWORD=YOUR_TEST_PASSWORD"
```

Run the test suite:

```cmd
cd backend
mvnw.cmd clean test
```

The test profile uses `create-drop` exclusively for the dedicated test database. Never reuse application database credentials for testing. Automated test runners must also provision the test database and supply the dedicated credentials before execution.
## Status

In progress.