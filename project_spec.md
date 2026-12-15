CampusFind — Complete Project Specification for VS Code & GitHub Copilot
1. Project Overview & Goal
Build CampusFind, a full-stack AI-powered campus lost-and-found and chain-of-custody web application. Students report lost or found items; Spring AI extracts structured attributes from photos/descriptions on upload while separating public summaries from private ownership clues; deterministic MySQL queries rank potential matches; and a multi-role workflow (STUDENT, STAFF, ADMIN) supports direct handovers or physical drop-offs at the Security Desk or Admin Block with verification questions and OTP-verified handovers.

2. Tech Stack & Versions
Language: Java 21+ (use Java records, var, clean exceptions, and explicit null checks).

Backend Framework: Spring Boot 4.2.0 (or 4.1.x) with Spring Web, Spring Data JPA, Spring Security, Spring Validation, Spring Mail (optional/configurable), and Spring @Async + @Scheduled.

AI Layer: Spring AI 2.1.0 (ChatClient with multimodal input and .entity(...) structured output; configurable model provider such as OpenAI / Gemini / Ollama with graceful fallback if AI is unavailable).

Database: MySQL 8.0 (InnoDB, utf8mb4_unicode_ci), schema name campusfind.

Frontend: Clean, responsive web UI (React + Vite or server-rendered Thymeleaf + Tailwind CSS—pick one cohesive frontend and wire every API flow end-to-end, including mobile-friendly camera/file upload).

Build & Config: Maven (pom.xml), .env / application.yml with environment variable placeholders (DB_URL, DB_USERNAME, DB_PASSWORD, JWT_SECRET, AI_API_KEY, STORAGE_DIR).

3. Database Schema (campusfind)
Create and run the exact 5-table MySQL schema (InnoDB):

users

id (BIGINT PK AUTO_INCREMENT), full_name (VARCHAR(120) NOT NULL), email (VARCHAR(150) NOT NULL UNIQUE), password_hash (VARCHAR(255) NOT NULL), roll_number (VARCHAR(40) UNIQUE), role (ENUM('STUDENT','STAFF','ADMIN') NOT NULL DEFAULT 'STUDENT'), is_active (BOOLEAN NOT NULL DEFAULT TRUE), created_at, updated_at (DATETIME(6)).

Index: idx_users_role (role).

found_items

id (BIGINT PK AUTO_INCREMENT), item_code (VARCHAR(20) NOT NULL UNIQUE, e.g., CF-1042), finder_id (BIGINT NOT NULL FK -> users.id), category (ENUM('ELECTRONICS','WALLET','ID_CARD','CERTIFICATE','KEYS','BOTTLE','BAG','BOOKS','OTHER') NOT NULL), subtype (VARCHAR(60) NOT NULL), brand (VARCHAR(60) NOT NULL DEFAULT 'UNKNOWN'), primary_color (VARCHAR(40) NOT NULL DEFAULT 'UNKNOWN'), public_summary (TEXT), private_details (TEXT), detected_roll_number (VARCHAR(40)), blurred_image_url (VARCHAR(500)), original_image_url (VARCHAR(500) NOT NULL), custody_holder (ENUM('FINDER','SECURITY_DESK','ADMIN_BLOCK') NOT NULL DEFAULT 'FINDER'), status (ENUM('PROCESSING','OPEN','PENDING_DROP_OFF','IN_STAFF_CUSTODY','CLAIM_APPROVED','RETURNED','ARCHIVED') NOT NULL DEFAULT 'PROCESSING'), found_location (VARCHAR(150) NOT NULL), found_at (DATETIME(6) NOT NULL), drop_off_deadline (DATETIME(6)), created_at, updated_at (DATETIME(6)).

Indexes: idx_found_matching (status, category, found_at), idx_found_tags (category, subtype, brand, primary_color), idx_found_roll (detected_roll_number), idx_found_custody (custody_holder, status).

lost_items

id (BIGINT PK AUTO_INCREMENT), owner_id (BIGINT NOT NULL FK -> users.id), category (ENUM('ELECTRONICS','WALLET','ID_CARD','CERTIFICATE','KEYS','BOTTLE','BAG','BOOKS','OTHER') NOT NULL), subtype (VARCHAR(60) NOT NULL), brand (VARCHAR(60) NOT NULL DEFAULT 'UNKNOWN'), primary_color (VARCHAR(40) NOT NULL DEFAULT 'UNKNOWN'), description (TEXT NOT NULL), clean_summary (TEXT), image_url (VARCHAR(500)), status (ENUM('PROCESSING','OPEN','RESOLVED','CLOSED') NOT NULL DEFAULT 'PROCESSING'), lost_location (VARCHAR(150) NOT NULL), lost_at (DATETIME(6) NOT NULL), created_at, updated_at (DATETIME(6)).

