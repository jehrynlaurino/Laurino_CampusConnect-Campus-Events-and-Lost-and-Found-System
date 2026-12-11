# CampusConnect pitch deck
Fourteen slides · Jehryn D. Laurino · G01. The slide PDF and these notes use the same order.

## 1. CampusConnect

- Campus Events and Lost-and-Found System
- Jehryn D. Laurino · G01
- IT342 – Systems Integration and Architecture 1

**Speaker notes**

I’m Jehryn Laurino from G01. I’ll follow two ordinary campus moments: getting a place at a photo walk and finding a print left behind afterward. They let me show where the browser, Spring Boot, the database and three outside services each have a job.

## 2. Who got the last place?

- Two students try to register at once.
- A found item needs a place, time and description.
- Both students need an answer they can trust.

**Speaker notes**

Imagine two students see the last available place. If both see a success screen, someone arrives expecting a seat that doesn’t exist. Later, a photo of a lost item might circulate without its location. I wanted each action to leave a record that another person can check, even after the app restarts.

## 3. Three roles, one public listing

- Members reserve places and report items.
- Organizers publish events and check registrations.
- Administrators manage access and moderate records.

Visual: [02-member-dashboard.png](screenshots/02-member-dashboard.png).

**Speaker notes**

Visitors can discover published events and visible reports. Signing in adds a role and a set of actions. The organizer can publish the walk. A member can register or report an item. An administrator can hide a listing. Spring checks the account and permissions when the request arrives.

## 4. From draft to registration

- Publish a future event with a capacity.
- Search and register as a member.
- Cancel a place to make it available again.

Visual: [06-event-registration.png](screenshots/06-event-registration.png).

**Speaker notes**

This is a real member registration. The backend locks the event while it checks the count and saves the registration. During the rehearsal two members asked for one remaining place. One request succeeded and the other returned a conflict. An organizer can check the resulting count.

## 5. Where each request goes

- React sends session-backed API requests.
- Spring applies rules and writes to PostgreSQL.
- Maps, photo storage and mail follow different paths.

```mermaid
flowchart LR
 R[React browser] -->|HTTP /api| S[Spring Security + MVC]
 S -->|JPA / JDBC| D[(PostgreSQL)]
 R -->|HTTPS SDK| G[Google Maps]
 S -->|signed upload / destroy| C[Cloudinary]
 R -->|HTTPS image delivery| C
 S -->|SMTP reset link| M[Mailpit]
```

**Speaker notes**

Read the diagram from the browser. React reaches Spring through the local Vite proxy. Account operations use JPA repositories; events and reports use parameterized JDBC. The browser loads the Google map and delivered images. Spring signs photo operations and sends recovery email. Those directions matter when deciding which keys the browser may see.

## 6. A pin and a written location

- Maps JavaScript API and AdvancedMarkerElement
- Backend validates the optional coordinate pair.
- A 12-second deadline protects the detail page.

Visual: [09-google-maps.png](screenshots/09-google-maps.png).

**Speaker notes**

Here is the reopened report in our offline rehearsal. The text says Library desk and the saved coordinates remain visible. In the interactive path Google supplies the map and marker libraries directly to the browser. That requires a restricted browser key. The current rectangle is provisional while the campus boundary awaits confirmation.

## 7. A photo belongs to a saved report

- Select and decode JPG, PNG or WebP.
- Spring signs the multipart upload.
- Store the public ID and HTTPS delivery URL.

Visual: [10-cloudinary-upload.png](screenshots/10-cloudinary-upload.png).

**Speaker notes**

I chose Cloudinary so the binary photo can live outside PostgreSQL. The image on this slide is a local preview. After Upload photo, Spring checks the owner, the file and the count. A successful provider reply must match the generated public ID before Spring writes the URL and lets visitors see it.

## 8. Recovery through email

- Generic acknowledgment on the public form.
- Spring Mail delivers a single-use, 15-minute link.
- Mailpit receives real SMTP traffic on the demo Mac.

**Speaker notes**

A student who forgets a password can request a link without asking an administrator. The same acknowledgment is shown for known and unknown addresses. Spring stores a token hash and sends the link through SMTP. In rehearsal the local inbox received it, and the new password worked. The recording keeps the link private.

## 9. Two writes with different outcomes

- First POST saves the report and returns its ID.
- Second POST uses that ID for a photograph.
- A failed upload leaves the report available.

```mermaid
sequenceDiagram
 participant B as React
 participant S as Spring Boot
 participant P as PostgreSQL
 participant C as Cloudinary
 B->>S: POST report JSON
 S->>P: Insert report
 S-->>B: 201 + report ID
 B->>S: POST image file
 S->>P: Lock and check report
 S->>C: Signed upload (configured path)
 C-->>S: public_id + secure_url
 S->>P: Insert metadata
 S-->>B: 200 + image ID and URL
```

**Speaker notes**

Follow the first arrow. The member submits JSON and gets a report ID with HTTP 201. Only then does the photo editor appear. The second request carries a multipart file. The configured backend signs it, checks the reply and inserts image metadata. With storage disabled, that second request returns 503 and the first record still exists.

## 10. What a student sees during failure

- Unsupported file → validation message
- Member opens admin page → access denied
- Storage unavailable → keep selection and retry

Visual: [13-external-failure.png](screenshots/13-external-failure.png).

**Speaker notes**

I chose failures that a student can recognize. A text file gets a clear validation message. A member cannot open administrator tools. Here, storage is unavailable. The member still has the original report and selected file. My local timeout test also checked that an upstream timeout becomes HTTP 504 without a broken image row.

## 11. What was tested

- React + Vite · Spring Boot + Spring Security · PostgreSQL 16
- 44 backend tests passed; one Maps loader test passed.
- Production build and Chrome/PostgreSQL/Mailpit rehearsal passed.

**Speaker notes**

The backend suite uses JUnit, MockMvc and an isolated database. I also exercised the production frontend in Chrome with a disposable PostgreSQL instance and Mailpit. That run covered account recovery, concurrent registration, report moderation and a restart. Live success evidence for Maps and Cloudinary comes from the November student checks.

## 12. One event, two reports

- Campus Photo Walk was published.
- The catalog holds one LOST and one FOUND report.
- Search narrows the list to the rehearsal records.

Visual: [07-lost-and-found.png](screenshots/07-lost-and-found.png).

**Speaker notes**

These screenshots are from the running application. The lens cap is the lost item and the exhibition print is the found item. They have different record IDs and can be found together by searching Photo Walk. I can reopen the found report as a visitor or sign in as its owner to edit it.

## 13. What the integration taught me

- A preview can exist before an upload.
- A stored reference and a live display are different evidence.
- Separate the report transaction from the optional photo request.

**Speaker notes**

The most useful lesson was to check the database after a failure. A picture on the owner’s screen may only be a preview. If a provider reply is delayed, I need to know whether a usable URL was committed and whether a remote asset needs cleanup. The two-request design makes that outcome visible.

## 14. What remains to verify

- Confirm the CIT-University boundary and browser-key policy.
- Witness a live marker and disposable photo removal with approval.
- Claims and related-item suggestions remain future work.

**Speaker notes**

The two core workflows are ready to demonstrate. The campus still needs to confirm its actual boundary, and I’ve asked for clarification about the browser key. With approval and confirmed quota, the next evidence would be a witnessed marker and one disposable upload and removal. Thank you.
