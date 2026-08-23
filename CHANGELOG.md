# Changelog — Faela

All notable changes to **Faela** are recorded here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/); versioning is CalVer (see below).

Faela is a hardening fork of [Land of Karchan](https://github.com/maartenl/Land-of-Karchan)
at upstream **v2.0.18**, distributed under **GPL-3.0** like its parent.

## Versioning

Faela uses **calendar versioning** with an explicit lifecycle stage. Two layers are kept in
sync deliberately:

| Stage | Maven `<version>` (build/tooling) | Product label & git tag (branded) |
| --- | --- | --- |
| dev | `YYYY.M.MICRO-SNAPSHOT` | `Faela YYYY.M.MICRO-dev` |
| alpha | `YYYY.M.MICRO-alpha` | `faela-YYYY.M.MICRO-alpha` |
| beta | `YYYY.M.MICRO-beta` | `faela-YYYY.M.MICRO-beta` |
| release candidate | `YYYY.M.MICRO-rc.N` | `faela-YYYY.M.MICRO-rc.N` |
| release | `YYYY.M.MICRO` | `Faela YYYY.M.MICRO` |

- `YYYY.M` is year and (unpadded) month; `MICRO` is a per-month sequence starting at `0`, so a
  second cut in the same month is `…​.1`. Maven compares these numerically, so `2026.8` precedes
  `2026.10` correctly.
- The **"Faela" name lives in branding only** — git tags, GitHub Release titles, the README, and
  this file — never inside the Maven `<version>`, which stays a pure, tool-legal string so
  `versions:*`, Dependabot, and (later) `${revision}` behave. "dev" maps to Maven's `-SNAPSHOT`
  because an arbitrary `d` qualifier would sort *after* the release and read as newer.
- Tags and GitHub Releases are cut at the first non-`SNAPSHOT` stage (alpha onward); the moving
  dev `-SNAPSHOT` is not tagged.

---

## [Unreleased]

_Nothing yet._

## [2026.8.1] — 2026-08-23

**Corrective patch to 2026.8.0.** The first publication shipped the two release proof scripts without their
executable bit, so the public 8a/8c CI jobs failed before either proof began (`Permission denied`). No engine code
changes; `faela-2026.8.0` stays exactly as published.

### Fixed

- Preserve executable file modes when publishing the public engine tree, and invoke release proof scripts
  through `bash` so public CI remains portable across source filesystems.

## [2026.8.0] — 2026-08-22

**The first final release of Faela — and the first one published.** Since rc.3 the architecture crossed a line:
the released source is now a **world-agnostic MUD engine** (ADR-0003/0004), proven on every commit to build with
zero world input, boot healthy with no world, and run a foreign conformance world (Invariants 8a/8b/8c). Faela's
own world, site corpus and presentation are mounted at runtime and never compiled in; this tree is what the public
`faela-engine` repository receives. The world-loading contract (ADR-0004 Phase 2) is complete through its drop point:
geography, vocabulary, characters, items, Behaviors, boards and pages load from a versioned package with stable
slugs, explicit provenance, install-authoritative readiness and refused downgrades. M11 Track A makes the engine
publishable; the corpus gate (B1) is green — Faela's written world has a canonical source (the world bible + the
3-arc / 12-chapter book), the public corpus is in her voice, the wiki is the world's living record, and the book is
published as a first-class reading experience. Every change below was verified live on the compose stack.

### Added
- **The public site is now inventoried, crawled and scanned, in CI (M11 B1 verification).** `tools/site-corpus/routes.txt`
  classifies every public route (`OWNED / DYNAMIC / ENGINE / NOT_FOUND / REMOVED`); `crawl.py` checks each against the
  running stack and follows every internal link from `/` — no dead links, no soft 404s; `residue-scan.py` sweeps the
  site corpus, the presentation mount and the world packages for inherited or unfinished material against an explicit,
  shrink-only allowlist (the deliberate lineage mentions; the owner's pending legal copy). Both run in the private CI.
  The crawl found and fixed three inherited defects on its first run: the index/logon/who pages still loaded
  `/javascripts/*.js` files that never existed in this deployment (removed; the character sheet widget they were meant
  to drive now loads inline like the who list), the navigation's Wiki → Search entry had no page (it has one now), and
  the dev world's area key was still `Karchan` (now `faela`; world baseline `1.3.0`). Giving Search a page then
  exposed that any actual query had always answered 500: the entity-generated schema never had the FULLTEXT index the
  wiki search queries require — `V13` adds it, and searching the Registries works.
- **A world package can no longer roll a store backwards (M11 Track B3, ADR-0004 §2).** `contentVersion` is now
  a real version: a canonical numeric `MAJOR.MINOR.PATCH` parsed at compatibility time (a `v`, a suffix or a
  leading zero is refused before anything is staged) and compared **numerically** against the installed baseline
  (`1.10.0` is newer than `1.9.0`). Equal → the package is still fully validated, then skipped as before; newer →
  installed; **older → refused** with a message that says which two baselines collided, before any staging, write
  or activation — so a restore has to mount the package version it was taken with, and a malformed recorded
  baseline fails closed instead of being guessed at. The public engine README already promised this; now it is true.
- **The website war ships no book, theme or brand any more — the site presentation mount (M11 Track A2).**
  Faela's twelve chapters, their arc/chapter metadata, the Wayfarer's Codex stylesheet, the emblem, favicon and
  self-hosted fonts, and the book's reader script have moved out of `faela-web.war` into `site/`, a directory the
  deployment mounts at runtime (`FAELA_SITE_PATH` for the book; `/site/*` served from the alternate document
  root for the assets). The engine keeps only a generic book reader and registers whatever book is mounted in
  the navigation, under the mount's own title; with no mount there is no book, no menu entry, and `/pages/*`
  is a real 404. With that, the monitored website artifact carries **zero** Tier-W residue, the Invariant 8a
  harness reports none, and the release publisher's dry-run — which now proves a copy of the export so build
  output can never reach the public repository — passes in publication mode.
- **The public engine profile boots world-empty and answers every route; the release publisher proves Inv. 8a on
  what it exports (M11 Track A1 + A3).** `compose.yaml` is now the engine's public default — schema, bootstrap
  and the throwaway dev accounts, **no world and no site corpus** — and boots `READY / NOT_LOADED`; the private
  Faela stack layers the site corpus and dev world through an auto-merged `compose.override.yaml`, so a plain
  `docker compose up` is unchanged for development while a clean public checkout gets exactly what it can run.
  The website war carries a neutral **engine shell** (four classpath templates behind the database template
  loader), so a deployment with no site presentation mounted renders an explanatory front page instead of a
  template-missing 500, and an unknown address is now a **real HTTP 404**. A new CI job boots that public
  profile and asserts it — the first continuous proof of Invariant 8b. `publish-release.sh` now runs the
  Invariant 8a harness on the denylisted export in publication mode, where any Tier-W residue is a refusal: today
  it correctly refuses on the nine known website residues, which is the state until the presentation mount lands.
- **The engine provably builds with zero Tier-W input (ADR-0004 Phase 2c.5, Invariant 8a) — Phase 2c is
  closed and the ADR-0004 drop point is reached.** `tools/inv8a/prove.sh`, now a CI job, exports the committed
  tree hermetically, deletes every Tier-W root (`world/`, `db/site`, the lore documents) plus the release
  denylist, builds all four modules from that pruned tree, and scans the three WARs and the engine's own nested
  jars for Tier-W markers (dev-world rooms, fixture accounts, the conformance world, the book, the theme). Two
  facts, stated separately: the **pure engine artifacts** — the game WAR, the deputy app and the entities jar —
  contain **zero Tier-W markers** (that is 8a, and it is absolute); and `faela-web.war`, scanned as a *monitored
  presentation artifact*, carries **9 known ledger #4 residues** (the Old Pages prose fragments, their reader and
  menu wiring, the theme CSS), enumerated in `tools/inv8a/ledger-4-residue.txt` — not an exemption to 8a but a
  visible debt that may only shrink and must reach zero before the public final. With 8a, 8b
  (world-empty boot) and 8c (conformance world) all green in CI, the released source is a world-agnostic engine.
