# CampusFind

CampusFind is a full-stack campus lost-and-found application built with Spring Boot 4.2, Java 21, React/Vite, and Spring AI.

## Run locally

The backend uses the MySQL connection configured by the project-root `.env` file. Hibernate updates the existing schema, including the pending-registration table used for email verification. The frontend runs on port 5173.

```powershell
cd backend
.\mvnw.cmd spring-boot:run

cd ../frontend
npm install
npm run dev
```

Open `http://localhost:5173`.

## MySQL

Create the `campus_find` database and configure `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` in the project-root `.env`. Then start the backend with:

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

Configure `JWT_SECRET`, `GEMINI_API_KEY`, `STORAGE_DIR`, `ALLOWED_EMAIL_DOMAIN`, and `MAIL_*` in the project-root `.env`. For Gmail, use a Google App Password as `MAIL_PASSWORD`, not the account password.

Account registration requires email verification before the account is created. Users retype their password during registration and are signed in automatically after successful verification. Email OTP registration, sign-in, and password reset require SMTP settings: `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, and `MAIL_FROM`. Codes are one-time, expire after 10 minutes, allow five attempts, and have a 60-second resend cooldown.

Signed-in users can open **My profile** to view their email, roll number, account role, and a time-ordered history of their own lost-item reports, found-item reports, and claims. Owners can mark an open lost report as found; it remains in their history and is excluded from active matches. The history does not include private claim answers or handover codes.

## Deployment configuration

For a separately hosted frontend, set `VITE_API_BASE` to the backend's public URL when building the frontend and set `FRONTEND_ORIGINS` on the backend to the comma-separated allowed frontend origins (for example, `https://campusfind.pages.dev`). The backend also needs a reachable MySQL-compatible database, a production-strength `JWT_SECRET`, and SMTP settings for email verification. Local development uses filesystem image storage; production must use persistent storage and must not rely on an ephemeral application filesystem.

### Render

Use **New → Blueprint** in Render and connect this repository. The root `Dockerfile` builds the Vite frontend into the Spring Boot application, so the app is deployed as one web service and the frontend can call `/api` on the same origin. After the Blueprint creates the service, enter its `sync: false` values in Render's environment-variable dashboard.

Create a MySQL-compatible database such as TiDB Cloud Starter. In Render, set `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` from its connection details, including the provider's required TLS options. Set `CLOUDINARY_URL` and `FRONTEND_ORIGINS` in the Render dashboard; use the exact deployed Render origin for `FRONTEND_ORIGINS`. The blueprint generates `JWT_SECRET`. Mail settings are included for email verification and password reset.

The Render blueprint activates the `mysql` Spring profile so Hibernate uses the MySQL dialect. The database must still be reachable from the service, and `DB_URL` must use the JDBC format (`jdbc:mysql://...`).

Render Free web services may sleep when idle and have an ephemeral filesystem. Cloudinary stores originals as authenticated assets and only the pixelated previews are public. Existing database records and local image files do not move automatically to new hosted services; migrate them separately before switching production traffic. Never commit production credentials.
