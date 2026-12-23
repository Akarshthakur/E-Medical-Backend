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

Set these as environment variables, or copy `.env.example` to `.env` and fill it in. Git ignores `.env`.
An environment variable wins over the file.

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
| `MAIL_REDIRECT_TO` | none | For testing: every reminder goes to this address. The quick start sends nothing without it |

Do not use the documented local database credentials or a development JWT secret
in a deployed environment. Configure secrets through the deployment platform.

## APIs

The full list, with the role each one needs, is in
`src/test/java/com/emedical/AdminAndAccessTest.java`. A test fails if an API is
missing from that list or lets in the wrong role. More than the first version of the frontend used:

- `GET /api/v1/prescriptions/{id}/pdf`: prescription as a PDF, for the Download PDF button. Hindi text
  cannot be drawn, so it answers 422 and the user should use the print button.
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

## Email reminders

Patients get an email 24 hours before a visit, if they booked earlier than that. To turn it on, copy
`.env.example` to `.env`, fill in the `MAIL_` lines and restart. The file explains how to get a Gmail
app password. To try it with the quick start, also set `MAIL_REDIRECT_TO` to your own address and book
a visit a little more than 24 hours ahead. The backend checks for due reminders every 5 minutes.

## Daily backup

`scripts/backup.ps1` saves the database and the uploaded files in `backups`, and deletes backups older
than 14 days. It needs `pg_dump`, which comes with PostgreSQL, and reads the same settings as the backend.
It is for your own PostgreSQL, not for the made-up data of the quick start.

```powershell
powershell -ExecutionPolicy Bypass -File scripts\backup.ps1 -BackupDir D:\medora-backups
```

To run it every night at 2:00, put the settings in `.env` and run this once in the backend folder:

```powershell
$run = New-ScheduledTaskAction -Execute powershell.exe -Argument "-NoProfile -ExecutionPolicy Bypass -File `"$PWD\scripts\backup.ps1`" -BackupDir D:\medora-backups"
$when = New-ScheduledTaskTrigger -Daily -At 2am
$late = New-ScheduledTaskSettingsSet -StartWhenAvailable
Register-ScheduledTask -TaskName "Medora backup" -Action $run -Trigger $when -Settings $late
```

Windows runs it only while you are logged in, and after a missed night as soon as it can. The backups hold
patient data: keep them private, and keep a copy on another disk.

To restore, stop the backend, make a new empty database, then unzip the uploads into `UPLOAD_DIR`:

```powershell
createdb -U postgres -O emedical emedical_restored
pg_restore -U emedical -d emedical_restored --no-owner --exit-on-error medora-DATE.dump
```

## Good to know

- Medicine and blood stock start at 0. The pharmacist and the admin enter the real numbers.
- Vital limits, symptom words and the sentences in `src/main/resources/symptoms/examples.txt` are examples.
  A qualified doctor must review them before real use.
- The `demo` profile creates accounts with a public password. Never use it on a real server.
- Beds start empty too. The admin adds the real wards and beds.
