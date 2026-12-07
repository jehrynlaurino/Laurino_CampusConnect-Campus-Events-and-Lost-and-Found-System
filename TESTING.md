# CampusConnect verification

## Hardening run · December 7, 2026 · macOS

The original baseline was 15 passing backend tests and a successful build of 55 React modules. The hardening run used JDK 21, the official Maven 3.9.11 wrapper, H2 in PostgreSQL mode for backend tests, and separate disposable PostgreSQL 16 and Mailpit services for Chrome. No Maps or Cloudinary credentials were loaded by the harness. The presentation database and accounts were outside the test run.

| Suite | Executed checks | Result |
| --- | --- | --- |
| AuthenticationIntegrationTest | Registration, hashing, duplicate emails, login/logout, privilege grants, deactivation, profile ownership, current password, expiry, replacement, rate limiting and single-use tokens | 12 passed |
| CoreWorkflowTest | Organizer draft (201), invalid title and dates (400), signed-out list (401), member and foreign organizer (403), registration, duplicate and full-event conflicts (409), last-seat race, report creation, invalid report type/category, foreign edit, invalid pins and files, upload timeout (504) | 16 passed |
| ApiPolicyTest / AdminPagingTest | JSON validation and filter errors, CSRF, allowed and rejected origins, stable pages and revocation across account reactivation | 2 + 1 passed |
| CampusBoundaryTest | Alternate runtime bounds, inclusive edges, absent and partial pairs, nonfinite coordinates and invalid rectangles | 3 passed |
| PhotoWorkflowTest | Decode and limit photos, metadata and queued deletion, transaction rollback, malformed data | 3 passed |
| CloudTransportTest | Loopback HTTP returned 401, 429, 503, a slow reply, an invalid success response and an already-deleted asset | 6 passed |
| MailFailureTest | Loopback SMTP stalled before the greeting. Known and unknown addresses received the same reply and the prior token survived | 1 passed |
| Backend total | `cd backend && ./mvnw test` | **44 passed, 0 failures, 0 errors, 0 skipped** |
| Frontend | `node --test test/mapLoader.test.js` and `npm run build` from frontend | 1 passed, 0 failed. Vite compiled 56 modules. |
| Browser | Real Chrome → Vite → Spring → disposable PostgreSQL. Registration, dashboards, profile, local Mailpit reset, change password, logout, events, reports, moderation, filters, image rejection/retry, mobile layout and restart persistence | Passed. Two concurrent requests for one place returned 200 and 409. |
| Dependency review | `npm audit` using the frontend lockfile | 0 advisories reported by npm at the time of review. |

**Additional coverage measurement.** From `backend`, run `./mvnw org.jacoco:jacoco-maven-plugin:0.8.13:prepare-agent test org.jacoco:jacoco-maven-plugin:0.8.13:report`. JaCoCo recorded 528 of 665 executable backend source lines (79.4%) across the combined JUnit suite. This includes Spring integration tests. The NFR-012 target specifically names business-service *unit* coverage. This aggregate is a different measure.

**New findings from this review.** Previously, non-email database conflicts could report a duplicate email, the backend accepted unlisted categories, the admin list returned every account, reactivation could revive a stale session, and a failed reset email could distinguish known accounts. A stalled Maps library could outlast the script deadline and a Cloudinary read timeout lost its failure category. The work branches address each finding. Only OBS-01 and OBS-02 came from the Increment 3 report.

**Evidence limits.** In December, Chrome exercised written-location fallback after a locally blocked Maps load, and photo selection/retry with storage unconfigured. The Java transport and SMTP timeout tests used loopback servers. Successful photo storage/cleanup contracts used a substituted adapter. Fresh live marker rendering, CDN image display and provider-side deletion were outside this run. November student observations and independent local record checks are listed under Live provider acceptance. Official campus bounds and instructor approval of the restricted browser key remain pending. Claims and related suggestions remain deferred.

## Mac run · November 27, 2026 (Philippine time)