- **The SQL world bridge is retired; rooms know who manages them (ADR-0004 Phase 2c.4).** `db/dev` no longer
  exists. The last game-side rows it seeded now load through the ContentLoader as two more inventory types —
  **boards** and wiki **pages** — both **seed-if-absent**: a package supplies initial conditions, and once a board
  or page exists in the live world it is never overwritten or re-anchored (players and deputies author pages;
  re-anchoring boards is a later reconciliation policy; a package may declare pages in any order — parents are
  installed first and a parent cycle is refused before anything is written). A packaged board is world-owned (`owner = NULL`; the
  `Board` entity now allows that, as the schema always did). What was never world content moved to where it
  belongs: the three dev **accounts** to `db/devfixture` (platform identity — a world package never ships
  credentials), and the public website's **FAQ / command manual / FreeMarker templates** to `db/site`, labelled
  as the Faela site corpus they are (a SQL bridge until a presentation loader exists). The logon-news endpoint now
  renders an empty board for a world that declares none, so a foreign world need not know the engine's
  `logonmessage` convention to be playable. Rooms gain an explicit **`origin`** (`V12`: `ENGINE` / `PACKAGED` /
  `AUTHORED`, a CHECK-bound closed set): the loader manages only `PACKAGED` rooms and **refuses** a packaged slug
  already carried by an authored room rather than renaming anything; rooms created in the deputy workspace get a
  stable slug **once**, from their title (`the-glass-orchard`, `-2`, …), shown read-only — a title edit never
  changes it — and rooms that predate slugs receive one at world-ready, deterministically. The engine holding
  room is `ENGINE` and carries no slug. Verified live: a fresh dev volume boots from schema + bootstrap + fixture
  accounts + site corpus + the loaded world (`1 boards, 3 pages`), players log in and see the news board; an
  in-world edit to `FrontPage` survives a forced baseline reinstall; a deputy-created room gets its slug and keeps
  it through a rename; the conformance world plays with no boards at all; world-empty still boots `NOT_LOADED`.
- **The conformance world — the engine proves it can run a world it has never heard of (ADR-0004 Phase
  2c.3, Invariant 8c).** The ContentLoader now installs three more content types through the same
  stage → commit → activate contract: **characters** (NPCs, upserted by name with `active` set so rooms actually show
  them — and refused outright if the name belongs to an existing player or operator, so a bad package can never
  turn an account into an NPC), **items** (definitions identified by a new `mm_items.slug`; a declared placement
  seeds one free-standing instance if absent — never duplicated on reinstall, never reclaiming what a player has
  picked up), and minimal command-bound **Behaviors** (`mm_methods` + `mm_commands`, v2 `execute(ctx)` only,
  validated at stage with the Studio's own gate; runtime health — quarantine, failure count — is reset *only* when
  the source or ABI actually changed; the command registry is republished post-commit so loaded Behaviors dispatch
  without a redeploy). The manifest inventory is now a closed set that means what it says — an unknown content
  type is refused, not ignored, and a type that is not declared is neither staged nor touched in the store. On top of that sits
  `conformance-world/`, an engine-owned, **public**, deliberately tiny world with no Faela material: 2 rooms, 1
  exit, 1 NPC, 1 item, 1 emote, 1 Behavior. `compose.conformance.yaml` boots it on a world-empty store and
  `tools/conformance/verify.sh` registers an actor through the engine and exercises look / move / say / get /
  drop / emote / Behavior over REST — now a CI job, with `ConformanceWorldTest` staging the fixture and scanning it
  for Faela material in the unit suite. Verified live: fresh boot installs `2 rooms, 1 characters, 1 items, 1
  behaviors`, every surface passes, a reboot re-installs nothing and passes again. Also corrected in `V11`:
  `mm_itemtable.shopkeeper` was `NOT NULL` table-wide although only shopkeeper lists have one, which made every
  plain item insert fail under MariaDB's strict mode.
- **The MUD world's geography loads via the ContentLoader — stable room slugs, a manifest spawn room, and
  install-authoritative readiness (ADR-0004 Phase 2c.1–2c.2).** The dev world's areas, rooms and exits now come
  from `world/faela-dev/data/{areas,rooms}.json` instead of `R__seed_dev.sql`. A room's identity, as far as a world
  author (or the art pipeline) is concerned, is a **stable lowercase-kebab slug**, never the numeric database id:
  exits and the spawn declaration reference slugs, the loader assigns the id and persists the slug
  (`mm_rooms.slug`, `V10`), and a reinstall **upserts by slug** so ids stay stable while rows the loader does not
  own — the engine's holding room and any deputy-authored room, both `slug = NULL` — are never touched (the
  geography analogue of the emote "flomp" guard). The **spawn room is world policy**: `world.json` declares
  `"spawnRoom": "nexus"`, the loader resolves it (refusing a world whose spawn names no room), and the compiled
  `Room.STARTERS_ROOM` is gone — character creation now gates on a ready world and reads the resolved spawn.
  `WorldState.READY` is now **install-authoritative** — "the loader installed a playable world" — replacing the
  2a room-count heuristic; a world that ships vocabulary but no geography stays `NOT_LOADED`. Seeded players start
  in the engine holding room and a `WorldReadyPlayerRelocator` moves ordinary players (never the operator) into
  the spawn room when the world becomes ready — a world-ready reconciliation, deliberately not a login-time
  repair, and idempotent across reboots. Verified live on a fresh volume: `Installed world 'faela-dev' baseline
  1.1.0: 73 emotions, 235 adverbs, 2 rooms`, 3 players relocated, Hotblack enters the Nexus and walks east/west
  over slug-resolved exits; a same-baseline reboot skips the install and relocates nobody; the world-empty profile
  still boots `READY / NOT_LOADED`. *Scope:* a new baseline inserts/updates rooms by slug but does **not** remove
  rooms or areas it drops — packaged deletion waits for the world-update semantics (ADR-0004 2d).
- **World loading via the ContentLoader (ADR-0004 Phase 2b).** The engine now *loads* a world's content
  instead of having it seeded by SQL: a `FilesystemWorldProvider` (pointed at a `world/` directory by
  `FAELA_WORLD_PATH`) reads a `world.json` manifest, and a `ContentLoader` installs it **stage → commit →
  activate** — validating compatibility and content out-of-band, writing under one transaction, then
  publishing the runtime vocabulary post-commit. The first content type behind the loader is the **emote
  vocabulary** (`world/faela-dev/vocabulary/*.json`; the old `R__seed_emotes.sql` is retired). The engine
  records what it installed in a bookkeeping row, which makes two guarantees real: a store is **bound to one
  world** (a foreign world is refused), and a re-boot at the same baseline **skips** the wholesale replace so
  deputy-authored edits are never clobbered. The world tree is mounted at runtime and never shipped inside the
  engine. Verified live: a fresh stack installs 73 emotions / 235 adverbs from JSON and plays them in-game; a
  deputy-authored emote survives a restart; the world-empty profile still boots with no world.
