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

Account registration requires email verification before the account is created. Users must retype their password and then sign in after verifying their email. Email OTP registration, sign-in, and password reset require SMTP settings: `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, and `MAIL_FROM`. Codes are one-time, expire after 10 minutes, allow five attempts, and have a 60-second resend cooldown.
