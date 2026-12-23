# E-Medical backend

Spring Boot REST API foundation for the E-Medical frontend. This first increment
implements registration/login with JWT, role-based authorization, and department
discovery. The PostgreSQL migration establishes the initial domain schema; the
remaining feature APIs are not implemented yet.

## Requirements

- Java 21 or newer
- Maven 3.9+
- PostgreSQL 15+

## Run locally

Create a PostgreSQL database and user (or adapt the connection settings below):

```sql
CREATE USER emedical WITH PASSWORD 'emedical_dev';
CREATE DATABASE emedical OWNER emedical;
```

In PowerShell, set the JWT secret to a random value of at least 32 bytes, then
start the API:

```powershell
$env:JWT_SECRET = [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(48))
mvn spring-boot:run
```

The API listens on `http://localhost:8080`; Flyway applies the schema on startup.
The frontend can connect using its existing `.env.example` values with
`NEXT_PUBLIC_API_MODE=real` and `NEXT_PUBLIC_API_URL=http://localhost:8080/api/v1`.

### Configuration

| Variable | Default | Description |
| --- | --- | --- |
| `DB_URL` | `jdbc:postgresql://localhost:5432/emedical` | PostgreSQL JDBC URL |
| `DB_USERNAME` | `emedical` | Database user |
| `DB_PASSWORD` | `emedical_dev` | Local development password; replace outside local development |
| `JWT_SECRET` | none | Required signing secret, at least 32 bytes |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:3000` | Comma-separated frontend origins |

Do not use the documented local database credentials or a development JWT secret
in a deployed environment. Configure secrets through the deployment platform.

## Implemented endpoints

- `POST /api/v1/auth/register` — create a patient or unverified doctor account
- `POST /api/v1/auth/login` — authenticate and return a 30-minute JWT
- `GET /api/v1/departments` — public list used by registration

Protected API errors use `{ "code": "...", "message": "...", "details": null }`.

## Current milestone

Authentication and persistence are the foundation for the domain APIs described
in `LLD_E-Medical_System.pdf` and the frontend contract in
`E-Medical-Frontend/e-medical-frontend/README.md`. Appointment booking,
patient records, prescriptions, lab, pharmacy, billing, and admin APIs remain
follow-up implementation work. The app deliberately does not seed demo
credentials or patient data into the real database.
