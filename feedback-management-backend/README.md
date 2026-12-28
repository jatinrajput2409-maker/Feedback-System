# Feedback Management System – Backend

Spring Boot 3.5 (Java 21) REST API for a Multi-College Feedback Management System.
A Super Admin onboards colleges and their administrators; College Admins build and publish
dynamic feedback forms, share them by link or QR code, and review responses, analytics and
PDF reports. Public users submit feedback without an account.

## Tech stack

- Java 21, Spring Boot 3.5 (Web, Security, Data JPA, Validation)
- PostgreSQL (Supabase compatible) with Flyway migrations
- JWT access + refresh tokens (jjwt 0.12), BCrypt passwords, token blacklist for logout
- Lombok, Bean Validation, Springdoc OpenAPI / Swagger UI
- ZXing (QR codes), OpenPDF (PDF reports)
- JUnit 5 + Mockito + MockMvc integration tests (H2 in PostgreSQL mode)

## Project structure

```
src/main/java/com/feedback/
  config/        security, CORS, OpenAPI, properties, rate limit, super admin bootstrap
  controller/    10 REST controllers
  dto/           request / response records
  entity/        JPA entities (User, Role, College, FeedbackForm, FeedbackQuestion, QuestionOption, FeedbackResponse, FeedbackAnswer, RefreshToken, RevokedToken, ActivityLog)
  enums/         RoleName, UserStatus, CollegeStatus, FormStatus, QuestionType
  exception/     global exception handler + custom exceptions
  mapper/        entity -> DTO mappers
  repository/    Spring Data JPA repositories
  security/      JWT filter, JWT service, user details service, entry points
  service/       service interfaces + impl/
  util/          PdfReportUtil, SecurityUtils, etc.
  validation/    QuestionValidator, AnswerValidator
src/main/resources/
  application.yml
  db/migration/  V1__create_initial_schema.sql, V2__create_feedback_tables.sql, V3__create_indexes_and_constraints.sql
src/test/java/com/feedback/   unit + integration tests
```

## Prerequisites

