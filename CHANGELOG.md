# Changelog

All notable changes to Arsenal are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added

- The official Model 4 forms of Antwerpen, Limburg, Oost-Vlaanderen, Vlaams-Brabant and West-Vlaanderen (versions of
  November 2026) are included, with every field already linked: no setup needed. Flat PDFs (Limburg, Vlaams-Brabant)
  and the Word form (Oost-Vlaanderen) get their form fields added by Arsenal; the original documents are unchanged.
- Forms that hold fewer weapons than the request repeat their weapon pages for every further weapon.
- Official forms also list the other weapons kept at the address (from the inventory) and the chosen household members.
- Mapping expressions: fixed text, the first filled of several keys (`a|b`), translations for list boxes
  (`key[PISTOL=P;REVOLVER=R]`) and conditions (`a & !b ? key`). Radio buttons are mapped option by option.
- New data keys: weapon type and action as tick boxes and codes, lengths in cm, one-line weapon summaries,
  `inventoryN.*`, `cohabitantN.*`, `seller.summary`, `reason.code`.
- Administration → Province forms shows which forms are included or customised, has **Reset to the included form**,
  per-form settings for weapons per form and repeated pages, a field filter, and a free-text mapping editor with
  suggestions (needed for the expressions above).
- `tools/forms/`: the scripts that place the fields on the flat forms, and how to update a form when a province
  publishes a new version. `BundledFormsTest` checks every included form and can render previews.

### Changed

- `./docker-build.sh` (moved to the project root, as in Plugged) builds the image with the version of `backend/pom.xml`
  as `arsenal:<version>`, `arsenal:<major.minor>` and `arsenal:latest`, passes extra arguments to `docker build`, and
  needs only `sh` and `sed`. The image records its version (`org.opencontainers.image.version`); the release workflow
  pushes the same three tags. `docker-compose.yml` runs `arsenal:latest`, the image the script builds.
- Releases work like in Plugged: a push releases when there is no GitHub *release* (not tag) for the pom version yet, so a
  failed release is made by the next push. The release waits only for the tests and the executables (three jobs, one
  per system); the Docker image is pushed afterwards. Maven caches carry over between versions and downloads are retried,
  against Maven Central's 429 responses when all jobs start at once. Missing release notes fall back to a link.
- Administrator changes to an included form (mapping, PDF, removal) are kept when Arsenal is updated; untouched forms
  are updated automatically.
- The sample applicant on test PDFs is Antonius Kuypers, with two weapons, two other weapons at home and a partner.

## [1.1.1] - 2026-11-29

### Added

- Test suites: backend unit tests, backend integration tests (full application over HTTP), frontend unit tests
  (Vitest + Testing Library) and end-to-end browser tests (Playwright). They run in CI and before every release.
- Stable element ids in the web interface, used by the tests instead of button texts.
- `ARSENAL_SETUP_KEY`: optional fixed first-run setup key for automated deployments and tests.

### Fixed

- Messages: the page went blank after sending a reply in current Chrome versions (`scrollIntoView` now returns a
  promise, which React took for a cleanup function). Found by the new end-to-end tests.
- After registering, new members now land on their profile page as intended, instead of the overview.

### Changed

- Releases are automatic: raising `<version>` in `backend/pom.xml` (with a matching CHANGELOG section) and pushing to
  `main` builds the executables, the jar and the Docker image and publishes a GitHub release with these notes.
  Pushing a `v*` tag by hand is no longer needed.
- The version is kept in `backend/pom.xml` only; `packaging/docker-build.sh` tags local Docker builds with it.

## [1.1.0] - 2026-11-29

Arsenal stays completely free: no licence key, no subscription, no trial period, no limit on the number of computers.

### Added

- **Photos and documents**: up to 12 photos per weapon, documents (invoices, proof-house certificates, insurance) and
  links per weapon and per licence. Uploads are checked by content and stored encrypted.
- **Weapon details**: classification (EU category A/B/C, freely available, deactivated, historical), folding stock,
  conversion, purchase price and document, sale price and document.
- **Import from Excel or CSV** with automatic column recognition (Dutch, French, English) and a preview.
- **Sport shooter licence categories** (A revolver, B pistol, C smooth bore, D rifled, E black powder).
- **Shooting log** that checks the yearly validation rules (12 signed sessions, 2 quarters, licence anniversary, one
  session per day) and shows the renewal window. Range check-ins are added automatically; staff check-ins count as signed.