Indexes: idx_lost_matching (status, category, lost_at), idx_lost_owner (owner_id, status).

claims

id (BIGINT PK AUTO_INCREMENT), found_item_id (BIGINT NOT NULL FK -> found_items.id), claimant_id (BIGINT NOT NULL FK -> users.id), verification_questions_json (JSON), claimant_answers_json (JSON), ai_decision (ENUM('PENDING','APPROVED','NEEDS_HUMAN_REVIEW','REJECTED') NOT NULL DEFAULT 'PENDING'), ai_reasoning (VARCHAR(500)), failed_attempts (INT NOT NULL DEFAULT 0), handover_otp_hash (VARCHAR(255)), otp_expires_at (DATETIME(6)), status (ENUM('PENDING_VERIFICATION','APPROVED','REJECTED','COMPLETED','EXPIRED') NOT NULL DEFAULT 'PENDING_VERIFICATION'), reviewed_by_user_id (BIGINT FK -> users.id), created_at, updated_at (DATETIME(6)).

Unique & Indexes: UNIQUE KEY uk_claim_per_item_user (found_item_id, claimant_id), idx_claims_item_status (found_item_id, status), idx_claims_claimant (claimant_id, status).

custody_logs

id (BIGINT PK AUTO_INCREMENT), found_item_id (BIGINT NOT NULL FK -> found_items.id), from_holder (ENUM('NONE','FINDER','SECURITY_DESK','ADMIN_BLOCK','OWNER') NOT NULL), to_holder (ENUM('FINDER','SECURITY_DESK','ADMIN_BLOCK','OWNER') NOT NULL), action_type (ENUM('REPORTED','DROP_OFF_REQUESTED','RECEIVED_AT_DESK','REVERTED_TO_FINDER','HANDED_OVER') NOT NULL), handled_by_user_id (BIGINT NOT NULL FK -> users.id), notes (VARCHAR(255)), changed_at (DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)).

Index: idx_custody_item_time (found_item_id, changed_at).

4. Core Domain Rules & Workflows
A. Photo Privacy & Anti-Fraud
Found Items:

Save the original uploaded image in private storage (original_image_url) for all categories.

For ID cards and certificates, the document image itself is proof — no blurred preview is generated (blurred_image_url stays null) and no private_details are stored.

For all other categories, generate a blurred preview (blurred_image_url) for the public feed.

Never expose original_image_url or private_details in public feed DTOs.

Serve GET /api/found-items/{id}/original-image only to: (1) the finder, (2) ROLE_STAFF or ROLE_ADMIN, or (3) a claimant whose claim on that item is APPROVED or COMPLETED.

Lost Items:

Original owner-uploaded photos (image_url) may be shown publicly to help others spot lost belongings.

B. Write-Time Spring AI Normalization & Matching
Async Extraction on Upload:

On found-item creation: generate a unique item_code (e.g., CF- + random/sequence digits), save with status = PROCESSING, write an initial custody_logs entry (NONE -> FINDER, REPORTED), and publish an @Async event.

The async worker calls Spring AI ChatClient with the image and optional finder notes to extract structured fields (category, subtype, brand, primaryColor, publicSummary, privateDetails, and detectedRollNumber for ID cards or certificates), then sets status = OPEN (or PENDING_DROP_OFF if desk drop-off was requested).

Wrap AI calls in try/catch with fallback defaults so item creation never fails if AI is unreachable.

ID Card Fast-Track:

If detectedRollNumber is found on an ID_CARD and matches users.roll_number, notify/flag the matching student account right away.

Deterministic MySQL Scoring:

Match newly created lost/found items against recent open items (e.g., last 7–14 days) in the same category using SQL attribute scoring (subtype, brand when not UNKNOWN, primary_color, and location/date proximity) and return top matches.

C. Security Desk & Admin Block Custody + OTP Handover
Desk Drop-Off Flow:

A finder can choose direct handover (FINDER) or drop-off at SECURITY_DESK or ADMIN_BLOCK.

Selecting a desk sets status = PENDING_DROP_OFF and drop_off_deadline (e.g., +48 hours).

