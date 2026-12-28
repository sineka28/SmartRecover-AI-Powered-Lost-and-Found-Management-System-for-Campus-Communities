---
title: SmartRecover
sdk: docker
app_port: 7860
---

# SmartRecover — Lost and Found Management System for Campus Communities

SmartRecover helps university and campus communities report lost/found items, discover potential matches using weighted multi-factor similarity (with optional Gemini API text assistance), submit verified ownership claims, and manage handovers through an administrator dashboard.

> **Important Security Notice:** If an older JWT signing secret was ever committed to Git history before this update, rotating the secret via `JWT_SECRET` invalidates previously issued tokens. Do not commit `.env` files, API keys, or database credentials.

## Main Features

- **JWT Authentication & Role-Based Access Control** (`STUDENT` and `ADMIN`), BCrypt password hashing, 256-bit+ `JWT_SECRET` enforcement.
- **Privacy-Safe DTOs**: Public item and match responses never expose passwords, emails, phone numbers, or registration numbers.
- **Lost & Found Reporting**: Guided reporting wizard or manual form, validated image uploads (JPG/PNG/WEBP/GIF up to 5 MB with magic-byte checks), and automatic incremental matching after submission.
- **Smart Search**: Filter campus lost and found items by keyword, type, category, and location with authenticated image rendering.
- **Potential Matching**: Weighted heuristic scoring across Item Name, Category, Color, Location, Description, and Date Range. Matches never prove ownership automatically.
- **Verified Claim Request Workflow**:
  - Reusable `ClaimModal` integrated into `SearchPage`, `MatchesPage`, and `ClaimsPage`.
  - Newly submitted claims always start in `PENDING` status (AI never auto-approves claims).
  - Server-side validation prevents duplicate `PENDING`/`APPROVED` claims, blocks self-claims on items reported by the same user, and allows resubmission after rejection when the item is still available.
  - PostgreSQL row locking (`PESSIMISTIC_WRITE`), optimistic locking (`@Version`), and partial unique indexes protect against concurrent duplicate/conflicting approvals.
  - Approving a claim marks the found item `CLAIMED`, auto-rejects competing `PENDING` claims, and updates linked confirmed/owner lost items to `RECOVERED`.
  - Administrators can mark approved claims as physically handed over (`RETURNED`).
- **Notifications & Admin Dashboard**: In-app notifications with read tracking and deep links, full user list with search/safe delete, full claim review queue with custom remarks, and live PostgreSQL analytics.

## Technology Stack

- **Backend**: Spring Boot 3.5.4, Java 17, Spring Security, Spring Data JPA, HikariCP, PostgreSQL 16, `jjwt` 0.12.6
- **Frontend**: React 19, React Router 7, Axios, Create React App (`react-scripts` 5.0.1)
- **Optional AI**: Google Gemini API (`gemini-2.5-flash` via `x-goog-api-key` header) with transparent rule-based fallback
- **Deployment**: Multi-stage Docker image serving the compiled React SPA from Spring Boot on port `7860`

## Architecture

- Production runs as a single Spring Boot container listening on `${PORT:7860}`.
- During Docker build, Stage 1 builds `frontend/` with Node 20, Stage 2 copies the fresh bundle into `src/main/resources/static/` and packages the JAR with Java 17, and Stage 3 runs the JAR as non-root UID `1000`.
- An idempotent PostgreSQL migration runner (`DatabaseMigrationRunner` + `src/main/resources/db/migration/V1__integrity_and_indexes.sql`) ensures required indexes and partial unique constraints on startup without destroying existing data.

## Environment Variables

### Required (Production)

| Variable | Description |
|---|---|
| `DATABASE_URL` | External PostgreSQL URI: `postgresql://<user>:<password>@<host>:<port>/<database>?sslmode=require` |
| `JWT_SECRET` | Random secret string of at least 32 characters (256 bits). Generate locally with `openssl rand -base64 48` or PowerShell `node -e "console.log(require('crypto').randomBytes(48).toString('base64'))"` |

