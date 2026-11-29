# Changelog

All notable changes to Arsenal are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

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

[Unreleased]: https://github.com/pleysje/arsenal/compare/v1.0.0...HEAD
[1.0.0]: https://github.com/pleysje/arsenal/releases/tag/v1.0.0
