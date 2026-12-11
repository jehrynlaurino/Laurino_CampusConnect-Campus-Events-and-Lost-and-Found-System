# CampusConnect recording desk

**Jehryn D. Laurino · G01 · IT342**

Final presentation deadline: **December 14, 2026 at 12:59 AM Philippine time** (shortly after midnight on Sunday night).

Start with the [pitch PDF](CampusConnect-Laurino-Jehryn-G01-PitchDeck.pdf). The [slide text and speaker notes](PITCH-DECK-CONTENT.md), [face-camera presentation](PRESENTATION-SCRIPT.md), [user demonstration](USER-DEMO-SCRIPT.md), [code demonstration](CODE-DEMO-SCRIPT.md) and [line-by-line reference and SQL](CODE-TRACE-REFERENCE.md) accompany it.

## Open the prepared Mac

Use **http://127.0.0.1:5173/login**. Local services were already running at rehearsal. Check first with `curl -fsS http://127.0.0.1:5173/api/health`. An UP response means you can go straight to the browser. Private logins for **Mika Solis** (member), **Ari Santos** (organizer) and **Sam Reyes** (administrator) are in `.campusconnect-local/final-presentation-accounts.json`. Open it off-camera. Credentials and the database are local to this Mac.

If the services have been stopped, use three Terminal tabs. Run each block separately; keep its terminal running. The second block deliberately uses process-only overrides for the offline recording. The normal credentialed startup remains documented in the project README.

**Tab 1 — PostgreSQL and Mailpit**
```sh
cd ~/CampusConnect
bash scripts/start-mac-services.sh
```

**Tab 2 — Spring Boot, with live providers disabled**
```sh
cd ~/CampusConnect
bash -c 'set -e; source scripts/load-env.sh; export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" SERVER_ADDRESS=127.0.0.1 SERVER_PORT=8080 FRONTEND_URL=http://127.0.0.1:5173 GOOGLE_MAPS_API_KEY= CLOUDINARY_API_KEY= CLOUDINARY_CLOUD_NAME= CLOUDINARY_API_SECRET= MAIL_HOST=127.0.0.1 MAIL_PORT=1025 MAIL_USERNAME= MAIL_PASSWORD= MAIL_SMTP_AUTH=false MAIL_SMTP_STARTTLS=false; cd backend; exec ./mvnw spring-boot:run'
```

**Tab 3 — React**
```sh
cd ~/CampusConnect/frontend
npm ci
npm run dev -- --host 127.0.0.1 --port 5173 --strictPort
```

For recording, use separate Chrome profiles. To prevent even a historical thumbnail from contacting the provider, run the following from the repo root. It opens three local profile directories under the project's ignored private directory.

```sh
cd ~/CampusConnect
for role in member organizer admin; do
  open -na "Google Chrome" --args --user-data-dir="$PWD/.campusconnect-local/chrome-$role" --no-first-run --host-resolver-rules="MAP *.cloudinary.com ~NOTFOUND, MAP *.googleapis.com ~NOTFOUND, MAP *.gstatic.com ~NOTFOUND" http://127.0.0.1:5173/login
done
```

**Prepared data.** Event #1, **Campus Photo Walk**, is published with eight places. The rehearsal member released the test registration. Report #2, **Photo Walk lens cap**, is the LOST record for hide/restore. Report #3, **Photo Walk exhibition print**, is the visible OPEN found report with a saved library pin. For additional takes create a uniquely titled report and use its new ID. After the prepared event starts, publish a new future event. The [sample photograph](demo-photo.png) depicts the print in this fictional scenario. It is Lav Varshney’s CC0 camera photograph distributed by scikit-image. [Image credit and license](https://scikit-image.org/docs/stable/api/skimage.data.html#skimage.data.camera)

## December 11 rehearsal

| Check | Observed on the Mac |
|---|---|
| Build and backend | JDK 21, `cd backend && ./mvnw test`: 44 passed, 0 failures, 0 errors, 0 skipped. React production build passed, 56 modules. One Maps loader test passed. |
| Accounts | Registration, real login for all three roles, dashboards, authorized profile change, logout, password change and Mailpit reset/redeem. |
| Campus events | Create, edit, publish, find, register, withdraw and cancel. Two concurrent members competed for the last place. One succeeded. |
| Lost-and-found | LOST and FOUND creation, public search and detail, owner edits, status changes, pin persistence and restart checks. Admin hide/show/close and ordinary member access denial were exercised. |
| Integrations | Chrome preserved the written location when a Maps script failed locally. Disabled storage returned 503 and preserved the report. Local transport tests exercised real loopback timeout/error responses and adapter tests verified the success mapping/cleanup contract. |
| Persistent presentation database | All three fictional accounts logged in. Both seeded reports remained OPEN. The found report had zero images after the failed upload. One earlier Cloudinary reference existed elsewhere in the database. |

Reproduce the disposable test environment using [TESTING.md](../../TESTING.md). It uses different users, a temporary PostgreSQL cluster and its own inbox. The earlier [Increment 3](../Increment-3-Completion-Report.pdf) and [hardening](../CampusConnect-Laurino-Jehryn-G01-Hardening.pdf) reports retain their original dates and evidence.

**Evidence limits.** Jehryn reported successful live Maps and Cloudinary workflows in November. The earlier independent check matched one report and image reference. OBS-01 remains open for an independently witnessed repeat of live marker appearance and provider deletion. OBS-02 remains open for authoritative CIT-University bounds. Runtime rectangle validation is implemented. Restricted browser-key approval for the interactive SDK is pending. The combined backend line coverage recorded in the hardening report was 79.4%; unit-only business-service coverage was not separately established. Private claims and related-item suggestions remain deferred.

## Screenshot index

All images are genuine local app captures. The filenames 09 and 10 identify the integration screen, not a new live provider result.

| File in screenshots/ | What the audience can verify |
|---|---|
| 01-login.png | Signed-out form |
| 02-member-dashboard.png | Authenticated member tools |
| 03-organizer-dashboard.png | Organizer event tools |
| 04-admin-dashboard.png | Administrator tools |
| 05-campus-events.png | Published event discovery |
| 06-event-registration.png | Active member registration |
| 07-lost-and-found.png | Both seeded report types |
| 08-create-report.png | Found report fields before saving |
| 09-google-maps.png | Reopened pin coordinates, text location and map-unavailable message |
| 10-cloudinary-upload.png | Local selection and preview before submit |
| 11-validation-error.png | Unsupported file rejected |
| 12-access-denied.png | Member blocked from the administrator page |
| 13-external-failure.png | Storage error, retained selection and retry |

## Delivery checklist

- [x] CampusConnect-Laurino-Jehryn-G01-PitchDeck.pdf
- [ ] CampusConnect-Laurino-Jehryn-G01-Presentation.mp4 — record 5–7 minutes with face visible throughout.
- [ ] CampusConnect-Laurino-Jehryn-G01-Demo-User.mp4 — record 5–8 minutes.
- [ ] CampusConnect-Laurino-Jehryn-G01-Demo-Code.mp4 — record 8–12 minutes.

Record locally. Before submission play each exported file, check the start/end, text legibility, voice level, face overlay and duration. Keep browser headers, credentials, private inbox content and recovery links out of frame. Use the offline route unless fresh live calls and free quota are explicitly approved.
