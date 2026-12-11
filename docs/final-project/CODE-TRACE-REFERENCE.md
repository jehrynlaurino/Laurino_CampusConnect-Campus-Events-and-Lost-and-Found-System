# Follow one FOUND report through CampusConnect

Implementation reference: release `9fa5a69`. Starting at `/reports/new` produces **two independent POST requests**. The first can succeed even when the second fails. Use VS Code Quick Open (⌘P) with each path and line. In the table, `J/` means `backend/src/main/java/com/campusconnect/` and `F/` means `frontend/src/`.

| Layer | File and line | Method or component | Responsibility and recording cue |
|---|---|---|---|
| Route | F/App.jsx:31 | ProtectedRoute / RecordForm | Any signed-in role can open the report form. An API request still needs server authorization. |
| Form | F/campus/RecordForm.jsx:14 | save | Read the fields, convert Philippine input time to an offset timestamp, reject a future incident, convert the optional pin to numbers. POST the JSON and navigate using the returned ID. |
| HTTP | F/api.js:22 and :32 | refreshCsrf / api | Session cookie authenticates. The CSRF header accompanies writes. JSON is encoded here. FormData keeps the browser-generated multipart boundary. |
| Security | J/config/SecurityConfig.java:69 | securityFilterChain | Permits public GET discovery, requires session authentication for these writes. Form login uses the email and BCrypt-backed account. |
| Identity | J/config/DatabaseAccountFilter.java:34 and J/campus/CampusData.java:24 | doFilterInternal / user | Recheck active status, role and credential version. Derive the author from Authentication. |
| Input DTO | J/campus/Reports.java:21 | Reports.Form | LOST/FOUND, title, description, category, location, incidentAt and optional latitude/longitude. Bean validation applies to the request body. |
| Rules | J/campus/Reports.java:26 and J/campus/CampusMap.java:41 | fields / validate | Normalize text, check category and require an in-bounds pair when coordinates are supplied. A written location is required. |
| First commit | J/campus/Reports.java:74 and J/campus/CampusData.java:49 | create / insert | Transactional JDBC inserts the report and obtains its generated ID. Browser receives 201 and an object with id. |
| Detail and file selection | F/campus/RecordDetail.jsx:8, :14 and :33 | PhotoEditor / upload / RecordDetail | Owner chooses a file on the saved detail. The preview uses a local object URL. Upload appends file to FormData and POSTs it separately. |
| Ownership and lock | J/campus/Photos.java:36 and J/campus/Reports.java:35 | upload / lock / editable | Lock the parent row, require its owner, visible status and OPEN state. This path uses transactional controllers and CampusData directly. |
| File validation | J/campus/Photos.java:21 and :39 | inspect / upload | At most three images, nonempty file ≤5 MiB, actual JPG/PNG/WebP decoding and ≤24 million pixels. |
| Compensation | J/campus/Photos.java:44 and J/campus/PhotoCleanup.java:18 | configured / reserve | Missing credentials return 503 here. For configured storage, reserve a unique cleanup ID in a separate committed transaction before contacting the provider. |
| Signed client | J/campus/CloudImages.java:24, :51 and :89 | constructor / send / upload | Select timeouts, sign parameters, POST multipart through RestClient. Verify matching public ID and a valid HTTPS delivery URL. |
| Second commit | J/campus/Photos.java:48 | upload | Insert report_id, public_id and secure_url, release the cleanup reservation and return 200 with id and secure_url. The response is a map. |
| Redisplay | J/campus/Reports.java:63 and F/campus/RecordDetail.jsx:65 | detail / RecordDetail | GET the report again. Only image id and secure_url go into the detail image list. The browser loads the returned delivery URL. |
| Removal | J/campus/Photos.java:53 and J/campus/PhotoCleanup.java:25 | remove / retry | Remove the selected metadata and queue destruction. The worker claims due unreferenced assets and calls destroy. |
| Safe errors | J/common/ApiErrorHandler.java:28 and F/api.js:50 | handle / api | A controlled HTTP error reaches the photo editor and leaves the selected file available for retry. |

## Actual architecture

```mermaid
flowchart LR
  U[Member / organizer / admin / visitor] --> R[React and React Router]
  R -->|same-origin HTTP JSON or multipart via Vite| S[Spring Security and Spring MVC]
  S --> A[AuthController, AdminController, DashboardController]
  A --> D[Account and recovery services / JPA repositories]
  D -->|JDBC| PG[(PostgreSQL)]
  S --> E[Events, Reports and Photos]
  E --> C[CampusData / named-parameter JDBC]
  C --> PG
  S --> M[CampusMap configuration and bounds]
  R -->|HTTPS Maps JS and marker libraries| G[Google Maps Platform]
  E --> I[CloudImages / RestClient]
  I -->|signed HTTPS upload| CL[Cloudinary]
  K[PhotoCleanup worker] -->|signed destroy via CloudImages| CL
  K --> PG
  R -->|HTTPS image delivery| CL
  D -->|JavaMailSender over SMTP| MP[Mailpit on demo Mac]
  U -->|local inbox HTTP| MP
```

Vite proxies /api to port 8080. Production uses HTTPS and a secure session cookie. Account persistence uses UserRepository and PasswordResetTokenRepository. AuthDtos, UserResponse and the administrator role/status request records define the account boundary. AccountService, PasswordResetService, PasswordResetRateLimiter, SessionInvalidationService and PasswordResetEmailService handle account changes and recovery. Events.Form, Events.Decision and Reports.Form are the campus write DTOs. CampusData returns JDBC projections/maps. HealthController serves the local health probe.

## Two-request sequence

