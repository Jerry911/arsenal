# Arsenal

**Free and open source weapon and licence manager for Belgian sport shooters, hunters and shooting ranges.**

> 🇳🇱 Beheer je wapens, vergunningen, munitie en schietboekje, en genereer je model 4, model 9 en Europese vuurwapenpas als PDF.
> 🇫🇷 Gérez vos armes, autorisations, munitions et carnet de tir, et générez vos modèles 4 et 9 et votre carte européenne en PDF.

## Free. Really.

Arsenal costs **nothing**, today and later:

- **no licence key**, no activation, no "trial period" that runs out after a week;
- **no subscription**: not monthly, not yearly, no "lifetime" price either: it is simply €0;
- **no device lock**: install it on as many computers, laptops, servers and Raspberry Pis as you like;
- **no account with us**: there is no "us". Arsenal runs on your own computer or your club's server, and your data never leaves it;
- **your data is yours**: export everything at any time (ZIP with photos and documents) and import it anywhere else;
- **it cannot be taken away**: the source code is published under the GPL-3.0. Nobody can turn this into a paid product
  and lock you out; if the project ever stops, anyone can continue it.

If Arsenal helps you, the best way to say thanks is to share a province form mapping, report a bug or translate a few
lines. See [Development](#development).

![Model 4 wizard](docs/screenshots/model4-wizard.png)

---

## Contents

- [Free. Really.](#free-really)
- [Features](#features)
- [Quick start](#quick-start)
  - [Docker](#docker)
  - [Desktop application](#desktop-application-windows-macos-linux)
  - [From source](#from-source)
- [First run: the setup key](#first-run-the-setup-key)
- [Configuration](#configuration)
- [Model 4 requests and province forms](#model-4-requests-and-province-forms)
- [Model 9 and European firearms pass](#model-9-and-european-firearms-pass)
- [Shooting log and practice exam](#shooting-log-and-practice-exam)
- [Noticeboard](#noticeboard)
- [Shooting range mode](#shooting-range-mode)
- [Privacy and GDPR](#privacy-and-gdpr)
- [Backups and moving to another computer](#backups-and-moving-to-another-computer)
- [Development](#development)
  - [Tests](#tests)
- [Tech stack](#tech-stack)
- [Disclaimer](#disclaimer)
- [License](#license)

---

## Features

**Weapons and documents**

- **Weapons inventory**: make, model, calibre, serial number, capacity, barrel length, classification (EU category A/B/C,
  freely available, deactivated, historical), folding stock, conversion, legal basis, status
  (planned → applied → owned → transferred), purchase and sale details.
- **Up to 12 photos per weapon** plus documents (invoice, proof-house certificate, insurance) and links. Stored encrypted.
- **Import your existing list** from Excel (.xlsx/.xls) or CSV: columns are recognised in Dutch, French and English,
  and you see a preview before anything is saved.
- **Licences and documents**: Model 4, sport shooter licence (with its weapon categories A–E), provisional licence,
  hunting permit, European firearms pass, Model 9, club membership, medical certificate. Each can have its own scans.
- **E-mail reminders** 90, 30 and 7 days before something expires (when SMTP is configured).

**Forms (PDF, ready to sign)**

- **Model 4** wizard: your profile is filled in automatically; you add the weapon(s), the legitimate reason, the origin
  and the attachments. Optionally with **your signature** and the **declarations of your adult cohabitants**
  (with their signatures), generated for you.
- **Model 9** (transfer to a hunter or sport shooter), in three copies per weapon; your weapon list is updated.
- **European firearms pass**: new application, adding/removing weapons, or renewal.
- Every form in the **official province PDF** (uploaded and mapped once by an administrator) or in Arsenal's own complete
  layout, in Dutch or French depending on the province.

**At the range**

- **Shooting log** (sportschuttersboekje) that checks the yearly rules: 12 signed sessions over at least 2 quarters,
  counted from the licence anniversary, one session per day, one weapon category. Shows when to request the renewal.
- **Practice exam** for the sport shooter licence theory test: 15 questions, 20 minutes, pass mark 9/15, exam or practice
  mode, no repeats until you have seen every question. Includes the 196 FROS questions. Works without an account.
- **Ammunition**: factory ammunition and reloaded batches, stock per calibre, "use" after a session.
- **Reloading**: components (powder, primers, bullets, cases) and a personal reloading list; loading a batch takes the
  components out of stock (powder by charge weight).

**Community** (can be switched off)

- **Noticeboard** with photos, **messages** between users (e-mail addresses stay hidden), and a **wishlist** that tells
  you (in the app and by e-mail) when a matching item is posted.

**For shooting ranges and clubs** (optional *range mode*)

- Members **check in and out** themselves or at the **front desk**; every visit is added to the member's shooting log,
  signed automatically when staff registered it.
- The front desk sees who is present and whether each member has a **valid shooting licence**.
- **Visitor register export (CSV)**, **e-mails to members**, automatic deletion of old visits.

**For everyone**

- Multi-user with roles: **user**, **range staff**, **administrator**. Users only ever see and edit their own data.
- **Family members** with signatures, for forms that need them.
- **GDPR**: full export, account deletion, explicit consent, encryption of sensitive data (see below).
- **Backup** in one click (administrators) and **moving all your data** to another installation (everyone).
- Interface in **Dutch, French and English**; works on phones.
- Runs anywhere: Docker image for amd64 and arm64 (Raspberry Pi), native apps for Windows, macOS and Linux.

| | |
|---|---|
| ![Photos and documents](docs/screenshots/weapon-photos.png) | ![Shooting log](docs/screenshots/shooting-log.png) |
| ![Noticeboard](docs/screenshots/noticeboard.png) | ![Practice exam](docs/screenshots/practice-exam.png) |
| ![Model 9 PDF](docs/screenshots/model9-pdf.png) | ![Range front desk](docs/screenshots/range-desk.png) |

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

Build the image yourself instead of pulling it: `./docker-build.sh` makes `arsenal:<version>`, `arsenal:<major.minor>` and `arsenal:latest` from the version in `backend/pom.xml` (extra arguments such as `--no-cache` go to `docker build`; `IMAGE=registry.example.be/arsenal ./docker-build.sh` for another name). `docker compose up -d` then runs `arsenal:latest`.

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
[release workflow](.github/workflows/release.yml) builds on Windows, macOS and Linux runners. See [Releasing](#releasing).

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
| `ARSENAL_SETUP_KEY` | *(random)* | Fixed first-run setup key (at least 12 characters) for automated deployments; normally leave empty and use the key printed in the log |

Instance settings (range mode, open registration, range name and contact details, retention period)
are changed in the web interface under **Administration → Settings**.

Health check: `GET /actuator/health`.

---

## Model 4 requests and province forms

A Model 4 application ("aanvraag tot het verkrijgen van een vergunning tot het voorhanden hebben van een
vuurwapen" / "demande d'autorisation de détention") goes to the **governor of the province where you live**;
in Brussels to the **Hoge Ambtenaar / Haut Fonctionnaire**. Each of them publishes its own form.

Arsenal handles this in three ways:

1. **Official form, included.** Arsenal ships the official Model 4 form of **Antwerpen, Limburg, Oost-Vlaanderen,
   Vlaams-Brabant and West-Vlaanderen** (versions of November 2026) with every field already linked. Nothing to set
   up: a member in Gent gets the Oost-Vlaanderen form, filled in with their identity, the weapon(s), the reason,
   the seller, the other weapons they keep at home (from the inventory) and the household members they chose.
   - Forms that only have room for one weapon get the weapon pages repeated for every further weapon.
   - Limburg, Vlaams-Brabant and Oost-Vlaanderen publish flat PDFs (or a Word file); Arsenal adds the form fields
     itself, so the original document stays untouched.
   - The included forms and how to update them are described in [`tools/forms/`](tools/forms/README.md).

2. **Official form, your own.** For the other provinces, or when a province publishes a new version, an
   administrator uploads the *fillable* PDF under **Administration → Province forms** and links each PDF field to
   an Arsenal data key. Arsenal suggests most links from the field names (NL and FR), and **Test with sample data**
   shows the result. Mappings can be exported and imported, so clubs can share them. See [`templates/`](templates/).

   The included forms use the same mapping, so an administrator can adjust them too if something is off. Changes are
   kept when Arsenal is updated, and **Reset to the included form** brings back the original.

   ![Mapping editor](docs/screenshots/province-form-mapping.png)

3. **Arsenal layout (fallback).** Without a form, Arsenal generates a complete, clean Model 4 document
   with all the information the forms ask for (identity, weapons table, legitimate reason, origin, licences,
   attachments, declaration and signature box), in Dutch for Flemish provinces, French for Walloon provinces,
   and the user's choice for Brussels. The administrator can add the postal address of each weapons service.
   Members can also choose this layout for a single request.

A mapping is usually one data key (`applicant.lastName`), but can also be fixed text (`=Gent`), the first filled
of several keys (`applicant.mobile|applicant.phone`), a translation for list boxes
(`inventory1.categoryCode[PISTOL=P;REVOLVER=R]`) or a condition
(`reason.is.PASSIVE_POSSESSION ? weapon1.summary`). The editor explains this next to the fields.

Your province may only accept its own form. Always check the PDF before signing it.

---

## Model 9 and European firearms pass

**Model 9** ("bericht van overdracht" / "avis de cession") is used when a weapon is transferred to a sport shooter or
hunter who may acquire it without a Model 4. Choose whether you give or receive the weapon, fill in the other party
and the acquirer's licence, and pick the weapon(s). Arsenal prints three copies per weapon (governor, acquirer,
transferor) and, if you want, marks the weapon as transferred (or adds it to your list when you receive it).

The **European firearms pass** wizard prepares a first application, a change (weapons to add or remove) or a renewal,
with the list of documents to attach.

Like the Model 4, both use the province's official PDF when an administrator has uploaded and mapped it
(*Administration → Province forms*, tabs *Model 9* and *European firearms pass*); otherwise Arsenal's own layout.
A PDF field can be mapped to *your signature*, which then appears as an image on the form.

---

## Shooting log and practice exam

The **shooting log** follows the rules of the Flemish sport shooter decree as published by the federations:
at least **12 sessions** per licence year, spread over at least **2 quarters**, counted from the **anniversary** of the
licence (enter its issue date), **one valid session per day** in **one weapon category** of the licence, **signed** by a
club official. Arsenal shows your progress, which sessions do not count yet (unsigned), and the window to request the
yearly validation (from two months to one month before the anniversary). In Wallonia and Brussels other rules may
apply. The log helps you keep track; it does not replace the official log book.

The **practice exam** (`/exam`) is public: no account needed, so a club can share the link. Questions are loaded from
JSON files in [`backend/src/main/resources/exam/`](backend/src/main/resources/exam/) or `<data dir>/exam/`. The bundled
list contains the 196 questions of the FROS question list (2022). The questions are the work of FROS; Arsenal is not
affiliated with any federation. Lists of other federations (e.g. VSK) can be added in the same format.

---

## Noticeboard

Users of the same installation can post items for sale with photos, contact each other through messages (e-mail
addresses are never shown; sellers appear as first name and initial), and keep a wishlist: a new listing that matches is
flagged in the menu and, if wanted, e-mailed. Administrators can switch the whole feature off under *Settings*.

For items that require a licence (weapons, licence-bound parts) Arsenal shows that the transfer must go through a
licensed dealer or the legal forms. The buyer and seller remain responsible for respecting the law.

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
| Access & portability (art. 15, 20) | *My details*: complete export as JSON, or as ZIP with all photos and documents, importable in any other Arsenal installation |
| Erasure (art. 17) | *My details → Delete account*: deletes the account and everything linked to it: weapons, documents, photos, forms, ammunition, shooting log, family members, listings, messages and visits |
| Rectification (art. 16) | Users edit all their own data |
| Consent (art. 6–7) | Explicit privacy consent; separate, withdrawable consent for sharing with a range |
| Data minimisation (art. 5) | Admins see only name/e-mail/role; range staff only contact details, licences and visits |
| Storage limitation (art. 5) | Automatic deletion of old visits; account data kept until the user deletes it |
| Security (art. 32) | AES-256-GCM encryption of national register numbers, serial numbers, licence numbers, forms, photos, documents and signatures; bcrypt passwords; CSRF; strict session handling (see [SECURITY.md](SECURITY.md)) |
| No third parties | No analytics, trackers, CDNs or external fonts. Everything is served by your own installation |

---

## Backups and moving to another computer

**Administrators: one-click backup.** *Administration → Settings → Download backup* gives a ZIP with the database and the
encryption key, plus restore instructions. Keep it safe: anyone with this file can read all data. (With PostgreSQL, use
`pg_dump` instead and keep a copy of the key.)

**Everyone: take your data with you.** *My details → Download everything (ZIP)* exports all your data with photos and
documents. In another Arsenal installation (a new computer, the club's server, a friend's Raspberry Pi), *My details →
Import* adds it all to your account. There is no limit on how many installations you use.

**Manual backup** of a whole installation: copy the data directory (`/data` in Docker, `~/.arsenal` on desktop). It
holds `db/` (the H2 database), `secret.key` (**the encryption key: without it the encrypted data cannot be read**) and
`logs/`.

```bash
docker stop arsenal
docker run --rm -v arsenal-data:/data -v "$PWD":/backup alpine tar czf /backup/arsenal-backup.tgz -C /data .
docker start arsenal
```

---

## Development

```bash
# terminal 1 - backend on :8080 (skip the npm build for speed)
mvn -f backend/pom.xml -DskipFrontend=true spring-boot:run

# terminal 2 - frontend with hot reload on :5173 (proxies /api to :8080)
cd frontend && npm install && npm run dev
```

### Tests

There are four suites. Every push and pull request runs all of them in CI, and a release is only published when
they all pass.

| Suite | Where | What it covers | Run |
|---|---|---|---|
| Backend unit | `backend/src/test/java` | PDF layouts and template filling, national register number check, CSV/Excel import, shooting log rules, reminders, encryption, upload checks | `mvn -f backend/pom.xml -DskipFrontend test` |
| Backend integration | `backend/src/test/java/.../it` | The whole application over HTTP with a real database: setup key, login lockout, CSRF, isolation between users, forms, range check-in, noticeboard, GDPR export/delete, backups | (same command) |
| Frontend unit | `frontend/src/**/*.test.tsx` | Components and pages with a mocked API (Vitest + Testing Library); translations complete in NL/FR/EN | `cd frontend && npm test` |
| End-to-end | `frontend/e2e` | Real browser against the packaged jar on an empty data directory: first-run setup, registration and login, weapons with photos and import, Model 4 wizard and PDF, range check-in and staff desk, shooting log, noticeboard and messages, practice exam, data export and account deletion, phone layout | `cd frontend && npm run e2e` |

`mvn -f backend/pom.xml verify` runs the first three. For the end-to-end tests, build the jar first:

```bash
mvn -f backend/pom.xml -DskipTests package
cd frontend
npx playwright install chromium            # once; or use an installed Chrome:
PLAYWRIGHT_CHROME=/usr/bin/google-chrome npm run e2e
```

Playwright starts `backend/target/arsenal.jar` on port 18080 with a temporary data directory and a fixed setup key
(`ARSENAL_SETUP_KEY`), so your own data is never touched. Set `E2E_BASE_URL` to test a server you started yourself
instead. The tests find elements by their `id` (e.g. `#weapon-add`, `#m4-generate`), not by text, so they work in
every language; keep those ids when changing the interface.

### Releasing

The version exists in **one place only**: `<version>` in [`backend/pom.xml`](backend/pom.xml). Everything else (the
desktop file names, the Docker image tags, the version shown in the app, the Git tag) is derived from it.

To publish a release:

1. Raise `<version>` in `backend/pom.xml`, e.g. `1.1.0` → `1.2.0`.
2. Add a section `## [1.2.0] - <date>` to [`CHANGELOG.md`](CHANGELOG.md) with the release notes.
3. Commit and push to `main` (or `master`).

The [release workflow](.github/workflows/release.yml) works like the one in Plugged: on every push it checks (in a few
seconds) whether a GitHub release `v<version>` exists. If not, it:

- runs all tests (backend, frontend, end-to-end) and builds the jar;
- builds the executables on Windows, macOS and Linux runners (zip, dmg, deb, tar.gz);
- creates the tag `v1.2.0` on that commit and a GitHub release with that version's CHANGELOG section as its notes
  (without a section, a link to the CHANGELOG), plus GitHub's list of changes since the previous release;
- then pushes the Docker image to `ghcr.io/<owner>/arsenal` as `1.2.0` and `latest` (amd64 + arm64). This comes after
  the release, so a registry problem never holds back the tag and the downloads.

Pushes that do not change the version only run the normal CI. A release that failed (a flaky download, a failing test) is
made by the next push that fixes it, or with *Re-run failed jobs*. *Actions → Release → Run workflow* builds everything
from a branch as downloadable artifacts without publishing anything, to try the executables first.

Building the Docker image yourself (e.g. on a NAS)? `./docker-build.sh` tags it as `arsenal:<pom version>`,
`arsenal:<major.minor>` and `arsenal:latest` (only `sh`, `sed` and Docker needed), so there is no second version number
to maintain. The release workflow pushes the same three tags to ghcr.io.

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

Contributions are welcome, especially province form mappings (Model 4, Model 9, European firearms pass), question
lists of other federations, German translations (German-speaking Community) and corrections to the legal terminology.

---

## Tech stack

| Part | Version |
|---|---|
| Java | 25 (LTS) |
| Spring Boot | 4.2.0 (Spring Framework 7, Spring Security 7, Hibernate 7, Jackson 3) |
| Database | H2 (embedded) or PostgreSQL, migrations with Flyway |
| PDF | Apache PDFBox 3.0.8 |
| Excel import | Apache POI 6.0.0 |
| Frontend | React 19.3, React Router 8.5, TypeScript 7, Vite 8 |
| Packaging | Docker (Temurin 25 JRE, Alpine), jpackage |

---

## Disclaimer

Arsenal is a private, community project. It is **not** an official application of the Belgian federal government,
the provinces or the communities, and it does not submit anything for you. Legislation (Wapenwet / Loi sur les armes
of 8 June 2006 and its royal decrees) and forms change; always verify with your governor's weapons service,
your federation or a specialised lawyer. No warranty, see the license.

## License

[GNU General Public License v3.0 or later](LICENSE). Free to use for everyone, for any purpose, on any number of
computers, forever. You may study, share and modify Arsenal; distributed modified versions must remain free under the
same license, so nobody can turn it into a paid, locked-down product.
