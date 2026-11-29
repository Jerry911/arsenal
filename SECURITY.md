# Security

Arsenal stores sensitive personal data (national register numbers, weapon serial numbers,
addresses). Please report vulnerabilities privately through GitHub's
"Report a vulnerability" (Security tab) instead of opening a public issue.

## What Arsenal does

- Passwords: bcrypt (Spring Security delegating encoder). 5 failed sign-ins lock an account for 15 minutes.
- Sessions: HTTP-only, SameSite=Lax cookie; session id rotated at sign-in; CSRF protection on every write.
- Authorisation: every query on personal data is scoped to the signed-in user; roles are re-checked on every request,
  so blocking or demoting an account takes effect immediately.
- Encryption at rest (AES-256-GCM): national register numbers, serial numbers, licence numbers, form requests, photos,
  documents and signatures. The key is `ARSENAL_ENCRYPTION_KEY` or `<data dir>/secret.key`.
- Uploads: the file type is detected from the content (JPEG, PNG, WebP, GIF, PDF only), max. 15 MB; files are served
  with `X-Content-Type-Options: nosniff`. Noticeboard photos are only visible to signed-in users while the listing is open.
- Messages can only be sent to the owner of a listing or to someone you already talk to.
- Backups (database + key) and data exports (ZIP) are **not** encrypted: store them safely.
- Headers: Content-Security-Policy, X-Frame-Options, Referrer-Policy, nosniff.
- The first-run setup key is printed only on the console (not in the log file) and is single use.

## What you should do

- Put Arsenal behind HTTPS (a reverse proxy such as Caddy, Traefik or nginx) when it is reachable from the internet,
  and set `ARSENAL_SECURE_COOKIES=true`.
- Back up the database **and** the encryption key. Without the key, encrypted fields cannot be read.
- Keep the image / executable up to date.
