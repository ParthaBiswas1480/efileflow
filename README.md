# eFileFlow

**Digital Government File Processing and Workflow Management System**

eFileFlow is a Spring Boot REST application that digitizes how official files move between government staff. A clerk creates a file and gets a unique tracking ID, an officer claims it and approves, rejects or returns it, and every action is stored in an audit history. A small HTML/CSS/JavaScript interface sits on top of the API.

## Features

- JWT login with BCrypt password hashing (stateless, no server sessions)
- Three roles: `ADMIN`, `OFFICER`, `CLERK`, enforced on the backend
- Clerk creates and submits a file; a unique tracking ID such as `EF-2026-00001` is generated from a PostgreSQL sequence
- Officer views submitted files and claims one; only the assigned officer can approve, reject or return it
- Rejection and return require remarks; a returned file goes back to its original clerk, who can correct and resubmit it
- Invalid status changes are blocked (for example a rejected file can never be approved)
- Audit history for every action: who, action, previous status, new status, remarks, time (insert-only)
- Optimistic locking, so two officers cannot claim the same file at the same time
- File list with status filter and tracking ID search; admin can view all files
- Unit tests with JUnit 5 and Mockito for the main business rules

## Workflow

```
SUBMITTED --claim (officer)--> UNDER_REVIEW
UNDER_REVIEW --approve (assigned officer)--> APPROVED            (final)
UNDER_REVIEW --reject  (assigned officer, remarks required)--> REJECTED   (final)
UNDER_REVIEW --return  (assigned officer, remarks required)--> RETURNED
RETURNED --resubmit (original clerk)--> SUBMITTED
```

| Role    | Can do                                                                 |
|---------|------------------------------------------------------------------------|
| CLERK   | Create files, view own files, resubmit own returned files               |
| OFFICER | View submitted files and files assigned to them, claim, approve, reject, return |
| ADMIN   | View all files and their history                                        |

## Tech stack

- Java 21, Maven (Maven Wrapper included)
- Spring Boot 4.2, Spring Web
- Spring Data JPA with Hibernate
- PostgreSQL
- Flyway (SQL migrations)
- Spring Security, JWT (jjwt), BCrypt
- Bean Validation
- JUnit 5 and Mockito
- Frontend: plain HTML, CSS and JavaScript (served by Spring Boot)

## Project structure

```
src/main/java/com/efileflow/efileflow/
  config/        security configuration, demo data initializer
  controller/    REST controllers
  dto/           request and response records
  entity/        JPA entities (User, GovernmentFile, FileHistory)
  enums/         Role, FileStatus, FileAction
  exception/     custom exceptions and global exception handler
  repository/    Spring Data JPA repositories
  security/      JwtService, JwtAuthenticationFilter
  service/       business logic (AuthService, FileService)
src/main/resources/
  db/migration/  Flyway migrations (V1, V2)
  static/        frontend (index.html, files.html, file.html, css, js)
src/test/java/   unit tests
```

## Database design

| Table | Purpose |
|-------|---------|
| `users` | username, BCrypt password hash, full name, role, active flag |
| `government_files` | tracking ID, subject, description, status, creator, assigned officer, version (optimistic locking) |
| `file_history` | one row per action: file, user, action, previous status, new status, remarks, timestamp |

The tracking number comes from the PostgreSQL sequence `file_tracking_seq`. Tables are created by Flyway migrations; Hibernate only validates the schema (`ddl-auto=validate`).

## Getting started

### Prerequisites

- JDK 21 or newer
- PostgreSQL (developed and tested on PostgreSQL 18)
- Git

### 1. Clone the project

```
git clone https://github.com/ParthaBiswas1480/efileflow.git
cd efileflow
```

### 2. Create the database

In pgAdmin or `psql`, create an empty database:

```sql
CREATE DATABASE efileflow;
```

The application connects to `localhost:5432` as user `postgres` by default. Change `spring.datasource.url` and `spring.datasource.username` in `src/main/resources/application.properties` if yours differ. Flyway creates all tables when the application starts.

### 3. Set the secrets as environment variables

No passwords or keys are stored in the repository.

- `DB_PASSWORD`: your PostgreSQL password
- `JWT_SECRET`: a random string of **at least 32 characters** used to sign tokens

Windows (Command Prompt):

```
set "DB_PASSWORD=your_database_password"
set "JWT_SECRET=your_own_long_random_secret_at_least_32_chars"
```

macOS / Linux:

```
export DB_PASSWORD='your_database_password'
export JWT_SECRET='your_own_long_random_secret_at_least_32_chars'
```

### 4. Run the application

Windows:

```
mvnw.cmd spring-boot:run
```

macOS / Linux:

```
./mvnw spring-boot:run
```

Open http://localhost:8080/index.html in your browser.

### 5. Demo users (local development only)

With `app.seed-demo-users=true` (the default in `application.properties`) three users are created on startup if they do not exist yet. Set it to `false` for any real deployment.

| Username   | Password       | Role    |
|------------|----------------|---------|
| `admin`    | `Admin@123`    | ADMIN   |
| `officer1` | `Officer@123`  | OFFICER |
| `clerk1`   | `Clerk@123`    | CLERK   |

### Try the workflow

1. Log in as `clerk1` and create a file.
2. Log in as `officer1`, open the file and claim it, then return it with remarks.
3. Log in as `clerk1`, open the returned file, edit it and resubmit.
4. Log in as `officer1`, claim it again and approve it.
5. Log in as `admin` and open the file to see the full movement history.

## API

Send the token from the login response as `Authorization: Bearer <token>`.

| Method | Endpoint | Role | Description |
|--------|----------|------|-------------|
| POST | `/api/auth/login` | public | Log in, returns a JWT |
| GET | `/api/auth/me` | any logged-in user | Current username and role |
| POST | `/api/files` | CLERK | Create and submit a file |
| GET | `/api/files?status=&search=` | any logged-in user | List files visible to the caller, optional status filter and tracking ID search |
| GET | `/api/files/{id}` | any logged-in user | File details with full history (if the caller may view it) |
| POST | `/api/files/{id}/claim` | OFFICER | Claim a submitted file |
| POST | `/api/files/{id}/approve` | OFFICER | Approve (remarks optional) |
| POST | `/api/files/{id}/reject` | OFFICER | Reject (remarks required) |
| POST | `/api/files/{id}/return` | OFFICER | Return to the clerk (remarks required) |
| POST | `/api/files/{id}/resubmit` | CLERK | Correct and resubmit a returned file |

### Examples

Login:

```
POST /api/auth/login
Content-Type: application/json

{"username": "clerk1", "password": "Clerk@123"}
```

Response `200`:

```json
{
  "token": "<jwt>",
  "username": "clerk1",
  "fullName": "Clerk One",
  "role": "CLERK"
}
```

Create a file:

```
POST /api/files
Authorization: Bearer <token>
Content-Type: application/json

{"subject": "Leave request", "description": "Casual leave for 2 days"}
```

Response `201`:

```json
{
  "id": 1,
  "trackingId": "EF-2026-00001",
  "subject": "Leave request",
  "description": "Casual leave for 2 days",
  "status": "SUBMITTED",
  "createdBy": "clerk1",
  "assignedOfficer": null,
  "createdAt": "...",
  "updatedAt": "..."
}
```

Return a file (officer):

```
POST /api/files/1/return
Authorization: Bearer <token>
Content-Type: application/json

{"remarks": "Please attach the form"}
```

### Status codes

| Code | Meaning |
|------|---------|
| 200 / 201 | Success / created |
| 400 | Validation error, for example missing remarks |
| 401 | Missing, invalid or expired token, or wrong login |
| 403 | Logged in but not allowed (wrong role, not your file) |
| 404 | File not found |
| 409 | Invalid status change, or the file was changed by someone else at the same time |

## Security notes

- Passwords are stored only as BCrypt hashes.
- JWTs are signed with HS256 using a secret from an environment variable and expire after 60 minutes. The server keeps no session, so logging out means the browser deletes its token.
- Permissions are enforced in the backend twice: URL rules in `SecurityConfig` and checks in the service layer (role, ownership, current status). Hiding buttons in the UI is only a convenience.
- The audit table has no update or delete path in the application code.

## Running the tests

```
mvnw.cmd test
```

(`./mvnw test` on macOS / Linux.) Set `DB_PASSWORD` and `JWT_SECRET` first, because the application context test starts the full application against your local database.

The unit tests (JUnit 5, Mockito) cover BCrypt hashing, token creation and validation, the JWT filter, login, demo user seeding, file creation and tracking ID format, file visibility rules, and every workflow action including invalid transitions and rejection without remarks.

## Screenshots

| Login | File list |
|-------|-----------|
| ![Login](docs/screenshots/login.png) | ![Files](docs/screenshots/files.png) |

| File details and history |
|--------------------------|
| ![File details](docs/screenshots/file-details.png) |

## Known limitations

- No document upload or versioning
- No departments; officers see all submitted files
- No pagination; filtering of the list is done in Java
- No refresh tokens; the token is kept in `localStorage`
- No MockMvc or database integration tests yet, only unit tests......................