| Check | Observed result |
| --- | --- |
| Spring Boot on JDK 21.0.10 and Maven 3.9.16 | 15 tests, 0 failures, 0 errors, 0 skipped. Twelve account-security tests use H2 in PostgreSQL compatibility mode. Three photo tests use H2 and a substituted Cloudinary adapter. |
| Production React build | Node 26.5.0, npm 11.17.0, Vite 6.4.6. Clean lockfile install succeeded. The final build transformed 55 modules. |
| Chrome 158 on Apple silicon | Passed against the built React application, Spring Boot, disposable PostgreSQL 16.16 and Mailpit 1.34.0. Five browser contexts represented an administrator, an organizer, two competing members and a visitor. |
| Persistence and recovery | Mailpit received a reset email. The emailed link reset the password. A subsequent password change worked. After restarting Spring Boot, the new password, updated profile, report and event coordinates, and cancelled event survived. The startup SQL reconciled a legacy active registration on the cancelled event. |
| Local presentation stack | Vite proxied the Spring Boot health response on port 5173. PostgreSQL and Mailpit ran natively on loopback. The separate demo database has working accounts for all three roles. |
| External services | Jehryn reported that both live acceptance workflows passed on the configured Mac. A subsequent read-only check matched a public report and its image to PostgreSQL. The isolated Chrome suite runs with provider credentials disabled to exercise outages. |

## Reproduce the Mac checks

