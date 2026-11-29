# Security

Arsenal stores sensitive personal data (national register numbers, weapon serial numbers,
addresses). Please report vulnerabilities privately through GitHub's
"Report a vulnerability" (Security tab) instead of opening a public issue.

## What Arsenal does

- Passwords: bcrypt (Spring Security delegating encoder). 5 failed sign-ins lock an account for 15 minutes.
- Sessions: HTTP-only, SameSite=Lax cookie; session id rotated at sign-in; CSRF protection on every write.
- Authorisation: every query on personal data is scoped to the signed-in user; roles are re-checked on every request,
  so blocking or demoting an account takes effect immediately.
- Encryption at rest: national register number, serial numbers and Model 4 requests are encrypted with AES-256-GCM.
  The key is `ARSENAL_ENCRYPTION_KEY` or `<data dir>/secret.key`.
- Headers: Content-Security-Policy, X-Frame-Options, Referrer-Policy, nosniff.
- The first-run setup key is printed only on the console (not in the log file) and is single use.

## What you should do

- Put Arsenal behind HTTPS (a reverse proxy such as Caddy, Traefik or nginx) when it is reachable from the internet,
  and set `ARSENAL_SECURE_COOKIES=true`.
- Back up the database **and** the encryption key. Without the key, encrypted fields cannot be read.
- Keep the image / executable up to date.
