# Presentation video · 5–7 minutes
Target 5:48. Open the PDF in full-screen presentation mode, keep your camera overlay in the upper-right margin, enable your microphone, and disable notifications. Record one slide per cue. Leave the face overlay visible during diagrams and screenshots.

### 0:00–0:20 · CampusConnect

Advance to slide 1. Pause briefly after the first sentence.

I’m Jehryn Laurino from G01. I’ll follow two ordinary campus moments: getting a place at a photo walk and finding a print left behind afterward. They let me show where the browser, Spring Boot, the database and three outside services each have a job.

### 0:20–0:45 · Who got the last place?

Advance to slide 2. Pause briefly after the first sentence.

Imagine two students see the last available place. If both see a success screen, someone arrives expecting a seat that doesn’t exist. Later, a photo of a lost item might circulate without its location. I wanted each action to leave a record that another person can check, even after the app restarts.

### 0:45–1:09 · Three roles, one public listing

Show the screenshot. Point to the verified member role.

Visitors can discover published events and visible reports. Signing in adds a role and a set of actions. The organizer can publish the walk. A member can register or report an item. An administrator can hide a listing. Spring checks the account and permissions when the request arrives.

### 1:09–1:33 · From draft to registration

Show the screenshot. Point to the active registration.

This is a real member registration. The backend locks the event while it checks the count and saves the registration. During the rehearsal two members asked for one remaining place. One request succeeded and the other returned a conflict. An organizer can check the resulting count.

### 1:33–2:03 · Where each request goes

Trace each arrow from its sender to its receiver. Pause on the provider call.

Read the diagram from the browser. React reaches Spring through the local Vite proxy. Account operations use JPA repositories; events and reports use parameterized JDBC. The browser loads the Google map and delivered images. Spring signs photo operations and sends recovery email. Those directions matter when deciding which keys the browser may see.

### 2:03–2:29 · A pin and a written location

Show the screenshot. Point to the written location and saved coordinates.

Here is the reopened report in our offline rehearsal. The text says Library desk and the saved coordinates remain visible. In the interactive path Google supplies the map and marker libraries directly to the browser. That requires a restricted browser key. The current rectangle is provisional while the campus boundary awaits confirmation.

### 2:29–2:55 · A photo belongs to a saved report

Show the screenshot. Point to the selected-file preview.

I chose Cloudinary so the binary photo can live outside PostgreSQL. The image on this slide is a local preview. After Upload photo, Spring checks the owner, the file and the count. A successful provider reply must match the generated public ID before Spring writes the URL and lets visitors see it.

### 2:55–3:19 · Recovery through email

Advance to slide 8. Pause briefly after the first sentence.

A student who forgets a password can request a link without asking an administrator. The same acknowledgment is shown for known and unknown addresses. Spring stores a token hash and sends the link through SMTP. In rehearsal the local inbox received it, and the new password worked. The recording keeps the link private.

### 3:19–3:50 · Two writes with different outcomes

Trace each arrow from its sender to its receiver. Pause on the provider call.

Follow the first arrow. The member submits JSON and gets a report ID with HTTP 201. Only then does the photo editor appear. The second request carries a multipart file. The configured backend signs it, checks the reply and inserts image metadata. With storage disabled, that second request returns 503 and the first record still exists.

### 3:50–4:14 · What a student sees during failure

Show the screenshot. Point to the retry control.

I chose failures that a student can recognize. A text file gets a clear validation message. A member cannot open administrator tools. Here, storage is unavailable. The member still has the original report and selected file. My local timeout test also checked that an upstream timeout becomes HTTP 504 without a broken image row.

### 4:14–4:38 · What was tested

Advance to slide 11. Pause briefly after the first sentence.

The backend suite uses JUnit, MockMvc and an isolated database. I also exercised the production frontend in Chrome with a disposable PostgreSQL instance and Mailpit. That run covered account recovery, concurrent registration, report moderation and a restart. Live success evidence for Maps and Cloudinary comes from the November student checks.

### 4:38–5:02 · One event, two reports

Show the screenshot. Point to the two item types.

These screenshots are from the running application. The lens cap is the lost item and the exhibition print is the found item. They have different record IDs and can be found together by searching Photo Walk. I can reopen the found report as a visitor or sign in as its owner to edit it.

### 5:02–5:25 · What the integration taught me

Advance to slide 13. Pause briefly after the first sentence.

The most useful lesson was to check the database after a failure. A picture on the owner’s screen may only be a preview. If a provider reply is delayed, I need to know whether a usable URL was committed and whether a remote asset needs cleanup. The two-request design makes that outcome visible.

### 5:25–5:48 · What remains to verify

Advance to slide 14. Pause briefly after the first sentence.

The two core workflows are ready to demonstrate. The campus still needs to confirm its actual boundary, and I’ve asked for clarification about the browser key. With approval and confirmed quota, the next evidence would be a witnessed marker and one disposable upload and removal. Thank you.