- **World-empty engine profile & lifecycle status (ADR-0004 Phase 2a).** The engine now separates its own
  readiness from the world's: a `GET /public/worldstatus` reports `engineState` and `worldState`
  independently, and gameplay (`enter`/`play`) returns **503** while no world is loaded. The engine-bootstrap
  allowlist — the minimum an operator needs while no world exists — is split into `db/bootstrap`
  (applied in every environment), leaving `db/dev` as purely the Faela world fixture. A new
  `compose.worldempty.yaml` stands the engine up on `db/migration` + `db/bootstrap` only; verified live to boot
  **engine READY / world NOT_LOADED** with a genuinely world-empty store (zero
  rooms/commands/events/behaviors/items/boards/guilds/emotes/wiki/faq/help), the deputy admin surface intact
  (the `/faela-app/` SPA loads and the admin REST API authenticates), and gameplay returning 503 — while the
  seeded stack still boots READY/READY with gameplay working. (The *public* FreeMarker website renders from
  DB-stored templates that are world content, so its themed pages are expected not to render world-empty —
  ledger #4, now quantified; the engine and the deputy surface are unaffected.)
- **Behavior Studio sandbox test-run (A4.4b, ADR-0002).** A deputy can run the source *currently in the
  editor* against a copy of the live world and see the display it returns plus an ordered journal of every
  side effect it *would* have caused — with **zero** effect on the real world (no DB write, no message, no
  websocket, and the Behavior's health untouched). Isolation is structural: execution runs against standalone
  `Sandbox*` doubles (immutable snapshot → private overlay → single `applyEffect` journal choke-point), never
  live JPA/`CommunicationService`. A new **Test tab** builds the context (trigger/focus/command/clock,
  valid-combinations-only) and posts the buffer to `POST /administration/methods/{name}/test`; the server
  enforces the trigger/focus matrix, derives the contract version from the persisted Behavior, and verifies
  REPEATABLE-READ isolation fail-closed. v2 Behaviors; verified live (a mutating test-run leaves the database
  unchanged).
- **The Old Pages** — the finished 3-arc / 12-chapter Faela book, published as a quiet, book-like reading
  experience and a first-class top-level website section: a restrained table of contents, a narrow one-column
  reader in the Codex type system, arc dividers, an Arc III that visibly reads as documentary evidence, and a
  close that becomes the threshold into the game (Chapter I opens on *"You fell."*; Chapter XII ends on
  *Fall into Faela*). Chapter prose lives as trusted classpath fragments served through a registry-backed
  reader (`OldPages` + `createOldPagesMenu`); progress/resume is local and anonymous.
- **The living record — every character and guild gets a Codex.** A canonical wiki page is created
  automatically at character/guild birth (the person's or guild's *Codex*, kept in *The Registries*), seeded
  from the character's own creation sheet, editable only by its owner/guildmaster (authorization derived from
  live game state), with a self-healing invariant (idempotent creation + logon self-heal + a deputy reconcile
  endpoint). `chronicles/people` and `chronicles/guilds` are now server-rendered indexes into the Codices.
- **The public corpus in Faela's voice** — the introduction (Faela's own founding letter), the landing page,
  the new-character page (with a rebuilt creation form), The Law (the world's custom plus the out-of-character
  code of conduct with a real appeals path), the farewell page, the **Help** section — its landing, a concise
  **Guide** (how to play, pointing at the command reference and The Old Pages, replacing the inherited
  Karchan manual), a seeded **FAQ** (eight questions on a zero-JS accessible `<details>` accordion,
  replacing the broken Bootstrap-4 one), and a working **command reference** — the page previously fell
  through to the not-found screen (no template, no data); now two rendering templates plus **96 command
  manpages** seeded into `mm_help` (synopsis, description, see-also, aliases; syntax taken from the engine's
  `CommandFactory`), with the social/emote/adverb reference; and the **meta help pages** (Status, Tech
  Specs, Source, Security) rewritten for Faela — Tech Specs' 1990s Pentium-133 server nostalgia replaced
  with the actual stack, the dead Karchan links and Karn signatures removed, and the two dead nav items
  (Server metrics, Darkmode — no template, 404) dropped — the **Links** page (gutted of dead Karchan
  external URLs; honest
  provenance + GPL), and the **Registries** landing (`chronicles/index`, the front door to the Fallen /
  Fellowships / History / Map).
- **Procedural illuminated initials** — drop-cap initials generated as themeable SVG (a Cormorant outline in
  an engraved frame with a parametric vine and compass-star), on the website and in-game.
- **In-app "My Codex"** — the player nav's wiki entry is now a rendered view of your own page with an edit
  toggle, replacing the raw create-a-page form.
- **Live server-status indicator on the landing page** — a small pill that pings the public `who` endpoint
  and shows "The world is open · N souls abroad" (or "unreachable"), with a green/red dot.
- **Behavior Studio — a real authoring surface for world scripts (deputy A4).** The Behaviors (Methods)
  editor becomes a CodeMirror 6 code editor with JavaScript highlighting, a line gutter, and inline
  validation (syntax errors with line/column; a "missing required entry point" check derived from the
  Behavior's own command/schedule bindings), plus a **Used by** panel listing the commands and schedules that
  fire it. Command patterns are validated against the server's Java regex engine (inline, and as a hard
  save-gate); scheduled events get human authoring (plain-English summary, presets, and a "next runs"
  preview). Underneath: one shared GraalVM security envelope, a server-owned engine **contract** the editor
  consumes, and a dependency-aware **409** that refuses to delete a Behavior still in use. (Sandbox test-run,
  revisions, and quarantine/health are the next A4 phases.)

### Changed
- **`chronicles/map` is kept empty on purpose** (owner decision): Karchan's map image and its inherited caption are gone; the
  page says only that no map of Faela has been drawn yet, because the in-game world has not been made. It is filled in when
  the world and its art exist.
- **`chronicles/history` is cut** (owner decision): it was Karchan's origin myth, and Faela's premise is that the world keeps
  no history of its own beyond what people write down in the Registries and what The Old Pages tell. The page, its
  Registries menu entry and the index link are gone; an existing store drops the row on re-seed.
- **Corpus sweep, the mechanical half (M11 B1).** The legacy Karchan web-game pages (`game/play`, `game/settings`)
  are retired from the site corpus — the app's Play view and Settings page replaced them long ago — and their
  routes now fall through to the not-found page; an existing store drops them on re-seed. The engine-era element
  ids the widgets hang on (`karchan_who`, `karchan_status`, `karchan_charactersheet`) are renamed to `faela_*`, the
  menu for the retired settings page is gone, and a stale comment pointing at the book's old classpath home is
  fixed. What still says "Karchan" is exactly the deliberate provenance sentences and `chronicles/history`, which
  waits for Faela's own telling.
- **The admin area has a grouped workspace sidebar instead of a flat top navbar.** The deputy shell now
  renders a left sidebar organised by workflow — World / Behavior / Content / Operations / Moderation (UX
  brief §5/§6) — with the active screen highlighted, product language (Behaviors, Scheduled Events, World
  State), and a slide-in drawer below the lg breakpoint. The grouping is a single source of truth
  (`admin-nav.ts`) shared with the `/admin` home dashboard, so the two never drift.
- **`/admin` has an operational home instead of dumping deputies into Characters.** The admin root
  previously redirected straight to the Characters table, making it the accidental homepage. It now lands on
  a small dashboard that groups the admin surface by deputy workflow — World / Behavior / Content /
  Operations / Moderation (UX brief §5) — using the brief's product language (Behaviors, Scheduled Events,
  World State) over the unchanged underlying routes, plus a **+ New Room** quick action that opens the Rooms
  create form directly (`?new=1`). Navigation only for now; counts/health are a later iteration.
- **Attributes and Banishment given a consistency polish (not a workspace conversion).** These two don't
  fit the single-record workspace mould — Attributes is a search-by-name browser, Banishment a set of
  moderation sub-tables — so instead of forcing them, they get a page header, and their destructive Delete
  buttons now use the danger styling (`btn-outline-danger`) so Delete no longer looks like Cancel. Attributes'
  search field is labelled and its grid/editor laid out in two columns.
- **The State and Content admin screens use the workspace pattern too.** World State (worldattributes),
  Manpages, Boards, Blogs, and Templates now share the workspace shell with explicit create/edit states,
  a set-apart danger Delete, and URL-backed selection (all five gained `:id` routes they lacked). Boards keep
  their per-message moderation (remove / offensive / pin) under a Messages tab; Templates keep their version
  history and unified-diff compare under a History tab, with the source shown monospaced; Manpages split
  their example fields into an Examples tab. Attributes (a search-by-name browser, not a select-and-edit
  editor) and Banishment (four moderation sub-tables) keep their existing forms — neither fits the
  single-record workspace mould.