Run from the repository root. Use the JDK selection from the [Mac startup guide](README.md#continue-on-macos). The test run starts and stops its own services and uses random passwords and loopback ports. It can run alongside the instructor demo. The harness does not load the private `.env`.

```sh
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
export PATH="$JAVA_HOME/bin:$PATH"
brew install postgresql@16 mailpit
(cd backend && ./mvnw test)
npm ci --prefix frontend
npm run build --prefix frontend
python3 -m venv "${TMPDIR:-/tmp}/campusconnect-qa"
"${TMPDIR:-/tmp}/campusconnect-qa/bin/python" -m pip install playwright
"${TMPDIR:-/tmp}/campusconnect-qa/bin/python" scripts/verify_increment3.py
```

Install Chrome in Applications or set `PREVIEW_CHROME` to a Chromium-family executable. With Playwright’s own Chromium installed, the harness uses it if no executable was selected. `PREVIEW_PG_BIN` can point to a PostgreSQL 16 bin directory. The browser run uses the classpath emitted by Maven Surefire and serves `frontend/dist`. Rerun both preceding builds after changing application code.

Screenshots and local diagnostics go to the temporary directory printed at startup. To retain screenshots elsewhere, set `PREVIEW_EVIDENCE` to a fresh directory. The harness shuts down its database and deletes its data directory. Keep raw diagnostics local. The selected [Mac screenshots](docs/increment3-mac-screenshots) and [Windows screenshots](docs/increment3-screenshots) are stored separately.

### Windows reproduction

From `backend` run `.\mvnw.cmd test`. From the root run `npm ci --prefix frontend` and `npm run build --prefix frontend`. Then, in PowerShell with Python 3, JDK 21, PostgreSQL 16 binaries and Chrome installed:

```powershell
$env:PREVIEW_PG_BIN = 'C:\Program Files\PostgreSQL\16\bin'
$env:PREVIEW_CHROME = 'C:\Program Files\Google\Chrome\Application\chrome.exe'
py -m venv "$env:TEMP\campusconnect-qa"
& "$env:TEMP\campusconnect-qa\Scripts\python.exe" -m pip install playwright aiosmtpd
& "$env:TEMP\campusconnect-qa\Scripts\python.exe" scripts/verify_increment3.py
```

Set `JAVA_HOME` to the JDK 21 installation or ensure its `java` is on PATH. Windows uses the same workflow assertions, Windows executable suffixes and subprocess flags. Mailpit is preferred when on PATH. The original in-process SMTP receiver remains available through aiosmtpd. The revised harness was executed on macOS only.

## Approved SRS acceptance record

The requirements are in sections 3.2–3.6 and the acceptance scenarios in section 8 of the [approved SRS](docs/IT342_G01_Laurino_Jehryn_ProjectName_SRS.pdf). The rows record what the Mac checks actually exercised.

| ID | Result and evidence |
| --- | --- |
| FR-006 | Organizer saved a draft with title, description, dates, venue and a one-place capacity. A second event allowed an empty capacity. A member’s create attempt was denied. |
| FR-007 | End equal to start and end before start both returned 400. |
| FR-008 | Organizer edited and cancelled their own event. Editing and cancelling a different owner’s event returned 403. An administrator edited and cancelled an organizer-owned event. |
| FR-009 | Visitor search and detail excluded the draft. The organizer published it, and the visitor found it. |
| FR-010 | Event detail showed organizer, description, Philippine dates/times, venue and registration availability. |
| FR-011 | Organizer saw one active registration on the capacity-one event. Withdrawal reduced the count to zero. |
| FR-012 | Two public records returned in ascending start order, including a published event whose start had passed. Draft, hidden and cancelled events were excluded. |
| FR-013 | Keyword, matching category and inclusive campus-date filters selected the event. A different keyword returned no matches. |
| FR-014 | The member could register, and a repeat registration returned 409. A started event rejected registration. |
| FR-015 | Two authenticated members requested the last place concurrently. One response was 200 and the other 409. The organizer count was one. |
| FR-016 | Before the start, the member cancelled and registered again. Withdrawal after the start returned 409. |
| FR-017 | The member’s registration list showed ACTIVE after registration and CANCELLED after event cancellation. The legacy-row reconciliation also restored the active count to zero at restart. |
| FR-018 | The browser saved a FOUND report, and a second member created a LOST report with the required fields. |
| FR-019 | Removing title, type, category, description, incident time or location rejected the request. Future incident time was also rejected. |
| FR-020 | Empty reports were saved. The photo contract test decoded JPEG, PNG and WebP, accepted three, and rejected a fourth. The browser/API rejected invalid content and an upload over 5 MiB. The decoder also limits images to 24 megapixels. The subsequent student-run live upload produced a persisted Cloudinary image reference. |
| FR-021 | An OPEN report owner saved an edit. Another owner was denied. Editing a resolved report was rejected. The administrator changed report status. |
| FR-022 | Keyword, type, category and OPEN/RESOLVED status filters returned matching reports. Hidden and closed reports disappeared from public search. |
| FR-023 | Detail showed the description, venue, incident date/time and current status. The adapter test verified saved image references. Jehryn reported viewing the uploaded image as a visitor. The signed-out API returned the same HTTPS URL stored in the demo database. |
| FR-024 | Both the owner and administrator resolved reports. A different member’s attempt returned 403. |
| FR-025 | An event and report accepted coordinate pairs entered in the form, saved and reopened with their location names. Missing locations and out-of-bounds pairs were rejected. Jehryn reported passing the live pin workflow. The saved demo report’s coordinates were inside the configured rectangle. |
| FR-026 | Google Maps and Advanced Marker code uses the saved position and the record’s title and location. Jehryn reported successful live map testing. The read-only recheck found the saved report coordinates. No event row was present in the presentation database at that time. |
| FR-027 | The adapter test verified the stored HTTPS URL and public ID, removal from the report, and queued provider deletion. Jehryn reported passing the live photo workflow. The read-only recheck found a Cloudinary public ID and HTTPS URL in the database, and the public detail returned the matching URL. |
| FR-028 | Chrome blocked the Maps script for a saved pin and still displayed the written location. With storage unconfigured, the upload showed a retry action, retried and left zero image records. |
| FR-031 | An administrator hid and restored the event, hid and closed the report, and changed visibility without reopening the closed report. Visitors lost access. A member’s moderation attempt was denied. |

Chrome also checked the list/create screens at 360, 768 and 1366 px, horizontal overflow and keyboard focus from title to category. The additional implemented requirements are FR-011, FR-016, FR-017, FR-024 and FR-028. Optional claims (FR-029, FR-030, FR-032) and related-report suggestions (FR-033) remain deferred.

### Increment 1 and 2 regression

The 12 authentication tests cover FR-001 through FR-005. They check registration and password hashing, duplicate rejection, login/logout, role boundaries, administrator promotion and deactivation, profile persistence and password changes. They also cover generic recovery responses, rate limits, token expiry/replacement/single use and invalidation of existing sessions. Chrome separately exercised account registration, all three dashboards, profile update, real SMTP reset delivery to Mailpit, sign-in with a changed password and logout. The earlier [Increment 2 report](docs/Increment-2-Completion-Report.pdf) retains its original evidence.

## Live provider acceptance

**November 27, 2026.** Jehryn tested the live Maps and Cloudinary workflows below and reported that both passed. The release recheck then repeated Maven (15 passed), the Vite build (55 modules) and Chrome against a disposable PostgreSQL database and Mailpit.

A separate, signed-out request through Vite returned the on-device report. The read-only check compared its latitude, longitude, written location and image references with PostgreSQL. One visible report had coordinates inside the configured rectangle and an image whose HTTPS Cloudinary URL matched the public response. Its database row also held the provider public ID. Spring Boot had loaded a Maps browser key, map ID and bounds. The presentation database had zero event rows and zero pending image-cleanup records at inspection time.

The live marker appearance, visitor image display and provider-side deletion are student-observed results. The release recheck inspected persisted state and the public API. It did not repeat an external map load or remove the student’s saved image. The example rectangle is the current demo configuration.

**To reproduce the live checks on an authorized account**

After the owner has configured the private values in the [provider setup guide](README.md#provider-configuration) and approved any potential charges, restart Spring Boot. Visit `http://localhost:5173` so the browser origin matches the website restriction.

1. As organizer, enter a venue, click an in-bounds point on the event map, save and publish. Open the public detail in a fresh browser and check the displayed marker, title/location and saved coordinates. Repeat on an OPEN report. Reopen each edit form and confirm the pin can be moved, saved and reopened.
2. As the report owner, select a real JPG, PNG or WebP within the documented limits. Choose **Upload photo**. Open the report as a visitor and reload it. Confirm that the image loads fully and matches the selected file. In PostgreSQL, inspect just the image metadata with `SELECT report_id, public_id, secure_url FROM report_image;`.
3. Remove the photo as the owner. Refresh the visitor’s report and verify the image and database row disappear. The cleanup worker runs every minute. Confirm deletion in the Cloudinary product environment after cleanup and check the matching cleanup row has cleared. Record only sanitized UI evidence.

## Earlier Windows evidence · November 26, 2026

At checkpoint `bbbbaa440190784a2185ee1503cd91533c125e1d`, Windows recorded 15 passing Maven tests, a successful React build and a Chrome run using PostgreSQL 16 and a local SMTP receiver. It covered the one-place race, report ownership, moderation, invalid/failed photo uploads, reset email, restart persistence and small screens. These original screenshots were retained for the completion report. Live Google Maps and Cloudinary success were outstanding at that checkpoint.

## Section 4 observations carried into hardening

- **OBS-01 (evidence).** The November acceptance and persisted-state checks above remain the live evidence. Hardening uses disposable databases and simulated providers. A fresh live event/report marker, CDN display and provider-side deletion have not been independently observed in this round.
- **OBS-02 (deployment).** The CIT-University boundary is pending confirmation. For development, keep the example rectangle. Both event and report create/edit operations use the backend's inclusive rectangle. An absent pair represents a written location only. A half pair or an out-of-bounds point returns HTTP 400. Change `CAMPUS_SOUTH`, `CAMPUS_NORTH`, `CAMPUS_WEST`, and `CAMPUS_EAST` in the private root `.env` and restart Spring Boot to update the rectangle without editing source. GET `/api/campus/map` supplies the same extent to the editor. `CampusBoundaryTest` loads a deliberately different rectangle and exercises the edges, partial pairs, nonfinite values and invalid configuration. Confirmation of the geographic extent remains open.