- JDK 21 or newer (build uses `--release 21`)
- Maven 3.9+
- A PostgreSQL database: [Supabase](https://supabase.com) (recommended) or local PostgreSQL

> Note: the build configures Lombok as an explicit annotation processor in `pom.xml`, so it also
> works on newer JDKs (23/24) where javac no longer runs annotation processing by default.

## 1. Create the database (Supabase)

1. Create a project at supabase.com.
2. Open **Project Settings → Database** and copy the connection details of the
   **direct / session connection (port 5432)**. Do **not** use the transaction pooler (port 6543)
   for Flyway migrations.
3. Create `.env` in this folder (`feedback-management-backend/.env`) from `.env.example`:

```bash
cp .env.example .env
```

Fill at least `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`,
`SUPER_ADMIN_EMAIL`, `SUPER_ADMIN_PASSWORD`.
`application.yml` imports `./.env` automatically (real environment variables take precedence).

## 2. Environment variables

| Variable | Required | Default | Description |
| --- | --- | --- | --- |
| `DB_HOST` | yes | `localhost` | PostgreSQL host (Supabase: `db.<ref>.supabase.co`) |
| `DB_PORT` | yes | `5432` | PostgreSQL port |
| `DB_NAME` | yes | `postgres` | Database name |
| `DB_USERNAME` | yes | `postgres` | Database user |
| `DB_PASSWORD` | yes | – | Database password |
| `DB_SSL_MODE` | no | `require` | JDBC `sslmode` (`require` for Supabase, `disable` for local) |
| `DB_POOL_MAX_SIZE` / `DB_POOL_MIN_IDLE` | no | `10` / `2` | HikariCP pool tuning |
| `JWT_SECRET` | yes | – | Random secret, **at least 32 characters** (e.g. `openssl rand -base64 48`). App fails fast if unset/short |
| `JWT_ACCESS_EXPIRATION` | no | `900000` | Access token TTL (ms, default 15 min) |
| `JWT_REFRESH_EXPIRATION` | no | `604800000` | Refresh token TTL (ms, default 7 days) |
| `FRONTEND_URL` | no | `http://localhost:5173` | Public URL of the frontend; used to build public feedback links and QR codes |
| `CORS_ALLOWED_ORIGINS` | no | `http://localhost:5173,http://127.0.0.1:5173` | Comma-separated allowed origins |
| `SUPER_ADMIN_EMAIL` / `SUPER_ADMIN_PASSWORD` / `SUPER_ADMIN_NAME` | no | – | First Super Admin, created on startup if the email does not exist |
| `SERVER_PORT` | no | `8080` | HTTP port |
| `PUBLIC_RATE_LIMIT_PER_MINUTE` | no | `30` | Per-IP limit for public feedback endpoints |

## 3. Run

```bash
mvn clean spring-boot:run
```

On first start Flyway applies `V1`–`V3` migrations and the Super Admin from env is created.

- API base URL: `http://localhost:8080/api`
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`

## 4. Tests

```bash
mvn test
```

Tests use an in-memory H2 database in PostgreSQL mode (`src/test/resources/application-test.yml`)
with the real Flyway migrations and no external services.

- Unit tests: question/answer validators, QR service, PDF report, admin service
- Integration tests (MockMvc, full security chain): Super Admin flows, full feedback flow
  (form → questions → publish → public submit → responses → analytics → PDF/QR), cross-college
  isolation, refresh token rotation/reuse detection, logout blacklist, rate limit and malformed input

## API conventions

- Every JSON response uses the envelope:

```json
{
  "success": true,
  "message": "Human readable message",
  "data": {},
  "timestamp": "2026-12-27T10:15:30.123"
}
```

- Errors keep the same envelope with `"success": false`, `"data": null` (or field errors map) and a
  fitting HTTP status: `400` validation/business rule, `401` unauthenticated/expired/revoked token,
  `403` wrong role or inactive account/college, `404` not found (also used for other colleges' data),
  `409` conflict (duplicate email/code), `429` rate limit.
- Authenticated endpoints need `Authorization: Bearer <accessToken>`.
- Paged endpoints return `data` with 0-based `content`, `page`, `size`, `totalElements`, `totalPages`, `first`, `last`
  (default `page=0`, `size=20`, maximum size 100).
- Roles: `SUPER_ADMIN`, `COLLEGE_ADMIN`, `PUBLIC_USER` (public endpoints need no token).

### Error example

```json
{
  "success": false,
  "message": "Validation failed",
  "data": { "email": "Email must be valid" },
  "timestamp": "2026-12-27T10:15:30.123"
}
```

## Endpoints

### Auth (`/api/auth`)

| Method | Path | Access | Description |
| --- | --- | --- | --- |
| POST | `/login` | public | Login with email + password → tokens + user |
| POST | `/refresh` | public | Rotate refresh token → new token pair (reuse revokes all sessions) |
| POST | `/logout` | authenticated | Revoke current access token and the user's refresh tokens |
| GET | `/me` | authenticated | Current user profile |
| POST | `/change-password` | authenticated | Change own password (revokes refresh tokens) |

```json
// POST /api/auth/login
{ "email": "superadmin@example.com", "password": "ChangeMe@12345" }
```

```json
{
  "success": true,
  "message": "Login successful",
  "data": {
    "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
    "refreshToken": "eyJhbGciOiJIUzI1NiJ9...",
    "tokenType": "Bearer",
    "expiresIn": 900000,
    "user": {
      "id": "6f1c...",
      "fullName": "Platform Super Admin",
      "email": "superadmin@example.com",
      "phone": null,
      "role": "SUPER_ADMIN",
      "status": "ACTIVE",
      "collegeId": null,
      "collegeName": null,
      "collegeCode": null,
      "collegeStatus": null,
      "lastLoginAt": "2026-12-27T10:15:30",
      "createdAt": "2026-12-27T09:00:00"
    }
  },
  "timestamp": "2026-12-27T10:15:30.123"
}
```

```json
// POST /api/auth/refresh
{ "refreshToken": "<refreshToken>" }
// POST /api/auth/change-password
{ "currentPassword": "OldPassword@123", "newPassword": "NewPassword@123" }
```

### Super Admin – Colleges (`/api/superadmin/colleges`, role `SUPER_ADMIN`)

| Method | Path | Description |
| --- | --- | --- |
| POST | `` | Create college (`name`, `code`, `email` required; optional `phone`, `address`, `city`, `state`, `country`, `website`, `logoUrl`) |
| GET | `?page=0&size=10&search=&status=` | List colleges (paged) |
| GET | `/{id}` | College details |
| PUT | `/{id}` | Update college (`name`, `email`, optional contact fields; `code` is immutable) |
| PATCH | `/{id}/status` | `{ "status": "ACTIVE" \| "INACTIVE" }` |
| DELETE | `/{id}` | Soft-delete / deactivate college |

```json
// POST /api/superadmin/colleges
{
  "name": "ABC Engineering College",
  "code": "ABC-ENG",
  "email": "info@abceng.edu",
  "phone": "+91-9876543210",
  "address": "MG Road",
  "city": "Pune",
  "state": "Maharashtra",
  "country": "India",
  "website": "https://abceng.edu",
  "logoUrl": "https://abceng.edu/logo.png"
}
```

### Super Admin – College Admins (`/api/superadmin/admins`, role `SUPER_ADMIN`)

| Method | Path | Description |
| --- | --- | --- |
| POST | `` | Create admin (`collegeId`, `fullName`, `email`; optional `password`, `phone`, `status`). If `password` is omitted a `temporaryPassword` is generated and returned once |
| GET | `?page=0&size=10&search=&collegeId=&status=` | List admins (paged) |
| PUT | `/{id}` | Update admin (`fullName`, `email`, optional `phone`, `collegeId`) |
| PATCH | `/{id}/status` | `{ "status": "ACTIVE" \| "INACTIVE" }` |
| POST | `/{id}/reset-password` | `{}` → generated password returned once in `temporaryPassword`; `{ "newPassword": "..." }` → explicit password |

```json
// POST /api/superadmin/admins
{
  "collegeId": "2f7e...",
  "fullName": "Priya Sharma",
  "email": "priya.sharma@abceng.edu",
  "phone": "+91-9123456780",
  "status": "ACTIVE"
}
```

```json
{
  "success": true,
  "message": "Administrator created successfully",
  "data": {
    "id": "91ad...",
    "fullName": "Priya Sharma",
    "email": "priya.sharma@abceng.edu",
    "phone": "+91-9123456780",
    "role": "COLLEGE_ADMIN",
    "status": "ACTIVE",
    "collegeId": "2f7e...",
    "collegeName": "ABC Engineering College",
    "collegeCode": "ABC-ENG",
    "lastLoginAt": null,
    "createdAt": "2026-12-27T10:20:00",
    "temporaryPassword": "Xy7#kLm2Qp9a"
  },
  "timestamp": "2026-12-27T10:20:00.123"
}
```

### Super Admin – Dashboard & Activity Logs

| Method | Path | Description |
| --- | --- | --- |
| GET | `/api/superadmin/dashboard` | Totals of colleges, admins, forms, responses and recent activity |
| GET | `/api/superadmin/activity-logs?page=&size=&action=&collegeId=&userId=` | Paged activity logs |

### College Admin – Dashboard (`/api/admin`, role `COLLEGE_ADMIN`)

| Method | Path | Description |
| --- | --- | --- |
| GET | `/api/admin/dashboard` | College stats: forms, published/draft, responses, recent responses |

### College Admin – Feedback Forms (`/api/admin/feedback-forms`)

| Method | Path | Description |
| --- | --- | --- |
| POST | `` | Create form (`title`; optional `description`, `allowAnonymous`, `successMessage`) |
| GET | `?page=0&size=10&search=&status=` | List forms (paged) |
| GET | `/{id}` | Form details with questions |
| PUT | `/{id}` | Update form (same fields as create; omitted `successMessage` resets to default `"Thank you for your feedback!"`) |
| DELETE | `/{id}` | Delete form together with its questions, options and submitted responses (cascading) |
| PATCH | `/{id}/publish` | `{ "published": true }` → publish, `{ "published": false }` → close. Publish requires at least 1 question |
| PATCH | `/{id}/status` | `{ "status": "DRAFT" \| "PUBLISHED" \| "CLOSED" }` |
| GET | `/{id}/public-link` | Public URL, token, QR URL and download URL, `publiclyAccessible` |
| GET | `/{id}/qr?size=320` | QR code PNG (Bearer auth required) |
| GET | `/{id}/qr/download?size=320` | QR code PNG as attachment (`feedback-qr-{id}.png`) |

```json
// POST /api/admin/feedback-forms
{
  "title": "Semester Feedback 2026",
  "description": "Help us improve the college experience.",
  "allowAnonymous": true,
  "successMessage": "Thanks for your feedback!"
}
```

```json
// PATCH /api/admin/feedback-forms/{id}/publish
{ "published": true }
```

```json
// GET /api/admin/feedback-forms/{id}/public-link
{
  "success": true,
  "message": "Public link fetched successfully",
  "data": {
    "formId": "5b3c...",
    "formTitle": "Semester Feedback 2026",
    "status": "PUBLISHED",
    "publicToken": "kQ8x...",
    "publicUrl": "http://localhost:5173/feedback/kQ8x...",
    "qrCodeUrl": "http://localhost:8080/api/admin/feedback-forms/5b3c.../qr",
    "qrDownloadUrl": "http://localhost:8080/api/admin/feedback-forms/5b3c.../qr/download",
    "publiclyAccessible": true
  },
  "timestamp": "2026-12-27T10:25:00.123"
}
```

### College Admin – Questions (`/api/admin`)

| Method | Path | Description |
| --- | --- | --- |
| POST | `/feedback-forms/{formId}/questions` | Add question |
| GET | `/feedback-forms/{formId}/questions` | List questions in display order |
| PUT | `/questions/{questionId}` | Update question |
| DELETE | `/questions/{questionId}` | Delete question |

Question `displayOrder` is 0-based; when omitted on add the question is appended at the end.
Question types and their rules:

| `questionType` | Extra fields | Defaults |
| --- | --- | --- |
| `SHORT_TEXT`, `LONG_TEXT` | optional `minLength`, `maxLength`, `validationPattern` (regex) | max 255 (short) / 5000 (long), min 0 |
| `MULTIPLE_CHOICE`, `DROPDOWN` | `options` (at least 2, unique text) | – |
| `CHECKBOX` | `options`, optional `minSelections`, `maxSelections` | min 1 if required, max = option count |
| `STAR_RATING` | optional `minValue`, `maxValue` | 1..5 (max 10) |
| `NUMBER_RATING` | optional `minValue`, `maxValue` | 0..10 (span max 1000) |
| `YES_NO`, `EMAIL`, `DATE` | none | – |

All option-based types must send `options` as `[{ "optionText": "..." }]`; non-option types must
not send options. `required` defaults to `true`.

```json
// POST /api/admin/feedback-forms/{formId}/questions
{
  "questionText": "How satisfied are you with the library?",
  "helpText": "1 = very poor, 5 = excellent",
  "questionType": "STAR_RATING",
  "required": true,
  "minValue": 1,
  "maxValue": 5
}
```

```json
{
  "questionText": "Which facilities do you use?",
  "questionType": "CHECKBOX",
  "required": true,
  "minSelections": 1,
  "maxSelections": 3,
  "options": [
    { "optionText": "Library" },
    { "optionText": "Sports" },
    { "optionText": "Cafeteria" }
  ]
}
```

```json
{
  "questionText": "Any suggestions for improvement?",
  "questionType": "LONG_TEXT",
  "required": false,
  "maxLength": 1000
}
```

### Public feedback (`/api/public/feedback`, no auth, rate limited)

| Method | Path | Description |
| --- | --- | --- |
| GET | `/{publicToken}` | Published form for a college in ACTIVE status. Closed form → `400`; draft, unknown token or inactive college → `404` |
| POST | `/{publicToken}/submit` | Submit feedback |

Submit rules: form must be `PUBLISHED` and college `ACTIVE`; every required question must be
answered; unknown or duplicate question ids are rejected; answers must match the question type:

- `SHORT_TEXT`, `LONG_TEXT`, `EMAIL`, `DATE` (`YYYY-MM-DD`), `YES_NO` (`"Yes"` / `"No"`) → `answerText`
- `STAR_RATING`, `NUMBER_RATING` → `numericValue`
- `MULTIPLE_CHOICE`, `DROPDOWN` → `selectedOptionIds` with exactly one id
- `CHECKBOX` → `selectedOptionIds` with between `minSelections` and `maxSelections` ids

Respondent name/email are ignored when `allowAnonymous` is true. `website` is a honeypot: if it is
non-empty the request gets a normal success response but nothing is stored.

```json
// POST /api/public/feedback/{publicToken}/submit
{
  "respondentName": "Rahul Verma",
  "respondentEmail": "rahul@example.com",
  "website": "",
  "answers": [
    { "questionId": "a1...", "numericValue": 5 },
    { "questionId": "b2...", "selectedOptionIds": ["c3...", "c4..."] },
    { "questionId": "d5...", "answerText": "More study rooms." }
  ]
}
```

```json
{
  "success": true,
  "message": "Thank you for your feedback!",
  "data": {
    "responseId": "e6...",
    "message": "Thank you for your feedback!",
    "submittedAt": "2026-12-27T10:30:00"
  },
  "timestamp": "2026-12-27T10:30:00.123"
}
```

### College Admin – Responses (`/api/admin`)

| Method | Path | Description |
| --- | --- | --- |
| GET | `/feedback-responses?page=0&size=20&formId=&search=&minRating=&maxRating=&from=&to=` | Paged responses of the admin's college (`from`/`to` are ISO dates `YYYY-MM-DD`; `minRating`/`maxRating` are numbers 0..5 on the normalized rating) |
| GET | `/feedback-responses/{responseId}` | Response detail with question-wise answers |
| GET | `/feedback-forms/{formId}/responses?page=0&size=20&search=&minRating=&maxRating=&from=&to=` | Paged responses of one form |

```json
// GET /api/admin/feedback-responses (list items do not include `answers`)
{
  "success": true,
  "message": "Responses fetched successfully",
  "data": {
    "content": [
      {
        "id": "e6...",
        "formId": "5b3c...",
        "formTitle": "Semester Feedback 2026",
        "collegeId": "2f7e...",
        "respondentName": "Rahul Verma",
        "respondentEmail": "rahul@example.com",
        "anonymous": false,
        "averageRating": 5.0,
        "submittedAt": "2026-12-27T10:30:00"
      }
    ],
    "page": 0,
    "size": 20,
    "totalElements": 1,
    "totalPages": 1,
    "first": true,
    "last": true
  },
  "timestamp": "2026-12-27T10:35:00.123"
}
```

```json
// GET /api/admin/feedback-responses/{responseId} (`data` is the response object with `answers`)
{
  "id": "e6...",
  "formId": "5b3c...",
  "formTitle": "Semester Feedback 2026",
  "collegeId": "2f7e...",
  "respondentName": "Rahul Verma",
  "respondentEmail": "rahul@example.com",
  "anonymous": false,
  "averageRating": 4.5,
  "submittedAt": "2026-12-27T10:30:00",
  "answers": [
    {
      "questionId": "a1...",
      "questionText": "How satisfied are you with the library?",
      "questionType": "STAR_RATING",
      "answerText": null,
      "numericValue": 5.0,
      "ratingValue": 5.0,
      "selectedOptionIds": []
    },
    {
      "questionId": "b2...",
      "questionText": "Which facilities do you use?",
      "questionType": "CHECKBOX",
      "answerText": null,
      "numericValue": null,
      "ratingValue": null,
      "selectedOptionIds": ["c3...", "c4..."]
    },
    {
      "questionId": "d5...",
      "questionText": "Any suggestions for improvement?",
      "questionType": "LONG_TEXT",
      "answerText": "More study rooms.",
      "numericValue": null,
      "ratingValue": null,
      "selectedOptionIds": []
    }
  ]
}
```

`ratingValue` is the answer's rating normalized to 0..5 (used for the response's `averageRating`),
`numericValue` is the raw number for rating questions.

### College Admin – Analytics (`/api/admin`)

| Method | Path | Description |
| --- | --- | --- |
| GET | `/dashboard` | College dashboard summary (totals, average rating, monthly trend, rating distribution) |
| GET | `/analytics/dashboard` | Same analytics data as `/dashboard` |
| GET | `/analytics/feedback-summary?formId=` | Feedback summary for the whole college or one form |
| GET | `/analytics/form-performance` | Per-form performance (responses, average rating, last response) |

### College Admin – Reports (`/api/admin/reports`)

| Method | Path | Description |
| --- | --- | --- |
| GET | `/feedback/{formId}/pdf` | PDF report for one form (`application/pdf`, attachment) |
| GET | `/responses/pdf?formId=&from=&to=` | PDF report for responses of the college, optionally filtered by form and ISO date range |

Both PDF endpoints require Bearer auth and return `Content-Disposition: attachment; filename=...`;
the report contains college name/logo, metadata, summary statistics, rating distribution, all
responses with question-wise answers and "Page X of Y" footer.

## Frontend integration (React)

The bundled frontend in `../FE` already talks to this API. Key points:

1. Set `FRONTEND_URL` to the URL where the frontend runs (default `http://localhost:5173`). The
   public link and QR code are `FRONTEND_URL + /feedback/{publicToken}`.
2. Add the frontend origin to `CORS_ALLOWED_ORIGINS` (comma-separated) for production.
3. The frontend calls the API under `/api`. In dev, Vite proxies `/api` to `http://localhost:8080`;
   in production either serve both behind the same origin (reverse proxy `/api` → backend) or set
   `VITE_API_BASE_URL` in the frontend build.
4. Send `Authorization: Bearer <accessToken>` on protected calls and read the `data` field of the
   envelope. On `401`, call `POST /api/auth/refresh` once with `{ "refreshToken": "..." }` and retry.
5. Public feedback page route: `/feedback/:token` → `GET /api/public/feedback/{token}` and
   `POST /api/public/feedback/{token}/submit`.
6. QR images (`GET .../qr`) and PDFs need the Bearer header, so fetch them with `fetch()` as a
   blob instead of using them directly in `<img src>`.

## Production notes

- Set `spring.jpa.hibernate.ddl-auto` stays `none`; schema changes go through new Flyway migrations.
- Run behind HTTPS; tokens are stored in `localStorage` by the frontend.
- Keep `JWT_SECRET`, DB credentials and Super Admin bootstrap variables in environment variables or
  `.env` — never commit `.env`.
- Set `server.forward-headers-strategy` (already `framework`) when running behind a reverse proxy.