A @Scheduled task reminds overdue drop-offs after 24 hours and reverts expired PENDING_DROP_OFF items back to custody_holder = FINDER, status = OPEN (logging REVERTED_TO_FINDER).

ROLE_STAFF can look up by item_code or id and call /api/staff/items/{id}/receive to set status = IN_STAFF_CUSTODY and custody_holder to their assigned desk (SECURITY_DESK or ADMIN_BLOCK), logging RECEIVED_AT_DESK.

Claim, AI Questions & OTP Completion:

Student starts a claim on a found item (POST /api/found-items/{id}/claims). Backend uses private_details (and/or hidden image) via Spring AI to generate 2–3 non-leading verification questions stored in verification_questions_json.

Student submits answers (POST /api/claims/{claimId}/answers). Spring AI evaluates answers against private_details and sets ai_decision (APPROVED, NEEDS_HUMAN_REVIEW, or REJECTED) with ai_reasoning. Increment failed_attempts on rejection; block further attempts after max retries (e.g., 2–3).

Once approved (by AI auto-approval or by the finder / ROLE_STAFF reviewer via /api/claims/{claimId}/review), generate a 6-digit OTP, store its hash (BCrypt or SHA-256 with salt) in handover_otp_hash with otp_expires_at (e.g., +24 hours), return the raw OTP once to the approved claimant (and/or log/send via mail service), and set claim status = APPROVED, item status = CLAIM_APPROVED.

At handover (POST /api/claims/{claimId}/complete-handover with {"otp": "123456"}), the current custody_holder (finder if FINDER, or ROLE_STAFF if IN_STAFF_CUSTODY) verifies the OTP before expiry:

Mark claim status = COMPLETED, found item status = RETURNED, custody_holder transition logged in custody_logs (action_type = HANDED_OVER, to_holder = OWNER).

5. Required Backend REST API Endpoints
Auth:

POST /api/auth/register (validate email, optional college domain check via config property campusfind.allowed-email-domain, hash password, default STUDENT)

POST /api/auth/login (returns JWT access token + user profile)

Found Items:

POST /api/found-items (multipart: image file + JSON/form fields; creates item, blurred preview, async AI enrichment)

GET /api/found-items (paginated public feed with filters category, location, search; returns safe DTOs with blurred_image_url and public_summary only)

GET /api/found-items/{id} (safe details + match suggestions)

GET /api/found-items/{id}/original-image (authorized access check: finder, staff/admin, or approved/completed claimant)

GET /api/found-items/{id}/custody-logs (chronological custody timeline)

POST /api/found-items/{id}/request-drop-off (finder requests SECURITY_DESK or ADMIN_BLOCK drop-off)

Lost Items:

POST /api/lost-items (create lost item report + return initial matching found items)

GET /api/lost-items (filterable list / user's own reports)

GET /api/lost-items/{id}/matches (ranked candidate found items)

Claims & Handover:

POST /api/found-items/{id}/claims (create claim & generate AI verification questions)

POST /api/claims/{claimId}/answers (submit answers & run AI evaluation)

POST /api/claims/{claimId}/review (finder or staff approves/rejects claim; issues OTP on approval)

POST /api/claims/{claimId}/complete-handover (verify OTP, mark RETURNED & COMPLETED, write custody_logs)

Staff Desk Operations (@PreAuthorize("hasAnyRole('STAFF','ADMIN')")):

GET /api/staff/items (list items pending drop-off or in staff custody)

POST /api/staff/items/{id}/receive (confirm physical item arrival at desk & log custody)

6. Suggested Project Structure & Copilot Execution Plan
Backend (backend/):

config/ (SecurityConfig, JwtService, AsyncConfig, StorageProperties, AiConfig)

entity/ (User, FoundItem, LostItem, Claim, CustodyLog + enums)

repository/ (UserRepository, FoundItemRepository, LostItemRepository, ClaimRepository, CustodyLogRepository)

dto/ (request/response records, safe public DTOs vs. privileged DTOs)

service/ (AuthService, ImagePrivacyService, AiExtractionService, MatchingService, ClaimVerificationService, CustodyService, ScheduledCustodyJob)

controller/ (AuthController, FoundItemController, LostItemController, ClaimController, StaffCustodyController, GlobalExceptionHandler)

Frontend (frontend/):

Login/Register, Public Found Feed (blurred previews + filters), Report Lost / Report Found (with camera/file upload + desk drop-off option), Item Detail & Custody Timeline, Claim Verification & OTP Modal, and Staff Desk Console (item_code lookup, receive item, complete OTP handover).