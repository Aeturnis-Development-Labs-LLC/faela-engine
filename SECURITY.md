# Security Policy — Faela engine

## Status and posture

The Faela engine is pre-1.0 and still hardening, but it is no longer the unhardened fork it started as.
What is in place today:

- **Passwords:** PBKDF2-HMAC-SHA512 with per-user salt; accounts created under the legacy unsalted scheme
  are verified once and re-hashed on login.
- **Sessions:** a signed remember-me JWT with server-side revocation (logout, password change); the signing
  key is supplied by the deployment, never shipped.
- **Cookies:** `Secure` by default (`faela.cookie.secure` is only ever set to `false` for a plain-HTTP
  development stack); `HttpOnly` where the browser must not read them.
- **CSRF:** double-submit token on every mutating game/app request.
- **Authorization:** server-enforced roles (player / deputy / operator); the Angular guards are UX only.
- **Scripting:** world Behaviors run in a sandboxed GraalVM context through a fixed ABI (ADR-0001/0002) —
  no host access beyond the context the engine hands them; quarantined on repeated failure.
- **Content:** FreeMarker auto-escapes; wiki and blog bodies are OWASP-sanitized; world packages are
  validated before a single write and a package may never name a player or operator account.
- **Schema:** Flyway-managed; versioned migrations are immutable (CI-guarded).
- **World purity:** every commit proves the engine builds and boots with no world and carries none
  (Invariants 8a/8b/8c) — a deployment's world, templates and presentation are mounted, never compiled in.

## Deliberately not yet built in

These are on the roadmap (after the first final release) and are stated here so nobody assumes otherwise.
**Until they land, run the engine behind a reverse proxy that provides them:**

- **No built-in rate limiting / throttling** of logins, registrations or public writes — throttle at the edge.
- **No password-recovery (forgot-password) flow** — the registration copy should not promise one.
- **No global HTTP security headers / CSP** emitted by the engine — set `Strict-Transport-Security`,
  `Content-Security-Policy`, `X-Content-Type-Options` and `Referrer-Policy` at the edge.
- **The HTTP→HTTPS redirect** (`faela.redirect.url`) sends every insecure request to the site root rather
  than preserving path and query — terminate TLS and redirect at the edge instead.
- The **Docker Compose stack in this repository is a development stack**: throwaway accounts, a throwaway
  JWT key (placeholdered in this tree), MariaDB on a local port. It is not a production profile.

## Supported versions

Only the latest `main` and the most recent release receive fixes. There is no long-term support branch.

## Reporting a vulnerability

**Please report privately — do not open a public issue.**

- GitHub's private vulnerability reporting: the repository's **Security** tab → **Report a vulnerability**, or
- e-mail **contact@faela.net**.

Please include the affected component (`faela-game`, `faela-web`, `faela-app`, `faela-entities`,
`faela-security`) and version or commit, steps to reproduce (the Compose stack is the quickest repro), and the
impact you believe it has. We will acknowledge the report, investigate, and coordinate a fix and a disclosure
timeline with you; please allow reasonable time for a fix before public disclosure.

## Scope

In scope: the engine source and its build/deploy configuration in this repository. Out of scope: third-party
worlds, site corpora and deployments built on the engine (report those to their operators); the Faela game
itself is operated separately — see <https://faela.net>.