```mermaid
sequenceDiagram
  actor U as Member
  participant R as React
  participant S as Spring Security
  participant A as Reports / Photos
  participant D as PostgreSQL
  participant I as CloudImages
  participant C as Cloudinary
  U->>R: Save written report
  R->>S: POST /api/reports (JSON, session, CSRF)
  S->>A: Authenticated actor and validated Form
  A->>D: Insert report with server-derived owner
  A-->>R: 201 with report ID
  U->>R: Select file and click Upload photo
  R->>S: POST /api/reports/{id}/images (multipart file)
  S->>A: Authenticated actor
  A->>D: Lock parent, check ownership/state/count
  A->>A: Decode and validate file
  alt Provider disabled in recording
    A-->>R: 503, report persists, selection retained
  else Provider configured and authorized
    A->>D: Reserve cleanup ID in separate transaction
    A->>I: Upload with generated public ID
    I->>C: Signed HTTPS multipart POST
    alt Successful provider result
      C-->>I: public_id and secure_url
      I-->>A: Validated URL
      A->>D: Insert image metadata and release reservation
      A-->>R: 200 with image ID and secure_url
      R->>A: GET report detail
      R->>C: GET delivery URL for display
    else Provider error or timeout
      A-->>R: Controlled error and retry action
      Note over A,D: No broken image row; cleanup reservation survives rollback
    end
  end
```

## Integration contracts

| | Google Maps | Cloudinary | Password recovery email |
|---|---|---|---|
| Why | Select and reopen an interactive campus point alongside a written location. | Keep photographs outside the relational database, with signed writes and HTTPS delivery. | Deliver a one-time link outside the sign-in session. Mailpit makes local receipt observable. |
| App entry | GET /api/campus/map → bounds (south/north/west/east), center (lat/lng), key, mapId. Record writes store latitude and longitude. | POST /api/reports/{id}/images, multipart field file. DELETE /api/reports/{id}/images/{imageId} queues removal. | POST /api/auth/forgot-password with email → generic message. POST /api/auth/reset-password with token, newPassword, confirmNewPassword → success message or controlled validation error. |
| Outbound | Browser GET https://maps.googleapis.com/maps/api/js with key, loading=async, callback and v=weekly. importLibrary('maps') and importLibrary('marker') resolve Map and AdvancedMarkerElement. Click listener reads lat/lng. | Spring POST https://api.cloudinary.com/v1_1/{cloud}/image/upload or /destroy. Signed fields include timestamp and public_id, plus overwrite=false for upload or invalidate=true for destroy. Add api_key and SHA-256 signature; upload adds file bytes. Destroy accepts result ok or not found. | PasswordResetEmailService.send builds SimpleMailMessage (From, To, Subject, text link) and calls JavaMailSender.send. SMTP acknowledgment or MailException. Demo transport 127.0.0.1:1025, Mailpit inbox HTTP :8025. |
| Settings | GOOGLE_MAPS_API_KEY, GOOGLE_MAP_ID, CAMPUS_SOUTH/NORTH/WEST/EAST. Browser key is visible. Restrict by referrer and Maps JavaScript API. | CLOUDINARY_CLOUD_NAME, CLOUDINARY_API_KEY, CLOUDINARY_API_SECRET stay on backend. CLOUDINARY_CONNECT_TIMEOUT_MS / CLOUDINARY_READ_TIMEOUT_MS default 3000 / 7000. | MAIL_HOST, MAIL_PORT, MAIL_USERNAME, MAIL_PASSWORD, MAIL_SMTP_AUTH, MAIL_SMTP_STARTTLS, MAIL_FROM, FRONTEND_URL. MAIL_CONNECT_TIMEOUT_MS / MAIL_READ_TIMEOUT_MS / MAIL_WRITE_TIMEOUT_MS default 3000 / 7000 / 7000. |
| Failure | SDK owns connect/read timings. Application sets one 12-second deadline over script plus libraries. Written location and saved coordinates remain visible. | Missing config, network, rate limit or provider outage → 503. Socket timeout → 504. Other provider HTTP or malformed success → 502. No automatic upload retry. | On delivery failure the token transaction rolls back. The previous usable token survives. Generic reply protects account privacy. Delivered tokens expire after 15 minutes and are single use. |
| Open in VS Code | F/campus/mapLoader.js:5, :20, :28; F/campus/CampusMap.jsx:23; J/campus/CampusMap.java:27, :35. | J/campus/CloudImages.java:24, :51, :65, :89, :95; J/campus/PhotoCleanup.java:24. | J/auth/AuthController.java:52, :64; J/auth/PasswordResetService.java:42, :58; J/auth/PasswordResetEmailService.java:25; backend/src/main/resources/application.yml under spring.mail. |

## Show persisted evidence without opening a provider

From the repo root on the prepared Mac, start the local read-only session below. Replace the value after **rid** with the numeric ID seen in the 201 response for your recording.

```sh
"$(brew --prefix postgresql@16)/bin/psql" -X -h "$PWD/.campusconnect-local/socket" -U campus_local_admin -d campusconnect
```

```sql
BEGIN READ ONLY;
\set rid 3
SELECT id, type, title, location, status, latitude, longitude
FROM lost_found_report WHERE id = :rid;
SELECT id, report_id, length(public_id) > 0 AS has_provider_id,
       secure_url LIKE 'https://%' AS https_delivery
FROM report_image WHERE report_id = :rid;
SELECT count(*) AS earlier_cloudinary_references FROM report_image
WHERE secure_url LIKE 'https://res.cloudinary.com/%' AND length(public_id) > 0;
COMMIT;
\q
```

On December 11 the prepared FOUND report had zero image rows after the controlled failure. The database contained one earlier Cloudinary reference. The aggregate proves stored metadata only. For an approved successful upload, the second query should return the new image row for the same report ID. No query needs user emails, password hashes, reset tokens or API secrets.
