# E-Medical backend

Spring Boot REST API for the Medora / E-Medical website. It implements every API
the frontend calls, plus the prescription PDF and staff accounts.

## Quick start (nothing to install except Java 21+)

```powershell
.\mvnw.cmd spring-boot:test-run
```

This starts the API on `http://localhost:8080` with its own PostgreSQL and the
made-up demo people. The first start downloads the libraries. Data stays in the
`.devdb` folder; stop the server and delete that folder to start again.

| Role | Email (password for all: demo1234) |
| --- | --- |
| Patient | patient@demo.in |
| Doctor | doctor@demo.in |
| Lab staff | lab@demo.in |
| Pharmacist | pharmacy@demo.in |
| Admin | admin@demo.in |

To connect the website, copy `.env.example` to `.env.local` in the frontend, set
`NEXT_PUBLIC_API_MODE=real`, and restart `npm run dev`.

Run the tests with `.\mvnw.cmd test`. They also start their own PostgreSQL.

## Requirements

- Java 21 or newer
- PostgreSQL 15+ (only for a real installation, not for the quick start)

## Run with your own PostgreSQL

Create a PostgreSQL database and user (or adapt the connection settings below):

```sql
CREATE USER emedical WITH PASSWORD 'emedical_dev';
CREATE DATABASE emedical OWNER emedical;
```

In PowerShell, set the JWT secret to a random value of at least 32 bytes, then
start the API. `ADMIN_EMAIL` and `ADMIN_PASSWORD` create the first admin:

```powershell
$env:ADMIN_EMAIL = "you@example.com"
$env:ADMIN_PASSWORD = "choose-a-strong-one"
$bytes = New-Object byte[] 48
[Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
$env:JWT_SECRET = [Convert]::ToBase64String($bytes)
.\mvnw.cmd spring-boot:run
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
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | none | First admin account, created at startup if it does not exist |
| `PAYMENT_ENABLED` | `false` | Off: no bills are made and patients see no prices |
| `SYMPTOM_MATCHER` | `ml` | `ml`: machine learning model and word rules together. `rules`: word rules alone |
| `UPLOAD_DIR` | `uploads` | Folder for reports. Keep it outside any public folder |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM` | none | Mail server for reminders. Without `MAIL_HOST` reminders wait and are not sent |

Do not use the documented local database credentials or a development JWT secret
in a deployed environment. Configure secrets through the deployment platform.

## APIs

The full list, with the role each one needs, is in
`src/test/java/com/emedical/AdminAndAccessTest.java`. A test fails if an API is
missing from that list or lets in the wrong role. More than the first version of the frontend used:

- `GET /api/v1/prescriptions/{id}/pdf`: prescription as a PDF. Hindi text cannot be
  drawn, so it answers 422 and the user should use the print button.
- `POST /api/v1/account/password`: change your own password. Other logins of the account end.
- `PATCH /api/v1/admin/users/{id}/enabled`: disable or enable a staff or doctor account.
  It works at once: every request checks the account in the database.
- `POST /api/v1/admin/users/{id}/password`: set a new password for a staff member or doctor
  who forgot theirs.
- `GET /api/v1/admin/staff` and `POST /api/v1/admin/staff`: list and create lab,
  pharmacist and admin accounts, for example
  `{"fullName":"Lab Desk","email":"lab@example.com","password":"...","role":"LAB"}`.

- Ward beds: `/api/v1/admin/beds` lists and adds beds, `/api/v1/admin/admissions` admits a patient
  and `/api/v1/admin/admissions/{id}/discharge` ends the stay. Two unique indexes in the database
  stop two patients in one bed and one patient in two beds.

Errors use `{ "code": "...", "message": "...", "details": null }`.

## Symptom checker

A small model (logistic regression, written in plain Java) learns from the made-up sentences in
`src/main/resources/symptoms/examples.txt` every time the backend starts. It takes less than a second.
Nothing a patient writes is saved, used for learning or sent to another company.

- The model only ranks departments. Emergency warnings come from the fixed words in `symptom_rules`.
- If the model is not sure, the patient sees General Medicine and "We could not match your words".
- To teach it something, add lines to `examples.txt` and restart.
- `src/test/resources/symptoms/test-list.txt` has 97 symptom sentences the model never sees. On these the first
  suggestion is right for 81% (rules alone: 43%) and the right department is in the list for 92%.
  The same person wrote both lists, so expect a lower score with real patients.

## Good to know

- Medicine and blood stock start at 0. The pharmacist and the admin enter the real numbers.
- Vital limits, symptom words and the sentences in `src/main/resources/symptoms/examples.txt` are examples.
  A qualified doctor must review them before real use.
- The `demo` profile creates accounts with a public password. Never use it on a real server.
- Back up the database AND the upload folder every day, for example with Windows Task Scheduler:
  `pg_dump -U emedical -F c -f medora.dump emedical`
- Beds start empty too. The admin adds the real wards and beds.