- **The Behavior admin screens use the workspace pattern too.** Commands, Scheduled Events, and Behaviors
  (Methods) join the workspace shell: header, explicit create/edit states, a set-apart danger Delete, and
  URL-backed selection — which Events and Methods gained for the first time (Events had no `:id` route or
  init; Methods' route param is aligned to `:id`). Events groups its cron-like fields under a Schedule tab
  (a human scheduling UI remains a later iteration); Behaviors present the script in a monospaced Source tab
  with the using-commands in a second tab; relation fields (character/method/room) link through to their
  records. With this, every entity-editing admin screen shares one pattern.
- **All five World admin screens now use the workspace pattern.** Areas, Guilds, and Characters join Rooms
  and Items on the shared `WorkspaceComponent`: workspace header, contextual tabs where the entity warrants
  them (Guilds: Overview/Description/Members; Characters: Identity/Appearance/Account/Story/Items/Attributes),
  explicit create/edit states with a create-only key field, a set-apart danger Delete, and URL-backed
  selection. Guilds and Characters gained URL-backed selection they never had (Guilds had no `:id` route and
  an empty init; Characters' route param is aligned to `:id`). Characters' Room foreign key now uses the
  relation picker (fixing a bare pre-merge `/rooms` link) and its `active` flag is editable inline. The base
  was generalised to serve string-keyed entities (Areas/Guilds/Characters keyed by name) alongside numeric.
- **Behavior Studio authoring UX (A4.1, completing the slice).** The Commands editor gets inline command-
  pattern validation — an instant client hint as you type plus an authoritative check against the server's
  Java regex engine on blur, shown under the field (and the save-gate still refuses an invalid one). Scheduled
  Events get human schedule authoring over the raw cron fields (doc §15): a plain-English summary ("Runs every
  day at 03:00"), quick-set presets, and a client-computed "Next matching runs" preview, with the raw fields
  moved into an Advanced disclosure (documenting the 0–11 month / 1–7 day-of-week conventions). Backend schema
  unchanged. With this, A4.1 (CodeMirror editor + validation + Used-by + command-regex + schedule authoring)
  is complete.
- **Behavior Studio safety gates (A4.1a).** The server is now the authority on two things the deputy UI used
  to leave to chance: a command's pattern must be a valid **Java** regex — a new
  `POST /administration/commands/validate-pattern` gives the editor an authoritative inline check, and
  command create/update now **reject** an invalid pattern (400) instead of saving one that silently never
  matches; and deleting a Behavior that still backs a command or scheduled event returns an informative **409**
  (which bindings block it) instead of an opaque foreign-key 500.
- **Behavior revisions & history (A4.2).** Every Behavior save now writes an immutable, attributed
  `BehaviorRevision` for the incoming source (including the first version), and the Behavior points at its
  current revision — so any version can be referenced without first being superseded (groundwork for a future
  published-revision pointer). The Studio gains a **History** tab: a revision grid (version · author · time)
  and a unified diff of a chosen revision against the current source, reusing the Templates pattern. Existing
  Behaviors are backfilled with a v1 revision. Flyway `V4` (`mm_method_revisions` + version/editor/modified/
  current_revision_id on `mm_methods`); verified end-to-end on the stack.
- **Behavior runtime health & quarantine (A4.3).** A Behavior that throws at runtime now accrues a
  consecutive-failure streak; three failures in a row **quarantine** it. A quarantined Behavior is excluded
  from command resolution — so the built-in command runs in its place instead of being shadowed by broken
  script — and skipped on the scheduled-event path, until a deputy releases it. A successful run resets the
  streak (a healthy Behavior does no health write at all). The failure/success writers run in their own
  transaction so a health write can never roll back or mask the game action — or the original script error —
  that triggered it. The Studio gains a **Health** tab (Healthy / Degraded / Quarantined, consecutive-failure
  count, last failure time, last error, and a **Release** action) and a status line on the header;
  `POST /administration/methods/{name}/release` clears a quarantine. Flyway `V5`
  (`quarantined`/`failurecount`/`lastfailure`/`lasterror` on `mm_methods`). The failure→degrade→quarantine
  streak and the success-reset were verified live on the stack against the running engine; the command-path
  exclusion and periodic-event skip await a browser pass with a player online.
- **Behavior execution engine + contract v2 seam (ADR-0001, v2.0).** All command/schedule invocation now
  flows through one dispatch seam, `BehaviorEngine`, which reads each Behavior's `apiVersion` and either runs
  the legacy `command(person,command)`/`event(...)` ABI **unchanged** (v1, via `LegacyBehaviorAdapter` calling
  the exact same `RunScript` path) or the new `execute(ctx)` (v2). In v2 there are no global bindings — all
  world access arrives through a read-only `ctx` (trigger/actor/subject/room/args/now + persons/rooms/items/
  world), the future capability boundary. `apiVersion` is a new `mm_methods` column (Flyway V6, default 1) and
  is immutable via the ordinary edit path. Existing Behaviors are untouched. The engine adds no I/O and lets
  script errors propagate exactly as before, so A4.3 health/quarantine is unaffected. The primary gate —
  **differential v1 parity** — is proven by tests that run the same source both ways (direct `RunScript` ==
  engine→adapter) across all four legacy shapes, plus the §13 guarantees (context is read-only, `ctx.room` is
  a construction snapshot, `ctx.now` is a single stable timestamp). Verified live on the stack: a v1 and a v2
  scheduled Behavior both fire through the engine, and a throwing v2 Behavior surfaces its error (feeding
  health) exactly as v1 does. **v2 is now author-creatable and validation-aware (v2.0b):** the create
  endpoint accepts `apiVersion` (closed set {1,2}, immutable via edit), and the whole validation stack learns
  that a v2 Behavior's single required entry point is `execute` — the save gate, the `validate` endpoint's
  derived requirements, and the binding-time check (binding a command/schedule to a v2 Behavior verifies it
  defines `execute(...)`, not `command`/`event`). Verified live: v2 create with/without `execute`, invalid
  `apiVersion` rejected, and the binding check reports "does not define execute(...)". See
  `docs/adr/0001-behavior-execution-contract-v2.md`.
- **Behavior Studio speaks v2 (v2.1).** The editor is now contract-version-aware: new Behaviors default to
  **v2** with an `execute(ctx)` scaffold, a create-time **Contract version** selector (v2 / Legacy v1) that
  swaps the scaffold while the source is still pristine, a header **badge** ("v2 · execute(ctx)" / "Legacy v1
  · command/event"), and version-appropriate helper text and advisory entry-point hints (a v2 Behavior is
  told it needs `execute`, a v1 one `command`/`event`). The contract endpoint now advertises both versions
  (`supportedApiVersions`, and a `v2` block naming the `execute` entry point, the `ctx` members, and the
  trigger kinds). The version is fixed once created (a validated Convert-to-v2 action is deferred). With this,
  a deputy can author and run a v2 Behavior entirely from the Studio. (The stateful **sandbox** — A4.4b, the
  reason for stopping at the gate — is the remaining phase.)
- **Server-authoritative Behavior validation (A4.4a).** The server is now the exact gate on Behavior source,
  not just the client. A new `POST /administration/methods/validate` evaluates a candidate source in a
  GraalVM context built from the shared envelope with **no bindings installed** (Contract #5a — loading a
  Behavior is pure, so a top-level reference to `persons`/`rooms`/… is a `ReferenceError` and can mutate
  nothing), then reports syntax validity (with line/column) and how the entry points the source defines
  compare to those its bindings require (derived server-side, ignoring any client claim). It is
  path-independent, so a new/unsaved Behavior can be validated before Create. The Behaviors create/edit save
  paths now run the same validator and **reject** syntactically-invalid source (400 with line/column) — it can
  no longer be persisted. A *missing required entry point* is deliberately reported but **not** a save blocker,
  so editing a Behavior that is still missing an entry point (e.g. a legacy one bound to both a command and an
  event) is never blocked by an unrelated change. Instead the entry-point requirement is enforced **where a
  binding is created**: creating (or repointing) a command verifies its target Behavior defines
  `command(...)`, and a scheduled event verifies `event(...)` — a 400 with a plain reason otherwise — so a
  command can never be wired to a Behavior that cannot answer it (runtime health/quarantine covers later
  drift). The Studio editor gets a **Validate on server** action showing the authoritative verdict alongside
  the always-on advisory client hints. Verified end-to-end on the stack (valid / syntax error / top-level
  binding access / save-gate rejection / missing-entry-is-advisory / binding a command or event to an
  entry-less Behavior is refused).
- **Behavior Studio foundation (A4.0, internal).** Groundwork for the deputy scripting studio: the GraalVM
  security envelope (host-access allow-list, no class lookup, statement limit) is extracted into one
  `ScriptContextFactory` so production, the coming validate endpoint, and the sandbox all share the identical
  envelope; the engine's contract (bindings + entry-point functions) is now a single server source
  (`ScriptContract`) exposed at `GET /administration/methods/contract` for the editor to consume; a
  `BehaviorBindings.requiredEntryPoints` helper derives which entry points a Behavior must define from its
  command/event bindings; and an API-surface baseline test fixes the production scripting surface the sandbox
  will later have to match. Behaviour-preserving — the scripting tests stay green and seeded login is intact.
- **Deputy workspace behaviour extracted into a shared base (A2, internal).** The state machine proven on
  Rooms and Items — explicit browse/edit/create `mode`, contextual `tab`, URL-owned selection
  (`paramMap` loader + `?new`), navigate-on-select with a same-id direct-load guard, and the cancel/delete
  state transitions — now lives once in a `WorkspaceComponent` base (with the shared chrome in a common
  `admin-workspace.css`); Rooms and Items keep only their entity-specific form mapping and relation loads.
  No behaviour change; makes the remaining World screens (Characters/Areas/Guilds) cheap to convert.
- **Item administration reworked into a workspace, with a reusable relation picker (deputy UX).** The
  Items (item-definition) screen now uses the same workspace pattern as Rooms — header (name · `#id` ·
  adjectives · owner), tabs (Overview / Stats / Behavior / Container / Instances), explicit Create vs Edit
  states, URL-backed selection (`/admin/items/:id`), and a set-apart danger Delete. Its two foreign keys —
  **Room** (where the item spawns) and **Key** (the item that opens a container) — are now edited through a
  new reusable `AdminEntityPicker`: type an id or a name (native `<datalist>` typeahead), the id stays
  visible, the resolved name is shown, and an **Open** link jumps to the related record (brief §14). The
  picker is a controlled component (no signal-forms coupling), the seed for the A2 shared CRUD kit. Room
  options come from one cached room fetch; Key options reuse the already-loaded definition list. Second
  vertical slice — validates the pattern generalises to a field-heavy entity and introduces the entity picker.
- **Room administration reworked into a workspace (deputy UX, first vertical slice).** The Rooms screen is
  reorganised around the room a deputy is working on rather than around the storage table: a workspace header
  (title · `#id` · Area · Owner), five contextual tabs (Overview / Connections / Contents / Behavior / State),
  and **explicit Create vs Edit states** — an existing room shows *Save Changes* + a set-apart *Delete Room…*,
  a new room (via **+ New Room**) shows *Create Room* + *Cancel*. Connections replaces six bare numeric exit
  fields with named rows that show each neighbour's title and an **Open** link. Selection is URL-backed
  (`/admin/rooms/:id`) via a `paramMap` subscription, so a room is shareable, the back button works, and
  `/5 → /6` reloads correctly. No backend API changed — neighbour titles are read from the already-loaded room
  list. Proves the workbench pattern before it expands to Items/Characters/Areas/Guilds; see
  `docs/faela_deputy_admin_ux_modernization.md`.
- **Wiki / log naming aligned to the world bible (§8).** A character or guild page is their **Codex**; the
  shared collection (the wiki front and the website records section) is **The Registries**; the player's
  play-log is the **Chronicle** — the diegetic terms the bible makes canon.
- **`fortunes` cut** from the site; a guild's external "homepage" is repurposed to its canonical Codex URL
  (read-only in the app).

### Fixed
- **`V10__room_slug.sql` restored to its applied bytes.** A review follow-up had added a comment to the
  already-applied migration; Flyway checksums comments too, so every existing store failed validation on the
  next boot (`Migration checksum mismatch for migration version 10`). Versioned migrations are now guarded as
  immutable in CI. If you applied the edited V10 in the meantime, run `flyway repair` once.
- **Canonical Chronicle pages now reconcile when a world becomes ready.** Previously a character seeded (or
  otherwise loaded) outside the normal birth flow had no `Person:`/`Guild:` Codex page until its first game
  logon or a manual deputy reconcile — so a freshly loaded world showed "wikipage not found" for its
  characters. The engine now fires a `WorldBecameReady` lifecycle event when the world reaches READY (at boot,
  and — once it lands — from the world loader's activate step), and reconciles every missing canonical page
  then. Idempotent and isolated so it can never fail engine startup. Verified live: a fresh stack auto-creates
  its characters' pages with no manual step.
- **A custom command's response no longer crashes the play view.** When a deputy Behavior's `command(...)`
  returns a display (just `{ title, body }`), the server sends no `persons`/`items` arrays, but the play view
  assumed a full room display and read `display().persons.length` — throwing `Cannot read properties of
  undefined (reading 'length')` and swallowing the command's output. The display is now normalised (empty
  arrays default) so any command's title/body renders. Fixes custom deputy commands for players.
- **Creating a name-keyed record no longer reports "… null successfully created".** The shared create flow
  overwrote the new record's identifier with the create response body; for name-keyed entities (Behaviors,
  Areas, Manpages, World State, …) that endpoint returns no body, so the typed name was clobbered to null in
  the toast and the editor failed to reload the new record. It now keeps the form's identifier when the
  response carries none, so the confirmation names the record and the workspace loads it into edit mode.
- **Command relation links no longer dead-end.** The Commands editor linked its Method and Room to bare
  pre-merge routes (`/methods`, `/rooms`) that route nowhere in the merged app — the same M8 residue as the
  grid prefixes, but as `routerLink`s the existing CI grep didn't see them. Both now use `ADMIN_ROUTE.*`, and
  the "Admin route residue" CI check gained a second grep that fails on bare pre-merge `routerLink`s too.
- **Logging out now removes you from the game (no more `who`-list ghosts).** The nav *Log out* only cleared
  the login and redirected to the goodbye page — it never ended the game session, so the character stayed
  `active` and lingered on the `who` list for hours with a frozen `lastlogin`. Log out now calls the game
  quit endpoint (deactivate) before the logout redirect, tolerating a 401 if the character was not actually
  in the game. (In-game *quit* already deactivated correctly and was unaffected.)
- **The faela-app war no longer accumulates dead bundles.** `ng build` writes into `src/main/webapp` with
  `outputPath.browser = ""`, so its clean step targeted a non-existent `browser/` subdir and never removed
  old hashed bundles — every rebuild added a fresh `main`/`chunk`/`styles` set and the war grew unbounded
  (~30 orphan entry bundles locally). A `maven-clean-plugin` execution bound to `initialize` now wipes the
  generated Angular output dir (and the war plugin's exploded working dir, which does not prune stale files)
  before each build, so the war contains exactly one current bundle set. Safe because the dir is fully
  generated and git-ignored; `WEB-INF/payara-web.xml` is merged from `src/main/webresources` at packaging.
- **Admin grids populate on first load again (zoneless change detection).** The app runs zoneless, so the
  shared `AdminComponent.getItems()` assigning `rowData` inside the HTTP callback triggered no change
  detection and the grid stayed empty until a later user event (clicking Refresh) forced a pass. Row data is
  now pushed into the grid imperatively (`setGridOption`), so every admin list appears as soon as its request
  resolves. Affected all admin screens.
- **Landing server-status pill showed literal `u00b7` instead of a middle dot.** The status script used the
  JS escape `·` as its separator, but MariaDB's default string-literal parsing strips the lone backslash
  (`\u` is not a recognised escape), so the seed stored `u00b7` and the browser printed it verbatim. Doubled
  to `\\u00b7` in the repeatable template seed so the stored JS is `·` and renders as `·`.
- **The website is served as UTF-8.** `WebsiteServlet` obtained its writer before setting the charset, so the
  container kept ISO-8859-1 and any non-Latin-1 character in wiki-rendered content (em-dashes, curly quotes)
  became `?`. The character encoding is now set before the writer is taken — a fix for every page, not just
  the symptom.
- **Blog drop-cap 404 and in-game illuminated-initial sizing** — the blog letter-gif injection (which 404'd)
  is removed, and the in-game initial is sized in global CSS (the injected element escapes Angular view
  encapsulation).
- **Admin relation links dead-ended (M8 route residue).** After the admin apps merged under `/admin/*`, the
  deputy grids still linked related entities to pre-merge root routes (`/rooms`, `/commands`, `/characters`,
  …) that no longer exist, dropping the deputy out of the admin area. All 16 link prefixes across 8 grids
  now route through a single `ADMIN_ROUTE` map (`/admin/*`), with a unit test on the map and a CI grep that
  fails on any bare route prefix. (First step of the deputy-admin UX modernization; see
  `docs/faela_deputy_admin_ux_modernization.md`.)
- **Deleting a world object now requires confirmation.** Every deputy grid's Delete button was a
  `btn-secondary` indistinguishable from Cancel, and `deleteItem()` fired the irreversible server-side delete
  on a single click. The shared `AdminComponent.deleteItem()` now guards the call with an explicit
  confirmation naming the target; the confirmation is a single overridable seam so the A1 workspace shell can
  swap in a themed danger dialog without changing the call site. Covers all 22 admin screens with one change.

### Docs
- **Milestone 11 — Public Web Readiness is scoped** (`docs/milestone-11-public-web-readiness.md`): the pre-split draft re-attributed after the engine/world split into Track A (the public engine — the `2026.8.0` FINAL, with the corpus) and Track B (the Faela deployment — the public playable alpha), every item tagged by tier and gate; the Tier-P hardening (password recovery, throttling, headers/CSP) is post-FINAL engine work stated plainly in the published `SECURITY.md`.
- The **Faela world bible** and the **3-arc / 12-chapter lore corpus** (`docs/lore/`) established as canon and
  the authoritative source for all written content; M10 corpus, Living Chronicle, and Old Pages plans.
- **ADR-0002 — Behavior Sandbox (Accepted).** The A4.4b design contract for the non-mutating test-run:
  structural (not transactional) isolation via immutable semantic snapshot → mutable private overlay →
  ordered `SideEffect` journal, standalone `Sandbox*` doubles, a single `applyEffect` choke-point recording
  only production-permitted effects, testing the editor buffer (not persisted source), health-neutral runs,
  a server-enforced trigger/focus matrix, and five build gates (parity incl. return shapes / semantic /
  isolation / health-neutrality / verified REPEATABLE-READ precondition). Accepted after two
  adversarial-review rounds; implementation begins with 4b-i.

## [2026.8.0-rc.3] — 2026-08-17

Release candidate. **Milestones 8, 9, and 10 complete** — the web tier is consolidated, the visible
Karchan→Faela rebrand is done, and Faela now wears its own "Wayfarer's Codex" identity across the app and the
public website in both light and dark. Every change was verified live on the compose stack. Still a
candidate, not the final: the deep website content corpus keeps its inherited Karchan lore prose (it wears
the Codex skin but is not yet rewritten), and the final is gated on that lore pass.

### Added
- **One role-gated web app (M8).** The two Angular apps merged into a single `faela-app`: the player shell
  with the deputy/admin area as a lazy, `CanMatch`-guarded feature chunk, so ag-grid never enters the
  player's initial bundle. The `karchanimages` war folded into the game war. The playable web stack now
  deploys in compose.
- **Faela design system — "Wayfarer's Codex" (M10).** A token layer (warm paper & ink; deep-forest, oxblood,
  aged-brass; lantern-lit dark), self-hosted Cormorant Garamond + EB Garamond, and a full Bootstrap-5.3
  variable mapping driven by `data-bs-theme`. Shipped in the app (`faela-theme.css`) and mirrored on the
  website (`faela-web.css`).
- **The Codex Page** — the Play view rebuilt as a single text-only reading column: illuminated initial, room
  prose, mono exit chips, the Chronicle, and a mono command bar.
- **Reshaped player IA** — nav `Play · Chronicle · Wiki · Mail · Character ▾ · Settings`, a standalone
  Chronicle page, a Character page split out of the old settings mega-page, and a nav-level day/night toggle.
- **Public legal pages + footer** — Terms, Privacy, Code of Conduct, and Contact (contact@aeturnis.dev), with
  a "© Aeturnis Development Labs, LLC" footer on the site and the app.

### Changed
- **Visible Karchan → Faela rebrand (M9).** Everything an outsider sees: branding and titles, config keys
  (`karchan.*` → `faela.*`, `FAELA_*` env), cookies (`faela*`), the `Karchan*` security classes (`Faela*`),
  and the game context root (`/karchangame` → `/faela-game`). Packages and DB identifiers stay internal.
- **Website onto the Codex skin (M10).** The public site drops `karchan.css`/Gabrielle for the Codex system;
  the masthead is the Faela emblem + wordmark; **#313-b (dark mode) resolves by construction** from the
  `faeladarkmode` cookie the servlet already exposes.
- **Admin area on the design system** — ag-grid Balham tinted to the Codex palette (light & dark), ngx-diff
  follows the theme, forms and buttons re-tinted.

### Fixed
- **`@RolesAllowed` denials return 403, not 500** — `CustomExceptionMapper` now handles
  `WebApplicationException`.
- **Website login + registration work in-browser** — the login/who/new-character scripts (previously served
  from an empty external doc-root as `/javascripts/*` → 404) are defined inline; a homepage-breaking
  `?datetime` parse of blog dates is fixed so the landing renders to completion.
- **In-game fixes** — the logon-message 500 (the missing `logonmessage` board is seeded), the room drop-cap
  404 (now a CSS illuminated initial, not an injected letter gif), the who list ("Karchan" and "undefined"
  cleaned up), and password-field autocomplete.
- **Logged-out access** — player routes are gated behind an auth guard (redirect to the website login)
  instead of mounting and firing a burst of error toasts; the Guild tab no longer toasts a benign 403 for
  non-members.
- **Guild creation** — creating a guild in the admin panel now makes the boss an actual member
  (`mm_usertable.guild`), not merely `bossname`, so the guildmaster is really in their own guild.

### Docs
- Milestone 8 / 9 / 10 plans and the Task 6 website-port scope; the releases-to-milestones roadmap.

## [2026.8.0-rc.2] — 2026-08-16

Release candidate. **Milestone 5 — consolidate the duplicates — complete**, and the **Milestone 2 tail
closed out**. Every code change was verified live on the compose stack. Still a candidate, not the final:
the playable web stack (deploying the frontend apps) is now scoped as Milestone 8.

### Changed
- **Shared `faela-security` jar (M5.1).** Seven security classes (`JsonWebTokenProvider`,
  `KarchanRememberMeStore`, `TokenRevocationStore`, `Roles`, the two Jsonb (de)serializers,
  `JsonWebTokenCredential`) were copy-pasted into **both** wars and had begun to drift; they now live once
  in a shared jar that ships `META-INF/beans.xml` so its `@ApplicationScoped` stores are still CDI-discovered
  in each war. Verified live: login works and a post-logout JWT replay is rejected on **both** wars, proving
  each resolves the moved beans from the jar.
- **Single `Image` entity (M5.2).** The `Image` JPA entity was cloned in `karchanentities` and
  `karchanimages`; the copies had diverged, and the images-war copy mapped `counter`/`accessDate` columns
  that do not exist in the schema — so `/images/player` was **500-ing with "Unknown column"** on every read.
  The war now uses the canonical entity via `karchangamePU`; the duplicate and its minimal persistence unit
  are gone. Verified live: a missing image returns a clean 404 and a present one serves 200 + bytes.
- **Centralized the game API base URL (M5.4).** The `/karchangame/resources` prefix was hardcoded on every
  entry of each Angular app's `urls.ts` (33 in total); each app now derives it from one `const API`, so a
  backend context-root change is a 3-line edit instead of a ~33-site hunt — the precondition that unblocks
  Milestone 8. Verified: all 33 resolved URLs are byte-identical to before, and derived endpoints return 200
  on the stack.

### Fixed
- **`errors.service` null-guard (found during M5.3).** Assessing the four "duplicated" Angular services
  showed three had diverged into genuine app-specific behaviour (so the shared-library extraction was
  correctly deferred to Milestone 8), but the comparison surfaced a real defect: `karchanpersonal`'s HTTP
  error handler read `error.error.errormessage` with no null guard, so on a transport-level failure
  (connection refused, timeout, CORS) the error handler itself threw and masked the original error. Guarded
  with `error.error?.errormessage ?? error.status.toString()`.

### Docs
- **Milestone 2 closed.** The last open item — #313's "dark mode reverts on login" — is closed as
  not-actionable in this fork: the buggy dark-mode toggle is an upstream DB-resident template Faela does not
  carry, every `karchandarkmode` writer here already uses `Path=/`, and no seeded template branches on
  `darkmode`, so it cannot reproduce on the Faela stack. The `Path=/` fix is preserved as an upstream handoff.
- **Milestone 8 planned** ([docs/milestone-8-web-consolidation.md](docs/milestone-8-web-consolidation.md)):
  the rewrite-class consolidation deferred from M5, with the concrete risks found while doing M5 (the
  `/images/*` static-vs-DB collision on the war fold, and the diverged services the app-merge must reconcile).

## [2026.8.0-rc.1] — 2026-08-15

Release candidate. **Milestone 3 — the security batch — complete** (all seven tasks), each verified
against the running stack: the deputy-script RCE is sandboxed, secrets are out of the logs, passwords
use salted PBKDF2 with rehash-on-login, logout revokes the JWT, CSRF is enforced end-to-end, and both
the wiki and every template value are output-sanitized/escaped. Seeding the website template corpus also
made the full site render for the first time. Plan: [docs/milestone-3-security.md](docs/milestone-3-security.md).
Not yet a final release: the stack renders but is not interactively loggable-in (the frontend apps are
not deployed), and Milestones 5/7 remain.

### Added
- **Website template corpus** (`db/dev/R__seed_templates.sql`, dev-only): the FreeMarker page templates
  live in a DB table that shipped empty, so the website returned 500s. A starting-point/test corpus is
  imported from upstream (to be replaced by Faela's own theme), and **`docker compose up` now renders the
  full website** — which also unblocks the Milestone 2 tail (#313, live smoke). Flyway placeholder
  replacement is disabled so the templates' `${...}` are left intact.

### Security
- **FreeMarker HTML auto-escaping (completes the security batch).** The website's FreeMarker
  configuration set no output format, so **every** template `${...}` was emitted raw — safe only by
  accident. Auto-escaping (`HTMLOutputFormat`) is now on: any value reaching a template (names, room
  and guild text, wiki titles, breadcrumbs, …) is HTML-escaped. The only values that intentionally
  emit HTML — the wiki and blog bodies — opt out with `?no_esc`, and are now provably safe because
  both run through a shared OWASP `HtmlSanitizer` first (the blog path was the one Task 6 deferred).
  Verified live: a value routed through `${…}` renders escaped, while a sanitized wiki body still
  renders as HTML (and a `<script>` in it does not).
- **Modern password hashing (salted PBKDF2, migrating on login).** Every account used a single
  unsalted, single-round hex SHA-512 — fast, GPU-crackable, and rainbow-tableable, with identical
  passwords colliding. New and changed passwords are now stored as salted, adaptive
  **PBKDF2-HMAC-SHA512** in a self-describing format. Login stops hashing-then-matching in SQL: it
  loads the stored hash by name and verifies in Java, so it accepts **both** the legacy and the new
  format (existing and seeded accounts keep working) and transparently **re-hashes a legacy password to
  PBKDF2 on the next successful login** (non-fatal if the upgrade write fails). The `newpassword` column
  widens to 255 (Flyway `V3`), and the fragile 128-char "already-hashed" bypass in `setNewpassword` is
  generalised to recognise any stored-hash shape. Verified live: a seeded account logs in and its stored
  hash flips from 128-hex to `pbkdf2-sha512$…`, re-login and a self-service password change both work,
  and wrong passwords are rejected on legacy and upgraded accounts alike.
- **Wiki HTML defense-in-depth + locked-down preview.** Wiki content is player-authored and its
  rendered HTML relied entirely on the Bliki renderer for XSS safety. `WikiRenderer` now also runs the
  rendered output through an OWASP allow-list (formatting/links/images/tables kept; scripts, event
  handlers, `javascript:` URLs and unknown tags removed), so XSS defence no longer rests on a single
  library. The `/wiki/preview` servlet, previously unauthenticated, now requires a logged-in player
  (matching the authoring endpoint).
- **Real CSRF protection (double-submit).** The `XSRF-TOKEN` cookie was a 32-bit `hashCode()` of
  `name:roles` — forgeable, never validated, and never echoed by the clients. It is now a per-login
  CSPRNG value; a JAX-RS filter on the game war rejects any mutating request (POST/PUT/DELETE) whose
  `X-XSRF-TOKEN` header does not match the cookie (constant-time), and the Angular apps echo it via
  `withXsrfConfiguration`. Safe methods are unaffected; registration (reachable before a session
  exists) is exempt.
- **Real logout with server-side session revocation.** Logout was cosmetic: the deletion cookie's
  `Path` didn't match the `Path=/` login cookies (so they were never cleared), and the stateless JWT
  had no revocation, staying valid its full 24h in **both** wars. Now logout stamps a per-player
  `lastlogout` (Flyway `V2`, application clock), and both wars reject any remember-me JWT issued before
  it — so logging out immediately kills the session everywhere, while a fresh login still works. The
  cookie deletion is fixed to match on `Path`/`Secure`.
- **Hardened the auth cookies.** All login cookies now carry `SameSite=Lax`, and `Secure` is
  configurable via `karchan.cookie.secure` (defaults to **on** for production; the plain-HTTP dev stack
  opts out, since a `Secure` cookie is neither sent nor deleted over HTTP). `JREMEMBERMEID` stays
  `HttpOnly`; `karchanname`/`karchanroles`/`XSRF-TOKEN` remain JS-readable by design (UI hints and the
  CSRF double-submit token, not the credential).
- **Stopped logging secrets.** The website auth mechanism logged the **plaintext password** on every
  Basic-auth login, and both wars' remember-me stores logged the **full bearer JWT** on every validated
  request (via `LOGGER.entering(..., token)`). Both are removed. The always-on `SEVERE` logging of the
  caller name and roles is lowered to `FINE`.
- **Sandboxed the deputy script engine (fixes a server-side RCE).** Deputy-authored game scripts ran
  on a GraalVM JS context with `HostAccess.ALL` + `allowHostClassLookup(true)`, so any script could do
  `Java.type('java.lang.Runtime').getRuntime().exec(...)` — arbitrary code execution as the app-server
  user, from a content-author role. The context now exposes **only** an allow-list of the `mmud.scripting`
  API methods (so even `getClass()` reflection-walking is blocked), forbids arbitrary Java class lookup,
  and caps statements so a runaway script aborts instead of wedging the request thread. Regression tests
  assert the `Java.type`/`getClass` escapes and the runaway loop are denied while the legitimate scripting
  API still works.

## [2026.8.0-beta] — 2026-08-15

Second prerelease. **Milestone 6 — a runnable stack and reproducible builds.** The alpha deferred
"a live smoke test against a running instance" to this milestone; that gap is now closed. The
project builds and stands itself up from a clean checkout (`docker compose up`), and the game is
**playable end-to-end** against a seeded player — `logon → enter → play → logoff` all verified live,
not just website login. Everything below is exercised by the CI Compose smoke job on every push.

### Added
- **Runnable stack** (`compose.yaml`): `docker compose up` starts MariaDB 11.4, runs Flyway, and
  serves the wars on **Payara Micro 7 (JDK 25)** — a seeded player can log in at `localhost:8080`.
- **Versioned database schema** (`db/migration/V1__baseline.sql`) under **Flyway** — 48 tables, the
  `mmv_users`/`mmv_groups` auth views, generated from the JPA entities; regeneration harness in
  `tools/schemagen/`.
- **Playable dev seed** (`db/dev/R__seed_dev.sql`, dev-only): test players `Hotblack`, `Marvin`,
  `Slartibartfast` and wizard `Karn` (password `secret`).
- **Boot-time config validation**: a `StartupConfigValidator` in each war fails deployment with a
  clear message when a required MicroProfile Config key is missing; every key is documented in
  `config/microprofile-config.properties.example`.
- **CI Compose smoke test**: boots the whole stack and asserts the seeded login end-to-end.
- `.gitattributes` (LF for container-facing files), and `INSTALL.md` / `CONTRIBUTING.md` /
  `SECURITY.md`.

### Changed
- **Artifacts renamed** to `dev.faela:faela-*` (`faela-parent`, `faela-web`, `faela-entities`,
  `faela-game`, `faela-images`, `faela-admin`, `faela-personal`) — Maven coordinates only; source
  directories, Java packages, and WAR context roots are unchanged.
- **Reproducible Angular builds** via `frontend-maven-plugin` (downloads a pinned Node + `npm ci`),
  replacing the reliance on a global `npm`/`ng`.
- **Single-source versioning** via a `${revision}` property + `flatten-maven-plugin`; a release bump
  is now one line instead of eight.

### Fixed
- Removed a hardcoded **public production IP** (`194.145.201.161`) that was the default for
  `karchan.localhost.ip`; the key is now required and validated at boot.
- Removed an over-broad `config` entry in `.gitignore` that silently excluded source files.
- **Game logon endpoint** (`PUT /karchangame/resources/game/{name}/logon`) no longer 500s with
  "Invalid call to login while pluggable authentication method is configured". It relied on
  `request.login()`, incompatible with this war's pluggable `HttpAuthenticationMechanism`. It now
  verifies the already-authenticated remember-me/JWT identity against `{name}` (reusing the same
  guard as `enter`/`logonmessage`), re-checks the ban, and records the source address — the sole
  write path for a player's `address`.
- **Unauthenticated game calls return 401, not 500**: `getPlayerName` dereferenced a null principal
  (no cookie ⇒ no principal, not `"ANONYMOUS"`), throwing an unmapped `NullPointerException`.
- **The game is now actually playable on the compose stack** (`enter`/`play` returned 500): the
  per-player logfile directory `/opt/payara/temp` (`${user.home}/temp`) did not exist in the app
  image and `createNewFile()` does not create parents; the Dockerfile now creates it.

## [2026.8.0-alpha] — 2026-08-15

First tagged prerelease. First hardening cycle on top of Karchan 2.0.18; history was
re-initialised as a detached base (no upstream remote or stale branches), with provenance
recorded in the initial commit. Fixes are **build- and unit-verified in CI**; a live smoke test
against a running instance awaits the runnable stack (Milestone 6).

### Added
- **Continuous integration** (`.github/workflows/ci.yml`): builds and tests the four Java
  modules on Temurin JDK 25, and builds both Angular apps (`npm ci` + build) — previously
  nothing ran automatically.
- **Dependabot** (`.github/dependabot.yml`) across Maven, both npm apps, and GitHub Actions;
  the Java dependencies had no automated updates before.
- **`CHANGELOG.md`** (this file) and a documented CalVer scheme.
- Regression tests, now that CI runs them: `ChatLogEndPointTest`, `AdminCharacterTest`, and new
  `PrivateRestServiceTest` cases.
- `.gitignore` entry for `karchanadmin`'s built `webapp/` output (its sibling was already ignored).

### Changed
- **Version scheme → CalVer**: project version `2.0.18` → `2026.8.0-SNAPSHOT` across all modules.
- Centralised `maven-war-plugin` (3.2.3) in the parent POM and removed the drifted/duplicated
  `<pluginManagement>` and plugin overrides scattered across modules, so plugin versions have a
  single source of truth.

### Fixed
- **#314 — cannot create/edit bots or shopkeepers.** The admin form posts JavaScript `Date`
  timestamps in the `…Z` (offset) form, which Yasson could not bind to the DTO's zoneless
  `LocalDateTime`, yielding `400 "Malformed data."` A `LenientLocalDateTimeAdapter` now accepts
  both the offset and zoneless forms.
- **#312 — spurious `401` when saving settings / toggling websockets.** `updateCharacterSheet`
  rejected the request when the echoed body name differed from the session name only by case or
  whitespace (or was absent). The guard — which gates no data — is now lenient; a genuinely
  different name is still rejected.
- **#313 (part) — admin data grids stayed light in dark mode.** ag-grid themes are separate from
  the Bootstrap stylesheet the theme switcher swaps, so every grid ignored dark mode. The admin
  `ThemeService` now exposes dark state as a signal, and grids use a Balham theme that follows it
  (`aggrid.utils.balhamThemeFor`). The second #313 symptom — a player's dark mode reverting to
  light on login — is *not* a cleared cookie (login leaves `karchandarkmode` untouched); it lives
  in the DB-resident game-page template and needs a running instance to reproduce (still open).
- **Admin app `HttpClient` regression**: restored `provideHttpClient()` in `karchanadmin`
  (dropped during the Angular 21 upgrade), which otherwise breaks every admin REST call.
- **Chat websocket disconnect races** in `ChatLogEndPoint`: null-principal `onClose`,
  always-null broadcast `from`, an `NPE` in `send()`, and a single dead session aborting the
  whole broadcast. (Defensive hardening — not the cause of #312.)
- **The JDK 25 build breaker**: removed the `--illegal-access=permit` surefire flag (removed in
  JDK 17) that failed the module holding most of the tests.
- **Test hermeticity** so CI is green on a clean runner: player-logfile path pointed at
  `target/test-classes` (with a committed `temp/` resource dir) instead of `~/temp`, and the
  test timezone pinned to `Europe/Amsterdam` for the timezone-sensitive `DateTimeTest`.

### Removed
- The obsolete `Jenkinsfile`s (`karchangame`, `karchanimages`) describing a dead
  JDK-8 / GlassFish-4 pipeline.
- The `maven-javadoc-plugin` / PlantUML-taglet plugin declarations that would fail to resolve
  on a clean CI runner.

[Unreleased]: https://github.com/Aeturnis-Development-Labs-LLC/faela-engine/compare/faela-2026.8.1...main
[2026.8.1]: https://github.com/Aeturnis-Development-Labs-LLC/faela-engine/compare/faela-2026.8.0...faela-2026.8.1
[2026.8.0]: https://github.com/Aeturnis-Development-Labs-LLC/faela-engine/compare/faela-2026.8.0-rc.3...faela-2026.8.0
[2026.8.0-rc.3]: https://github.com/Aeturnis-Development-Labs-LLC/faela-engine/compare/faela-2026.8.0-rc.2...faela-2026.8.0-rc.3
[2026.8.0-rc.2]: https://github.com/Aeturnis-Development-Labs-LLC/faela-engine/compare/faela-2026.8.0-rc.1...faela-2026.8.0-rc.2
[2026.8.0-rc.1]: https://github.com/Aeturnis-Development-Labs-LLC/faela-engine/compare/faela-2026.8.0-beta...faela-2026.8.0-rc.1
[2026.8.0-beta]: https://github.com/Aeturnis-Development-Labs-LLC/faela-engine/compare/faela-2026.8.0-alpha...faela-2026.8.0-beta
[2026.8.0-alpha]: https://github.com/Aeturnis-Development-Labs-LLC/faela-engine/releases/tag/faela-2026.8.0-alpha
