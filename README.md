# NarsiConnect

NarsiConnect is a Java (Spring Boot) + React chat app.

## Local development

### Backend
```bash
cd backend
mvn spring-boot:run
```
Runs on `http://localhost:8080` with a local H2 file DB by default (`./data/narsiconnect`).

### Frontend
```bash
cd frontend
npm install
npm run dev
```
Runs on `http://localhost:5173`. Set `VITE_API_URL` in `frontend/.env` (defaults to `http://localhost:8080`).

## Cloud deployment (Neon + Render + Vercel)

### 1) Neon (PostgreSQL)
Create a Neon Postgres database and copy the connection details.

### 2) Render (backend, Docker)
Deploy the `backend/` directory as a Docker web service.

Environment variables (required):
- `SPRING_DATASOURCE_URL` = `jdbc:postgresql://<neon-host>/<db>?sslmode=require`
- `SPRING_DATASOURCE_USERNAME` = `<neon-user>`
- `SPRING_DATASOURCE_PASSWORD` = `<neon-password>`
- `JWT_SECRET` = a long random secret
- `ADMIN_HANDLE` = admin email/handle
- `ADMIN_PASSWORD` = admin password
- `FRONTEND_URL` = your Vercel URL (comma-separated if multiple, e.g. `https://your-app.vercel.app`)
- `H2_CONSOLE` = `false`

Notes:
- Render injects `PORT`; the app uses `server.port=${PORT:8080}`.
- The Docker image activates Spring's `prod` profile, which requires the three datasource variables above and configures PostgreSQL. Running locally without that profile continues to use H2.
- HikariCP is configured with timeouts/keepalive suitable for Neon serverless cold starts.
- Uploads are stored on local disk (`UPLOAD_DIR`); for production durability use object storage (S3/R2/etc.) or a persistent disk.

### 3) Vercel (frontend)
Deploy the `frontend/` directory.

Environment variable:
- `VITE_API_URL` = your Render backend URL, e.g. `https://narsiconnect-api.onrender.com`

`frontend/vercel.json` includes an SPA rewrite so React Router refreshes work.
