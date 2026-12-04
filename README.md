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

## Status

In progress.