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

For a separately hosted frontend, set `VITE_API_BASE` to the backend's public URL when building the frontend and set `FRONTEND_ORIGINS` on the backend to the comma-separated allowed frontend origins (for example, `https://campusfind.pages.dev`). The backend also needs a reachable MySQL-compatible database, a production-strength `JWT_SECRET`, SMTP settings for email verification, and persistent storage for uploaded images via `STORAGE_DIR`. Do not deploy with the development JWT secret or rely on an ephemeral filesystem for item images.