- **Practice exam** for the sport shooter licence theory test (15 questions, 20 minutes, pass mark 9/15; exam and
  practice mode; no repeats until all questions were seen), public, with the 196 questions of the FROS question list (2022).
- **Ammunition** (factory and reloaded) with stock per calibre, **reloading components** and a **reloading list**;
  loading a batch takes primers, bullets and powder (by charge weight) out of stock.
- **Model 9** wizard (transfer to a hunter or sport shooter): three copies per weapon, optional update of the weapon list.
- **European firearms pass** wizard: new application, change or renewal.
- **Family members and signatures**: draw your own signature and those of family members; used on forms on request.
- **Cohabitant declarations** generated with the Model 4, with their signatures.
- **Official province PDFs** for Model 9 and the European firearms pass too, and a mappable *signature image* field.
- **Noticeboard** with photos, **messages** between users (e-mail addresses stay hidden) and a **wishlist** with in-app
  and e-mail notifications. Can be switched off by the administrator.
- **Backup** of the whole installation in one click (database + encryption key, administrators).
- **Export everything as ZIP** (with photos and documents) and **import** it in another installation.

### Changed

- Licence numbers are now encrypted at rest, like national register numbers and serial numbers.
- GDPR export and account deletion cover all new data (photos, ammunition, log, family, listings, messages).
- The README now states plainly that Arsenal is free, without licence keys, subscriptions or device limits.

### Upgrade notes

- The database is migrated automatically (Flyway V2) on H2 and PostgreSQL; uploaded province forms are kept.

## [1.0.0] - 2026-11-29

First public release.

### Added

- **Accounts and security**
  - Spring Boot 4.2 backend with Spring Security 7: session cookies, CSRF protection, bcrypt passwords,
    brute-force lock-out (5 attempts / 15 minutes), session id rotation at sign-in.
  - Roles: user, range staff, administrator. Role changes and blocked accounts take effect immediately.
  - First-run setup: a one-time setup key is printed on the console; it is needed to create the first administrator.
  - Self-registration (can be switched off) and accounts created by an administrator with a temporary password.
- **Shooters**
  - Weapons inventory with category, action, make, model, calibre, serial number, capacity, barrel and overall length,
    legal basis, status and acquisition / transfer details.
  - Licences and documents (Model 4, sport shooter licence, provisional licence, hunting permit, European firearms pass,
    Model 9, club membership, medical certificate) with validity status.
  - Daily e-mail reminders 90, 30 and 7 days before expiry (configurable).
  - Dashboard with documents that need attention and profile completeness for the Model 4.
- **Model 4**
  - Four-step wizard: applicant (from the profile), weapons (from the inventory or new), legitimate reason and origin,
    attachments, then PDF.
  - Built-in Model 4 PDF layout in Dutch and French, addressed to the right governor (or the Brussels High Official).
  - Official province forms: upload a fillable PDF, map its fields (with automatic suggestions), test with sample data,
    import / export mappings.
  - Request history with status and reuse.
  - Validation of the Belgian national register number (modulo 97, before and after 2000).
  - Province detected automatically from the postal code.
- **Shooting range mode**
  - Self check-in / check-out and front-desk check-in with lane number and licence check.
  - Live list of people present, member search, visitor register export (CSV).
  - E-mails to members: newsletter (opt-in), important notices, people present, members with expiring licences.
  - Automatic deletion of visits after a configurable retention period.
- **GDPR**
  - Full personal data export (JSON) and account deletion by the user.
  - Explicit privacy consent and separate, withdrawable consent for sharing data with the range.
  - AES-256-GCM encryption at rest of national register numbers, serial numbers and Model 4 requests.
  - Generated privacy statement in Dutch, French and English.
- **Interface**: React 19 single-page app in Dutch, French and English, responsive for phones (check-in at the range).
- **Deployment**
  - Multi-stage Dockerfile (Temurin 25 JRE on Alpine), Docker Compose files for H2 and PostgreSQL, health check.
  - Native desktop builds for Windows, macOS and Linux with jpackage (bundled Java runtime, local-only,
    opens the browser and pre-fills the setup key).
  - GitHub Actions: CI, and a release workflow that builds the executables, the jar and a multi-arch (amd64/arm64) image.
- Documentation: README, SECURITY, province mapping guide, GPL-3.0-or-later license.

[Unreleased]: https://github.com/pleysje/arsenal/compare/v1.1.0...HEAD
[1.1.0]: https://github.com/pleysje/arsenal/compare/v1.0.0...v1.1.0
[1.0.0]: https://github.com/pleysje/arsenal/releases/tag/v1.0.0
