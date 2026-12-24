# ACQAS — Automated Code Quality Analysis System

ACQAS is a full-stack web dashboard that lets developers check the quality, security, and health of their code in seconds. Users sign in to private accounts backed by MySQL, paste code or upload source files in any programming language, and receive an automatic language detection result, a `0–100` health bar (`PASS` / `WARNING` / `FAIL`), category summaries (`Bugs`, `Security`, `Design`, `Style`), line-highlighted code views, and severity-ordered fix suggestions.

---

## Features

- **Private User Accounts & Saved History**: Register/Sign In with BCrypt password hashing and MySQL-backed session tokens (`users` and `user_sessions` tables). Every user's scan history is private.
- **Paste Code or Upload Files**: Paste snippets directly, load a built-in sample, or upload source files (`POST /api/analyses/upload`, up to `2MB`).
- **Auto Language Detection**: Automatically identifies Java, Python, JavaScript/JSX, TypeScript/TSX, C, C++, C#, Go, Rust, PHP, Ruby, Kotlin, Swift, SQL, HTML, CSS, Bash, PowerShell, YAML, and JSON.
- **Health Bar & Category Breakdown**:
  - Overall score (`0–100`): `PASS` (`80–100`), `WARNING` (`50–79`), `FAIL` (`0–49`).
  - Clickable summary cards for **Total Issues**, **Bugs**, **Security**, **Design**, and **Style**.
- **Severity-Ordered "What to Fix" List & Line Highlighting**:
  - Ordered `CRITICAL` -> `HIGH` -> `MEDIUM` -> `LOW`.
  - Shows line numbers, plain-language explanations, and concrete suggested fixes.
  - Clicking an issue scrolls to and highlights the affected line in the code viewer; minimizing the results panel expands the code editor for quick fixes.
- **Compare Runs**: Select any two saved scans in the history sidebar to view score deltas, category changes, resolved issues, and newly introduced issues.
- **Configurable AI + Built-in Fallback**: Supports **Google Gemini** (`gemini-3.8-flash`), **OpenAI / OpenAI-compatible** APIs (`gpt-4o-mini`), or automatic offline fallback using ACQAS's built-in syntax, security, bug, design, and style analyzer.

---

## Tech Stack

- **Backend**: Java 17+, Spring Boot `4.2.0` (WebMVC, Spring Data JPA, Spring Security), Maven Wrapper (`3.9.16`)
- **Database**: MySQL 8 (`mysql-connector-j`), H2 (MySQL compatibility mode for automated tests)
- **Frontend**: React `19`, Vite `6`, `lucide-react`

---

## Project Structure

```text
ACQAS/
├── db/
│   └── setup.sql                         # Optional MySQL setup & inspection queries
├── frontend/                             # React + Vite dashboard
│   ├── src/
│   │   ├── api.js
│   │   ├── App.jsx
│   │   ├── styles.css
│   │   └── components/
│   │       ├── AiSettingsModal.jsx
│   │       ├── AuthScreen.jsx
│   │       ├── CodeWorkbench.jsx
│   │       ├── CompareModal.jsx
│   │       ├── ResultsPanel.jsx
│   │       └── Sidebar.jsx
│   ├── package.json
│   └── vite.config.js                    # Proxies /api -> :8080 and builds to src/main/resources/static
└── src/
    ├── main/java/ACQAS/demo/
    │   ├── DemoApplication.java
    │   ├── controller/                   # AuthController, AnalysisController, GlobalExceptionHandler
    │   ├── dto/                          # AuthDtos, AnalysisDtos
    │   ├── entity/                       # User, UserSession, CodeAnalysis, AnalysisIssue, enums
    │   ├── repository/                   # JPA repositories
    │   ├── security/                     # SecurityConfig, TokenAuthFilter
    │   └── service/                      # AuthService, AiAnalysisService, AnalysisService, FallbackCodeAnalyzer, LanguageDetector
    ├── main/resources/
    │   ├── application.properties        # MySQL & AI configuration
    │   └── static/                       # Built React frontend served on http://localhost:8080
    └── test/
        ├── java/ACQAS/demo/
        └── resources/application.properties
```

---

## Prerequisites

- **Java 17+** (tested with Java 21 / 25)
- **MySQL 8** running on `localhost:3306`
- **Node.js & npm** (only needed if modifying/rebuilding the React frontend in `frontend/`)

---

## Getting Started

### 1. Configure MySQL

