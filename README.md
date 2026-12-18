# CareQueue

Clinic queue, appointment scheduling, and operations platform.

## Project Structure

```text
carequeue/
├── .github/workflows/ci.yml        # GitHub Actions CI (backend + frontend)
├── backend/                        # Spring Boot 3.5 (Java 21, Maven, PostgreSQL, Flyway)
│   ├── Dockerfile
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/carequeue/
│       ├── main/resources/db/migration/
│       └── test/java/com/carequeue/
├── frontend/                       # React 19 + Vite (pure JSX/JS) + Nginx
│   ├── Dockerfile
│   ├── index.html
│   ├── nginx.conf
│   ├── package.json
│   ├── vite.config.js
│   └── src/
│       ├── api/
│       ├── auth/
│       ├── components/
│       ├── pages/
│       ├── routes/
│       └── styles/
├── .env.example
├── .gitignore
└── docker-compose.yml
```

## Quick Start (Docker Compose)

1. Copy environment variables and set a real `JWT_SECRET` (≥ 32 bytes):
   ```bash
   cp .env.example .env
   openssl rand -base64 48 | tr -d '\n'
   ```
2. Start the full stack:
   ```bash
   docker compose up --build -d
   docker compose ps
   ```
3. Open:
   - Frontend: `http://localhost:3000`
   - Backend API: `http://localhost:8080/api/v1`
   - Health check: `http://localhost:8080/actuator/health`

## Hybrid Local Development

```bash
# Terminal 1: Database only
docker compose up -d postgres

# Terminal 2: Backend (with root .env loaded)
set -a && source .env && set +a
cd backend && mvn spring-boot:run -Dspring-boot.run.profiles=local

# Terminal 3: Frontend (Vite dev server)
cd frontend && npm install && npm run dev
```
