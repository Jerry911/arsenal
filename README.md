# Arsenal

**Free and open source weapon and licence manager for Belgian sport shooters and shooting ranges.**

> 🇳🇱 Beheer je wapens, wapenvergunningen en sportschutterslicentie, krijg herinneringen voor vervaldata en genereer je model 4-aanvraag als PDF.
> 🇫🇷 Gérez vos armes, autorisations et licence de tireur sportif, recevez des rappels d'expiration et générez votre demande modèle 4 en PDF.

Arsenal runs as a web application (Docker), as a desktop application (Windows, macOS, Linux) or
as a plain Java program. One installation can serve a single shooter, a family, or a whole
shooting range with hundreds of members.

![Model 4 wizard](docs/screenshots/model4-wizard.png)

---

## Contents

- [Features](#features)
- [Quick start](#quick-start)
  - [Docker](#docker)
  - [Desktop application](#desktop-application-windows-macos-linux)
  - [From source](#from-source)
- [First run: the setup key](#first-run-the-setup-key)
- [Configuration](#configuration)
- [Model 4 requests and province forms](#model-4-requests-and-province-forms)
- [Shooting range mode](#shooting-range-mode)
- [Privacy and GDPR](#privacy-and-gdpr)
- [Backups](#backups)
- [Development](#development)
- [Tech stack](#tech-stack)
- [Disclaimer](#disclaimer)
- [License](#license)

---

## Features

**For shooters**

- **Weapons inventory**: make, model, calibre, serial number, capacity, barrel length, legal basis
  (Model 4, sport shooter licence, hunting permit…), status (planned → applied → owned → transferred).
- **Licences and documents**: Model 4, sport shooter licence (definitive and provisional), hunting permit,
  European firearms pass, Model 9, club membership, medical certificate. Shows what is valid, expiring or expired.
- **E-mail reminders** 90, 30 and 7 days before a document expires (when SMTP is configured).
- **Model 4 wizard**: your profile is filled in automatically; you only add the weapon(s), the legitimate reason,
  where the weapon comes from and which documents you attach. Arsenal produces a PDF ready to sign:
  - in the **official province form**, if an administrator uploaded and mapped it, or
  - in Arsenal's own complete Model 4 layout, in Dutch or French depending on the province.
- Request history with status (generated, submitted, approved, refused), and "reuse" to start from an earlier request.
- Interface in **Dutch, French and English**.

**For shooting ranges and clubs** (optional *range mode*)

- Members **check in and out** themselves (phone at the entrance) or at the **front desk**.
- The front desk sees who is present and whether each member has a **valid shooting licence**.
- **Visitor register export (CSV)** with date, name, date of birth, address and licence shown.
- **E-mail members**: newsletter (opt-in), important notices (all members), people present now, or members whose licence expires soon.
- Old visits are deleted automatically after a configurable period.

**For everyone**

- Multi-user, with roles: **user**, **range staff**, **administrator**. Users only ever see and edit their own data.
- **GDPR**: data export (JSON), account deletion, explicit consent, encryption of sensitive fields, data minimisation (see below).
- Runs anywhere: Docker image for amd64 and arm64 (Raspberry Pi), native apps that bundle their own Java runtime.

| | |
|---|---|
| ![Generated Model 4](docs/screenshots/model4-pdf.png) | ![Range front desk](docs/screenshots/range-desk.png) |

---

## Quick start

### Docker

```bash
docker run -d --name arsenal -p 8080:8080 -v arsenal-data:/data ghcr.io/pleysje/arsenal:latest
docker logs arsenal        # shows the setup key, see below
```

Open <http://localhost:8080>. To use another port, change the left side: `-p 80:8080`.

With Docker Compose (recommended, the file documents all options):

```bash
docker compose up -d
docker compose logs arsenal
```

A PostgreSQL variant is in [`docker-compose.postgres.yml`](docker-compose.postgres.yml). The built-in H2
database is fine for a single shooter and for most clubs.

Build the image yourself instead of pulling it: `docker build -t arsenal .`

**Access from anywhere.** Arsenal listens on the port you publish. To reach it from outside your
network, forward that port on your router, or better, put it behind a reverse proxy with HTTPS
(Caddy, Traefik, nginx, Cloudflare Tunnel…) and set `ARSENAL_PUBLIC_URL` and `ARSENAL_SECURE_COOKIES=true`.
Never expose it to the internet without HTTPS: it holds identity data.

### Desktop application (Windows, macOS, Linux)

Download the file for your system from the [releases](../../releases) page:

| System | File | How to run |
|---|---|---|
| Windows | `arsenal-x.y.z-windows-x64.zip` | Unzip, run `Arsenal\Arsenal.exe` |
| macOS | `Arsenal-x.y.z.dmg` or `arsenal-x.y.z-macos-arm64.zip` | Open, drag to Applications |
| Linux | `arsenal_x.y.z-1_amd64.deb` or `arsenal-x.y.z-linux-x86_64.tar.gz` | `sudo apt install ./arsenal_*.deb`, or unpack and run `Arsenal/bin/Arsenal` |

No Java installation is needed: the runtime is included. The desktop version:

- only listens on `127.0.0.1` (not reachable from other computers),
- opens your browser automatically, and on the first start fills in the setup key for you,
- stores its data in `~/.arsenal` (Windows: `C:\Users\<you>\.arsenal`).

The builds are not code-signed. On macOS, right-click → *Open* the first time; on Windows, click
*More info → Run anyway* in SmartScreen.

To build them yourself, run `./packaging/build-native.sh` (Linux/macOS) or `.\packaging\build-native.ps1`
(Windows) **on that operating system**. jpackage cannot cross-compile, which is why the
[release workflow](.github/workflows/release.yml) builds on Windows, macOS and Linux runners.

### From source

Requirements: JDK 25, Maven 3.9+, Node.js 22+.

```bash
mvn -f backend/pom.xml package        # builds the React app and the Spring Boot jar, runs the tests
java -jar backend/target/arsenal.jar
```

---

## First run: the setup key

As long as no administrator exists, Arsenal prints a one-time **setup key** on the console at start-up:

```
==================================================================
  ARSENAL - FIRST RUN SETUP
  No administrator account exists yet.

  Open http://localhost:8080/setup and enter this setup key:

        7KQM-3XRT-H9PA-2CWE

  The key stays valid until the administrator account is created.
  A new key is generated on every restart until then.
==================================================================
```

- Docker: `docker logs arsenal` (or `docker compose logs arsenal`).
- The key is printed to the console only, not to the log file. Only someone with access to the server console can claim the installation.
- After 10 wrong attempts a new key is generated and printed.
- During setup you choose **personal use** or **shooting range** mode (you can change this later under *Settings*).

---

## Configuration

All settings are environment variables (or `--arsenal.xyz=` / `--server.port=` arguments).

| Variable | Default | Description |
|---|---|---|
| `ARSENAL_PORT` | `8080` | HTTP port |
| `ARSENAL_DATA_DIR` | `~/.arsenal` (Docker: `/data`) | Database, encryption key, logs |
| `ARSENAL_PUBLIC_URL` | `http://localhost:8080` | Address users use; shown in e-mails and the setup banner |
| `ARSENAL_SECURE_COOKIES` | `false` | Set `true` when served over HTTPS |
| `ARSENAL_ENCRYPTION_KEY` | *(generated)* | Base64 32-byte AES key. If empty, one is generated in `<data dir>/secret.key` |
| `ARSENAL_DB_URL` | H2 file in the data dir | e.g. `jdbc:postgresql://db:5432/arsenal` |
| `ARSENAL_DB_USER` / `ARSENAL_DB_PASSWORD` | `arsenal` / `arsenal` | Database credentials |
| `ARSENAL_SMTP_HOST` | *(empty: no e-mail)* | SMTP server for reminders and range e-mails |
| `ARSENAL_SMTP_PORT` | `587` | |
| `ARSENAL_SMTP_USER` / `ARSENAL_SMTP_PASSWORD` | | |
| `ARSENAL_SMTP_STARTTLS` | `true` | |
| `ARSENAL_MAIL_FROM` | `arsenal@localhost` | Sender, e.g. `Arsenal <noreply@myclub.be>` |
| `ARSENAL_REMINDER_DAYS` | `90,30,7` | When expiry reminders are sent |

Instance settings (range mode, open registration, range name and contact details, retention period)
are changed in the web interface under **Administration → Settings**.

Health check: `GET /actuator/health`.

---

## Model 4 requests and province forms

A Model 4 application ("aanvraag tot het verkrijgen van een vergunning tot het voorhanden hebben van een
vuurwapen" / "demande d'autorisation de détention") goes to the **governor of the province where you live**;
in Brussels to the **Hoge Ambtenaar / Haut Fonctionnaire**. Each of them publishes its own form.

Arsenal handles this in two ways:

1. **Official form (preferred).** An administrator uploads the province's *fillable* PDF under
   **Administration → Province forms** and links each PDF field to an Arsenal data key
   (applicant name, national register number, weapon 1 calibre, reason check boxes…).
   Arsenal suggests most links automatically from the field names (NL and FR), and **Test with sample data**
   shows the result. Mappings can be exported and imported, so clubs can share them. See [`templates/`](templates/).

   ![Mapping editor](docs/screenshots/province-form-mapping.png)

2. **Arsenal layout (fallback).** Without an uploaded form, Arsenal generates a complete, clean Model 4 document
   with all the information the forms ask for (identity, weapons table, legitimate reason, origin, licences,
   attachments, declaration and signature box), in Dutch for Flemish provinces, French for Walloon provinces,
   and the user's choice for Brussels. The administrator can add the postal address of each weapons service.

Your province may only accept its own form. Always check the PDF before signing it.

PDFs that are scanned or not fillable cannot be filled automatically; use the Arsenal layout for those provinces.

---

## Shooting range mode

Enable it during setup or under **Administration → Settings**. Then:

- Give front-desk volunteers the **Range staff** role (Administration → Users). Administrators have it automatically.
- When registering, members agree to share their contact details and shooting licences with the range.
  Members who registered earlier are asked on the *Range* page. Without that consent a member is invisible to staff
  and cannot check in.
- **Front desk** (`/staff`): who is present, find a member, check in/out with an optional lane number, licence status
  at a glance, export the visitor register for a period.
- **E-mail members** (`/staff/email`): needs SMTP. Each member gets an individual e-mail (addresses are never
  shared), with the range e-mail as reply-to.
- Visits older than the retention period (default 60 months) are deleted every night.

Members see their own visits under *Range*. Staff never see weapons, national register numbers or Model 4 requests.

---

## Privacy and GDPR

Arsenal is built to be GDPR compliant, but **the organisation running it is the data controller**.
Fill in the range name, address and a privacy contact under *Settings*; the built-in privacy statement
(`/privacy`, NL/FR/EN) uses them.

| GDPR principle | How Arsenal implements it |
|---|---|
| Access & portability (art. 15, 20) | *My details → Download my data*: complete JSON export |
| Erasure (art. 17) | *My details → Delete account*: deletes the account, weapons, documents, requests and visits |
| Rectification (art. 16) | Users edit all their own data |
| Consent (art. 6–7) | Explicit privacy consent; separate, withdrawable consent for sharing with a range |
| Data minimisation (art. 5) | Admins see only name/e-mail/role; range staff only contact details, licences and visits |
| Storage limitation (art. 5) | Automatic deletion of old visits; account data kept until the user deletes it |
| Security (art. 32) | AES-256-GCM encryption of national number, serial numbers and requests; bcrypt passwords; CSRF; strict session handling (see [SECURITY.md](SECURITY.md)) |
| No third parties | No analytics, trackers, CDNs or external fonts. Everything is served by your own installation |

---

## Backups

Back up the whole data directory (`/data` in Docker, `~/.arsenal` on desktop). It holds:

- `db/`: the H2 database (or back up your PostgreSQL database),
- `secret.key`: **the encryption key; without it the encrypted fields cannot be read**,
- `logs/`.

```bash
docker run --rm -v arsenal-data:/data -v "$PWD":/backup alpine tar czf /backup/arsenal-backup.tgz -C /data .
```

For a consistent H2 backup, stop the container first (`docker stop arsenal`).

---

## Development

```bash
# terminal 1 - backend on :8080 (skip the npm build for speed)
mvn -f backend/pom.xml -DskipFrontend=true spring-boot:run

# terminal 2 - frontend with hot reload on :5173 (proxies /api to :8080)
cd frontend && npm install && npm run dev
```

Tests: `mvn -f backend/pom.xml -DskipFrontend=true test`. They cover PDF generation, form filling, national
register number validation, CSRF, and end-to-end isolation between users.

Project layout:

```
backend/     Spring Boot application (com.pleysje)
  config/    properties          domain/   JPA entities and enums
  security/  Spring Security, encryption, current user
  service/   business logic       pdf/      Model 4 data, built-in PDF, AcroForm filling
  web/       REST controllers     resources/db/migration  Flyway SQL
frontend/    React + TypeScript + Vite (src/pages, src/i18n.tsx for NL/FR/EN)
packaging/   jpackage scripts and icons for the desktop apps
templates/   shared province form mappings
```

Translations live in [`frontend/src/i18n.tsx`](frontend/src/i18n.tsx) (UI) and
[`backend/.../pdf/Labels.java`](backend/src/main/java/com/pleysje/pdf/Labels.java) (PDF).
TypeScript fails the build if a key is missing in one of the languages.

Contributions are welcome, especially province form mappings, German translations (German-speaking Community)
and corrections to the legal terminology.

---

## Tech stack

| Part | Version |
|---|---|
| Java | 25 (LTS) |
| Spring Boot | 4.2.0 (Spring Framework 7, Spring Security 7, Hibernate 7, Jackson 3) |
| Database | H2 (embedded) or PostgreSQL, migrations with Flyway |
| PDF | Apache PDFBox 3.0.8 |
| Frontend | React 19.3, React Router 8.5, TypeScript 7, Vite 8 |
| Packaging | Docker (Temurin 25 JRE, Alpine), jpackage |

---

## Disclaimer

Arsenal is a private, community project. It is **not** an official application of the Belgian federal government,
the provinces or the communities, and it does not submit anything for you. Legislation (Wapenwet / Loi sur les armes
of 8 June 2006 and its royal decrees) and forms change; always verify with your governor's weapons service,
your federation or a specialised lawyer. No warranty, see the license.

## License

[GNU General Public License v3.0 or later](LICENSE). You may use, study, share and modify Arsenal; distributed
modified versions must remain free under the same license.