Update your MySQL credentials in `src/main/resources/application.properties` (or pass `MYSQL_USER` / `MYSQL_PASSWORD` environment variables). By default, ACQAS connects to:

```properties
spring.datasource.url=jdbc:mysql://localhost:3306/acqas?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
```

Hibernate (`spring.jpa.hibernate.ddl-auto=update`) creates the `acqas` database and tables (`users`, `user_sessions`, `code_analyses`, `analysis_issues`) automatically on startup. See `db/setup.sql` for sample MySQL Command Line Client queries.

### 2. (Optional) Configure an AI Provider

ACQAS works out of the box without any API key using its built-in analyzer. To enable external AI analysis, either:

- Set environment variables before starting the backend:
  - **Gemini**: `GEMINI_API_KEY=<your-key>` (optional `ACQAS_GEMINI_MODEL=gemini-3.8-flash`)
  - **OpenAI**: `OPENAI_API_KEY=<your-key>` (optional `ACQAS_OPENAI_MODEL=gpt-4o-mini`, `ACQAS_OPENAI_BASE_URL=https://api.openai.com/v1`)
- **Or** click **AI Engine** in the dashboard top bar after signing in to select a provider and enter an API key in your browser.

### 3. Run the Application

Run `DemoApplication` from IntelliJ IDEA, or start it from the project root:

```powershell
.\mvnw.cmd spring-boot:run
```

Then open **http://localhost:8080/** in your browser.

### 4. Frontend Development Mode (Optional)

If you want Vite hot-module reloading during UI development:

```powershell
cd frontend
npm install
npm run dev
```

Vite runs on **http://localhost:5173/** and proxies `/api/*` requests to `http://localhost:8080`. To bundle UI changes back into Spring Boot (`src/main/resources/static/`), run:

```powershell
npm run build
```

---

## Running Tests

Automated tests run against an in-memory H2 database in MySQL compatibility mode (`src/test/resources/application.properties`):

```powershell
.\mvnw.cmd test
```

---

## REST API Overview

| Method | Endpoint | Auth | Description |
| --- | --- | --- | --- |
| `GET` | `/api/health` | Public | Health check (`{"service":"ACQAS","status":"UP"}`) |
| `POST` | `/api/auth/register` | Public | Create a private account and return session token |
| `POST` | `/api/auth/login` | Public | Sign in with username/email and password |
| `POST` | `/api/auth/logout` | Bearer | Invalidate current session token |
| `GET` | `/api/auth/me` | Bearer | Get current signed-in user |
| `GET` | `/api/analyses` | Bearer | List saved analyses for current user |
| `POST` | `/api/analyses` | Bearer | Analyze pasted code and save result |
| `POST` | `/api/analyses/upload` | Bearer | Upload a file, analyze it, and save result |
| `GET` | `/api/analyses/{id}` | Bearer | Reopen a saved analysis with full code & issues |
| `DELETE` | `/api/analyses/{id}` | Bearer | Delete a saved analysis |
| `GET` | `/api/analyses/compare?baselineId=&currentId=` | Bearer | Compare two saved runs |

---

## Docker Deployment

ACQAS includes a multi-stage `Dockerfile` (builds the React bundle + Spring Boot JAR into a non-root JRE container) and a `compose.yaml` stack with MySQL 8.4:

```powershell
Copy-Item .env.example .env
docker compose up -d --build
```

Then open **http://localhost:8080/**. To pull a prebuilt image published by CI instead of building locally, set `ACQAS_IMAGE=ghcr.io/<owner>/<repo>:latest` in `.env` and run `docker compose pull && docker compose up -d`.

---

## CI/CD Pipeline (GitHub Actions)

The workflow in `.github/workflows/ci-cd.yml` automates testing, container builds, and releases:

- **Triggers**: Pushes to `main` / `master`, version tags (`v*`), pull requests targeting `main` / `master`, and manual `workflow_dispatch`.
- **`test-and-build`**: Installs frontend dependencies (`npm ci`), builds the React bundle (`npm run build`), runs `./mvnw -B clean verify` (unit + integration tests), and uploads Surefire reports and the packaged JAR artifact.
- **`docker`**: Validates `compose.yaml` and builds the multi-stage Docker image. On pushes and tags, logs into GitHub Container Registry (`ghcr.io`) using `GITHUB_TOKEN` and pushes tagged images (`latest`, branch name, `sha-*`, and semver tags).
- **`release`**: On version tags (`v*`, e.g. `git tag v1.0.0 && git push origin v1.0.0`), creates a GitHub Release with generated release notes and attaches the executable JAR.
