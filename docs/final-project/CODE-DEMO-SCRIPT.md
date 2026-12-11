# Code-level demonstration · target 9:45

Export as **CampusConnect-Laurino-Jehryn-G01-Demo-Code.mp4**. Arrange Chrome on the left and VS Code on the right. Use a large editor font, collapse the Explorer, and pre-open the files in the [code trace](CODE-TRACE-REFERENCE.md). In Chrome DevTools select **Network → Fetch/XHR**, filter **reports**, and clear the log after signing in. Expand **Payload**, **Preview** or **Response** only for your own report and photo requests. Keep Headers, Cookies, authentication requests, the private .env and personal records off-camera.

### 0:00–0:55 · Set the question

Show the member’s **Create report** form alongside the sequence diagram. Say: “I’m going to trace one found exhibition print. Watch which request creates the report, and which one can fail without losing it. The browser is signed in as the member. We’ll follow the ID from the Network panel into PostgreSQL.”

### 0:55–1:55 · Make the first request

Open `frontend/src/campus/RecordForm.jsx:14`, function **save**. Fill the form with title **Photo Walk print – code take**, FOUND, Others, Library desk, a past time and the optional pin. Click **Save report**. In Network click the POST ending in **/api/reports**. Show JSON fields and the 201 response. Write the returned numeric ID on a private note for the SQL query.

Say: “React converts the entered Philippine time to an offset timestamp. The report’s title, category, description and location travel as JSON. There are no photo bytes or owner ID here. The response returns the ID that the browser uses for the next page.”

### 1:55–3:00 · Identify the actor and validate the report

Open `frontend/src/api.js:32`, **api**. Point to credentials and the CSRF header in the code only. Open `backend/src/main/java/com/campusconnect/config/SecurityConfig.java:69`, **securityFilterChain**, and `config/DatabaseAccountFilter.java:34`, **doFilterInternal**, under the same Java package. Move to `campus/Reports.java:21` and **create** at line 75.

Say: “The server gets the identity from the authenticated session. A write also carries a CSRF token. The filter rechecks the account, then the controller validates Reports.Form. It accepts LOST or FOUND and requires a written location. The backend checks category and the campus coordinate pair even if a browser skips its form checks.”

### 3:00–3:55 · Explain the first commit

Show **Reports.fields** at line 26, the INSERT at line 77, and `campus/CampusData.java:49`, **insert**. Refresh report detail and point to the ID in its local URL.

Say: “The server derives the owner from the current user. Named parameters go into a JDBC insert and the generated database ID comes back. This part of CampusConnect uses a transactional controller and a JDBC helper. At this point the report is durable, and we haven’t called Cloudinary.”

### 3:55–4:55 · Send the second request

Open `frontend/src/campus/RecordDetail.jsx:8`, **PhotoEditor**. Choose **demo-photo.png**, show the preview, then click **Upload photo** once. In DevTools open the POST ending in **/reports/{id}/images**. Point to multipart form field **file**, the unchanged report ID and the actual controlled response.

Say: “The preview is created on this device. Upload is the action that creates FormData and sends the file. In today’s offline configuration this is a real 503 from the backend. I’ll show exactly where that response comes from, then trace the configured path in source.”

### 4:55–6:00 · Show ownership, limits and local failure

Open `backend/src/main/java/com/campusconnect/campus/Photos.java:37`, **upload**, then `Reports.java:35`, **lock** and **editable**. Return to **Photos.inspect** at line 21 and **cloud.configured()** at line 44. Open `CloudImages.java:39`. Click the React **Retry upload** control only in offline mode.

Say: “Spring locks the report row and checks the actual owner, OPEN state and visibility. It enforces a maximum of three images and five mebibytes each, and decodes the actual file. This valid photograph reaches the configuration check. Storage is disabled, so this attempt ends before any provider request or image insert.”

### 6:00–7:20 · Trace the configured integration client

Show `.env.example` at the Cloudinary settings. Point only to variable names. Open **CloudImages** constructor at line 24, **send** at line 51, line 65 for the outbound request, then **upload** at line 89. Use the sequence diagram if the class no longer fits on screen.

Say: “The Spring process alone holds the signing secret. It chooses a unique public ID, adds a timestamp and overwrite=false, and signs the ordered parameters. RestClient sends multipart HTTPS to the product environment’s image/upload endpoint. The default connection and read timeouts are three and seven seconds. If Cloudinary returns success, Spring verifies the public ID and HTTPS URL. It translates rate limits, outages and timeouts into controlled responses.”

### 7:20–8:15 · Show metadata and cleanup

Open **Photos.upload** at lines 45–50, **Photos.remove** at 53 and `PhotoCleanup.java:18` and line 25. Show the statements in order. Mention the contract tests in `backend/src/test/java/com/campusconnect/campus/PhotoWorkflowTest.java:42` and :65.

Say: “An upload can reach the provider before the database commit. Spring reserves a cleanup ID in its own transaction first. A valid reply lets Spring insert the image metadata and release the reservation. Removal queues provider deletion. The local adapter tests checked that path and rollback. On success React refetches detail and the browser loads the delivery URL.”

### 8:15–9:15 · Verify the result in PostgreSQL

Show the read-only queries from [the reference sheet](CODE-TRACE-REFERENCE.md#show-persisted-evidence-without-opening-a-provider). Set **rid** to the ID from this take. Run the report query and image query. Separately run the historical-reference count; present that count only as older stored evidence.

Say: “Here’s the FOUND record I just created. The title, location and ID match the first response. This report has zero image rows after the 503. The database also retains a previous Cloudinary reference. That older row tells us metadata was persisted earlier; to verify a new live display or provider deletion we would need a separately authorized live test.”

### 9:15–9:45 · Close the trace

Return to the report’s written location and retry action. Say: “Two requests explain what the user sees. The first saved a useful report. The second checked the owner, validated the file and returned an actionable error. The code, network response and database agree about what actually happened.” Stop recording before closing private windows.