### Optional

| Variable | Default | Description |
|---|---|---|
| `PORT` | `7860` | HTTP server port (keep `7860` on Hugging Face Docker Spaces) |
| `UPLOAD_DIR` | `uploads` (`/app/uploads` in Docker) | Directory for uploaded item images; set to `/data/uploads` if persistent storage is mounted |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:3000,http://localhost:5000,http://localhost:7860,http://localhost:8080` | Comma-separated explicit origins (add your HF Space URL, e.g. `https://<user>-<space>.hf.space`) |
| `GEMINI_API_KEY` | *(empty)* | Optional Google Gemini API key; when unset, transparent rule-based helpers are used |
| `GEMINI_MODEL` | `gemini-2.5-flash` | Optional Gemini model identifier |
| `JWT_EXPIRATION` | `86400000` | JWT lifetime in milliseconds (24h default) |

## Local Development

1. Start PostgreSQL 16 and create database `smartrecover`.
2. Generate a local `JWT_SECRET`:
   ```bash
   node -e "console.log(require('crypto').randomBytes(48).toString('base64'))"
   ```
3. Run the backend (with local profile or explicit `DATABASE_URL`):
   ```bash
   export SPRING_PROFILES_ACTIVE=dev
   export JWT_SECRET="<your-generated-secret>"
   export PORT=8080
   ./mvnw spring-boot:run
   ```
4. Run the frontend dev server (in a separate terminal):
   ```bash
   cd frontend
   npm install
   npm start
   ```

## Database Setup (External PostgreSQL for Hugging Face Spaces)

Hugging Face Spaces does not include a built-in PostgreSQL database. Provision a managed external PostgreSQL 16 database (e.g., Neon, Supabase, Render, or RDS) and configure `DATABASE_URL` as a **Space Secret**. SSL (`sslmode=require`) is appended automatically for non-localhost hosts if omitted.

## File Persistence Warning

By default, uploaded images are stored inside the container at `/app/uploads`. **Container-local uploads are ephemeral and will be lost on Space restart or rebuild** unless persistent storage is enabled and `UPLOAD_DIR` is pointed at the mounted volume (e.g. `/data/uploads`) with UID `1000` write permissions.

## Hugging Face Spaces Deployment

1. Create a new **Docker** Space on Hugging Face.
2. Add **Secrets**: `DATABASE_URL`, `JWT_SECRET`, and optionally `GEMINI_API_KEY`.
3. Add **Variables**: `PORT=7860`, `CORS_ALLOWED_ORIGINS=https://<your-hf-username>-<space-name>.hf.space`, and `UPLOAD_DIR=/app/uploads` (or `/data/uploads` if persistent storage is attached).
4. Push this repository (`main` branch) to your Space's Git remote (or connect GitHub).
5. Verify `/api/health` returns `{"status":"UP","app":"SmartRecover API"}`.

## Known Limitations

- **Vision Agent**: Automated AI image analysis is **not implemented** yet. Uploaded images are stored securely for manual human review and are never presented as AI-analyzed.
- **Rule-Based Fallbacks**: When `GEMINI_API_KEY` is unset (or rate-limited/unavailable), Report Chat, Description Helper, Verification Questions, and Match Explanation fall back to deterministic rule-based output and label their source transparently.
- **Ephemeral Uploads**: Local disk uploads require persistent storage or external object storage for long-term durability.
- **Admin Promotion**: Self-registration always assigns `STUDENT`. Promote an administrator directly in PostgreSQL (`UPDATE users SET role = 'ADMIN' WHERE email = '...';`).

## Screenshots

- *Landing Page & Auth* — `[placeholder: add screenshot]`
- *Smart Search & Claim Modal* — `[placeholder: add screenshot]`
- *Matches & Claim Status Tracking* — `[placeholder: add screenshot]`
- *Admin Claim Review Dashboard* — `[placeholder: add screenshot]`
