# Land of Karchan — Hardening Docs

This project is being **hardened into a solid, dependable base** to build from — not forked.
The library stack is already modern (Java 25, Jakarta EE 11, EclipseLink 5, GraalVM 25,
Angular 21); the work is in build/CI/ops tooling, a batch of security defects, and heavy
cross-module duplication.

## The roadmap

Each milestone is sequenced so it de-risks the next. Steps 1–3 are prerequisites for doing
anything else safely.

| # | Milestone | Effort | Doc |
| --- | --- | --- | --- |
| 1 | ✅ **Make the build trustworthy** — CI, fix the JDK 25 build breaker, kill dead pipelines | ~1 day | [milestone-1-build-trustworthy.md](./milestone-1-build-trustworthy.md) |
| 2 | ✅ **Fix the post-release bugs** (#314 bots/shopkeepers, #313 dark mode, #312 websockets) | ~1–3 days | [milestone-2-post-release-bugs.md](./milestone-2-post-release-bugs.md) |
| 3 | ✅ **Security batch** (deputy-script RCE sandbox, log hygiene, password KDF, cookie/logout revocation, real CSRF, wiki sanitize, FreeMarker escaping) | ~1–2 weeks | [milestone-3-security.md](./milestone-3-security.md) |
| 4 | ✅ **Recover the database story** (baseline schema + Flyway) — **delivered as part of Milestone 6** (`db/migration/V1__baseline.sql` generated from the JPA entities, applied via Flyway) | ~3 days | see [milestone-6-dev-experience.md](./milestone-6-dev-experience.md) |
| 5 | ✅ **Consolidate the duplicates** (shared `faela-security` jar, dedupe `Image` entity, centralize the Angular API base URL; shared-lib extraction + war-fold + app-merge deferred to a gated successor) | ~1 week (active scope) | [milestone-5-consolidation.md](./milestone-5-consolidation.md) |
| 6 | ✅ **Runnable stack, reproducible builds & artifact rename** (schema+Flyway, seed data, Docker Compose, frontend-maven-plugin, `${revision}`, `faela-*` coordinates) | ~1.5 weeks | [milestone-6-dev-experience.md](./milestone-6-dev-experience.md) |
| 7 | Structural refactors, feature-driven (`Person.java` split, real tests, template versioning) | ongoing | _TBD_ |
| 8 | ✅ **Web-tier consolidation** (folded `karchanimages` war into the website war; merged the two Angular apps into one role-gated **`faela-app`** with a lazy deputy-only admin area; shared UI services deduped) | ~1–2 weeks | [milestone-8-web-consolidation.md](./milestone-8-web-consolidation.md) |
| 9 | ✅ **Faela rebrand** — renamed everything an outsider sees from Karchan to Faela (branding, config keys `faela.*`, cookies `faela*`, `Faela*` classes, `/faela-game` context root) + fixed the M8 authz-status follow-up (403 not 500); packages + DB identifiers stay internal | ~2–4 days | [milestone-9-faela-rebrand.md](./milestone-9-faela-rebrand.md) |
| 10 | **Faela theme, layout & UI** — the "Wayfarer's Codex" identity + a reading-first UI (a redesigned text-only Play view, not a Karchan re-skin); one design system light+dark across app + website; replaces the throwaway Karchan corpus; resolves #313-b. Design settled via a spike. **The last gate before the `2026.8.0` final.** | ~2 weeks | [milestone-10-faela-theme.md](./milestone-10-faela-theme.md) |
| 11 | **Public Web Readiness** — two publics after the engine/world split: **Track A** the public engine (`faela-engine`, Inv. 9: harness-in-publisher, presentation mount to zero ledger #4 residue, public compose profile, README/SECURITY/LICENSE) — *the `2026.8.0` FINAL together with the corpus*; **Track B** the Faela deployment (legal/privacy, recovery + throttling + headers as post-FINAL hardening, 404/500, WCAG 2.2 AA, discoverability, production ops, backup/restore with world-baseline pinning) — *the public playable alpha*. | ~3–4 weeks + content | [milestone-11-public-web-readiness.md](./milestone-11-public-web-readiness.md) |

## Releases ↔ milestones

Milestones and releases are mapped, but **many-to-one, not 1:1**. A release is cut at a *coherent,
verified checkpoint*; the CalVer **stage** (alpha → beta → rc → final) tracks *maturity toward the final*,
not which milestone finished. So one release may bundle several small milestones (rc.2 = M5 + the M2
closeout) or deliver a single large one (beta = M6), and the "ongoing" M7 never gates a release. Each
release's [CHANGELOG](../CHANGELOG.md) entry names the milestone(s) it delivered.

| Release | Stage | Milestone(s) delivered |
| --- | --- | --- |
| `2026.8.0-alpha` | alpha | M1 (trustworthy build) + most of M2 (post-release bugs) |
| `2026.8.0-beta` | beta | M6 (runnable stack, reproducible builds, artifact rename) |
| `2026.8.0-rc.1` | rc | M3 (security batch) |
| `2026.8.0-rc.2` | rc | M5 (consolidate the duplicates) + M2 closeout |
| `2026.8.0` (planned) | **final** | M8 (web consolidation) + M9 (Faela rebrand) + M10 (Faela theme) — all three are release preconditions |

Why not 1:1: milestones range from a one-day doc close-out to a two-week rewrite, and `rc` vs `final` is a
*confidence* call (is this shippable as the final?), which no single milestone's completion decides.

## Current focus

**Milestone 1 is complete** — CI is green on `main` (backend on JDK 25 + both Angular apps),
Dependabot is live across all four ecosystems, and the dead Jenkinsfiles are gone.

**Milestone 2 is complete.** #314 (bot/shopkeeper `Date`-binding) and #312 (charactersheet `401`) are
fixed and CI-verified; #313's ag-grid dark-mode half is fixed. The last item, **#313's
login-persistence symptom**, was closed as **not-actionable in this fork** (2026-08-16): the buggy
artifact is an upstream DB-resident dark-mode toggle template that Faela does not carry, every
`karchandarkmode` writer in this codebase already uses `Path=/`, and no seeded template branches on
`darkmode`, so it cannot reproduce here. The Path=/ fix is preserved as an upstream handoff and is moot
once Faela ships its own theme (see [milestone-2-post-release-bugs.md](./milestone-2-post-release-bugs.md)).

**Milestone 6 is complete and shipped in the [`faela-2026.8.0-beta`](../CHANGELOG.md) prerelease.**
Faela is now runnable from a clean checkout — `docker compose up` brings up MariaDB + Flyway
(versioned schema + dev seed) + Payara Micro 7, and a seeded player logs in; a CI smoke test asserts
that login end-to-end on every push. The game itself is now **playable end-to-end**
(`logon → enter → play → logoff`, verified live) after repairing the game logon endpoint and adding
the runtime logfile directory. Builds are reproducible (`frontend-maven-plugin` with a pinned Node,
single-source `${revision}` versioning), and the Maven artifacts are renamed to `dev.faela:faela-*`.
The runnable stack also let the **Milestone 2 tail** be closed out: the #313 login-persistence symptom
was diagnosed on the running stack (a cookie written at a non-root `Path` by an upstream template Faela
doesn't carry) and closed as not-actionable in-fork.

**Milestone 3 is complete** — all seven security tasks shipped and verified against the running stack
(see [milestone-3-security.md](./milestone-3-security.md) and the CHANGELOG). A file-level audit
reshuffled the roadmap's stated order: the top priority turned out to be a **critical RCE** (deputy
game scripts ran on GraalVM with full host access — a content role that was effectively root on the
box), fixed first; then log hygiene, salted PBKDF2 password hashing with rehash-on-login, cookie/logout
revocation, real CSRF (server + Angular), the wiki OWASP sanitizer, and FreeMarker auto-escaping. En
route, seeding the website template corpus made the **full site render** for the first time. That corpus
did not *fix* the Milestone 2 tail so much as show there was nothing here to fix: #313-b's buggy
dark-mode toggle template isn't part of the seeded corpus, and no code in this fork reproduces it (see M2).

**Milestone 5 is complete (active scope)** ([milestone-5-consolidation.md](./milestone-5-consolidation.md)).
Pressure-testing against the real duplication re-scoped it: shipped a shared `faela-security` jar (7 classes
that were cloned and drifting across both wars), de-duplicated the `Image` entity (which surfaced and fixed a
latent Unknown-column 500 in image serving), and centralized each Angular app's `/faela-game/...` API base
behind a single `const` — the gating change that makes a context-root rename a 3-line edit and unblocks the
deferred successor work. The Angular shared-library extraction was **declined** with evidence: 3 of the 4
"duplicated" services had diverged into app-specific behaviour, so it was deferred to the app-merge (its real
payoff, a null-guard defect in personal's `errors.service`, was fixed). Every task was verified live on the
compose stack. **Deferred to a successor milestone (now unblocked):** fold the `karchanimages` war, merge the
two Angular apps, and extract the shared Angular library.

**Milestone 8 is complete** ([milestone-8-web-consolidation.md](./milestone-8-web-consolidation.md)). The
`karchanimages` war was folded into the website war, and the two Angular apps were merged into a single
role-gated **`faela-app`** WAR (context root `/faela-app`): the player app absorbed the admin app as a lazy,
`CanMatch`-deputy-gated area, so a player's initial bundle carries **zero ag-grid** (it's a 1.35 MB lazy
chunk). Verified live on the compose stack — a deputy (`Karn`) reaches the admin area and its REST; a player
(`Hotblack`), even with a **forged `deputy` cookie**, is denied by the backend (the Angular guard is UX only;
authorization stays server-authoritative). The Angular apps are now also **deployed** in the dev stack.

**The `2026.8.0` final release is gated on one remaining milestone: M10** (M8 ✅, M9 ✅ done).
- **M9** ([milestone-9-faela-rebrand.md](./milestone-9-faela-rebrand.md)) ✅ **complete** — the visible
  Karchan → Faela rename (branding, `faela.*` config keys, `faela*` cookies, `Faela*` classes, and the
  `/faela-game` context root, which M5 Task 4 made a 3-line edit) plus the M8 authz-status follow-up (403
  not 500), all verified live. The invisible internals (`mmud.*` / `org.karchan.*` packages, DB/table
  identifiers) were deliberately **out of scope** — 424 files of risk for zero visible change.
- **M10** ([milestone-10-faela-theme.md](./milestone-10-faela-theme.md)) — the last milestone before final:
  Faela's own theme & layout with light/dark mode (Bootstrap 5.3 `data-bs-theme`) across the website and the
  merged app, replacing the throwaway Karchan template corpus and resolving #313-b by owning the toggle. It
  dresses the consolidated (M8), renamed (M9) product, so it comes last.

## How to read the audit

The findings behind this roadmap come from a full-repo audit of commit `9e82a481` (v2.0.18).
The one-paragraph verdict: the stack does not need modernizing — the *tooling around it*, a
cluster of website security defects, and copy-paste duplication across modules do.
