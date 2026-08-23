# Faela — Architecture Tier Map

**Purpose:** Phase 0 of [ADR-0003](docs/adr/0003-platform-world-separation.md) — the platform/world separation.
This file *draws* the seam: it classifies every module/package into a tier and records the current
**coupling ledger** (Tier-W content still living in engine code). It moves no code; it makes the boundary
explicit and enforceable so nothing new couples while the later phases extract what does.

The tiers (see ADR-0003 §2 for the full definitions):

- **P — Platform** — world-agnostic (often not even MUD-specific): security, the scripting engine/ABI/sandbox,
  persistence framework, REST/WebSocket transport, command *dispatch*, config, authoring tools.
- **R-core** — the MUD semantics the runtime fundamentally assumes: the room graph + actor location, and the
  `look`/movement/`say`/inventory primitives. The engine cannot meaningfully run without these.
- **R-pack** — reusable, **optional** rule modules a world may take or leave (guilds, economy, equipment,
  boards, …). Ships in the public engine but is **not** a minimal-boot dependency.
- **W — World** — the authored Faela instance: the map/NPC/guild *instances*, Behaviors, lore, theme,
  vocabulary, balance values, help text, seed. **Never** ships in the public engine (ADR-0003 §1).

**Dependency rule (ADR-0003 Inv. 4, optionality-aware):** P ⇐ nothing above it · R-core → P · R-pack → R-core,
P · W → P, R-core, *selected* R-packs. Platform/R-core never depend on R-pack/World; cross-pack deps are
prohibited by default.

---

## Tier map (first classification)

Packages tagged **mixed** straddle tiers today and are sorted in **Phase 3** (per the ADR §5 four-question
rule); the tag records the intended split, not a finished state.

### `faela-security`
| Package | Tier |
|---------|------|
| `org.karchan.security` | **P** — JWT / CSRF / PBKDF2 / session; world-agnostic |

### `karchanentities`
| Package | Tier | Note |
|---------|------|------|
| `mmud.constants` (`Colours`, …) | **mixed** | `Emotions`/`Adverbs` removed (now DB vocabulary, ledger #1 retired); `Colours` and any remaining vocabularies are later work |
| `mmud.database.entities.characters` / `.game` / `.items` | **mixed** | R-core MUD model (rooms/actors/items) + **R-pack** where present (e.g. `Guild`, board/economy entities) — Phase 3 sorts these physically |
| `mmud.database.entities.paypal` | **R-pack** | real-money commerce; optional |
| `mmud.database.entities.web` | **mixed** | wiki/blog *model* (P/R-pack) vs *content* (W) — Phase 3 |
| `mmud.database.enums` | **R-core** | `Wearing`/`Wielding`/`Sex` — MUD-model enums |
| `mmud.encryption` | **P** | crypto |
| `mmud.exceptions` | **P** | framework exceptions |

### `karchangame`
| Package | Tier | Note |
|---------|------|------|
| `mmud.scripting` / `.entities` / `.sandbox` | **P** | the Behavior engine/ABI/sandbox (ADR-0001/0002) |
| `mmud.security`, `org.karchan.security` | **P** | auth integration |
| `mmud.config` | **P** | MicroProfile config wiring |
| `mmud.services.websocket` | **P** | chat/live transport |
| `mmud.exceptions` | **P** | |
| `mmud.rest` (plumbing) | **P** | JAX-RS wiring |
| `mmud.rest.services.admin` + `mmud.rest.webentities.admin` | **P** | deputy authoring tools |
| `mmud.rest.services` (game) + `mmud.rest.webentities` | **mixed** | game endpoints = R-core; some R-pack — Phase 3 |
| `mmud.services` | **mixed** | `CommunicationService`/`LogService`/`MethodHealthService` = P; `PersonService` etc. = R-core — Phase 3 |
| `mmud.commands` (+ `communication`/`guild`/`items`/`movement`) | **mixed** | dispatch (`CommandRunner`/`CommandFactory`/`NormalCommand`/`ScriptCommand`) = **P**; the ~41 verbs sort into R-core / R-pack / W — **Phase 3** |

### `karchan` (public website)
| Package | Tier | Note |
|---------|------|------|
| `org.karchan` (`WebsiteServlet`, `Cookies`, security) | **P** | website framework / serving |
| `org.karchan.images` | **P** | image serving |
| `org.karchan.wiki` | **mixed** | wiki *engine* (P/R-pack) vs authored *content* (W) — Phase 3 |
| `org.karchan.menus` | **mixed** | menu framework = P; `CommandReferenceMenu` references vocabulary — **ledger #1** |
| `org.karchan.oldpages` | **P** | a generic book reader (arcs/chapters/prose from the site presentation mount, `faela.site.path`); ships no book (M11 A2) |
| `org.karchan.webentities` | **mixed** | DTOs follow their endpoint's tier |

### Non-Java trees
| Path | Tier | Note |
|------|------|------|
| `db/migration` | **P** | schema — the tables the world fills, plus engine-owned bookkeeping (`mm_installed_world`, the loader's installed-world record, `V9`; `mm_rooms.slug`, the stable world-level room identity the loader upserts by, `V10`; `mm_items.slug` + the `mm_itemtable.shopkeeper` nullability correction, `V11`). **Versioned `V*` files are immutable once applied** (Flyway checksums comments too) — CI fails on any edit |
| `db/bootstrap` (`R__seed_bootstrap.sql`) | **P** | engine-bootstrap allowlist — the operator floor the engine needs while no world exists; applied in every environment (Phase 2a slice 2) |
| `site/` (`book/`, `docroot/site/{css,brand,fonts,js}`) | **W** | the **site presentation mount** (M11 A2, ledger #4): Faela's book + theme/brand/fonts, mounted at runtime (`FAELA_SITE_PATH`, alternate docroot `/site/*`), never inside the war; excluded from the public tree; absent = no book, no theme, the engine shell |
| `conformance-world/` | **P** | the engine-owned **conformance world** (ADR-0004 Inv. 8c, 2c.3): 2 rooms / 1 exit / 1 NPC / 1 item / 1 emote / 1 Behavior, no Faela material — a test vector, never a game. Ships **publicly** (it proves the contract per release); booted by `compose.conformance.yaml`, gated by `tools/conformance/verify.sh` (CI job) + `ConformanceWorldTest` |
| `world/` (`faela-dev/world.json`, `vocabulary/*.json`, `data/*.json`) | **W** | the loaded world tier (ADR-0004) — mounted at runtime via `FAELA_WORLD_PATH`, off the engine build path (Inv. 10), excluded from the public engine (`public-manifest.exclude`). Phase 2b: the **emote vocabulary** is loaded here via the `ContentLoader`; 2c.2: the **geography** too (`data/areas.json` + `data/rooms.json`, rooms keyed by a stable slug, exits and the manifest `spawnRoom` referencing slugs) |
| `db/devfixture` (`R__seed_dev_accounts.sql`) | **P** | three throwaway dev accounts (Hotblack/Marvin/Slartibartfast). Accounts are platform identity, not world content — a world package never ships credentials (2c.3/2c.4). Mounted by the dev compose only |
| `db/site` (`R__seed_faq.sql`, `R__seed_help.sql`, `R__seed_templates.sql`) | **W** | the **Faela site corpus** — FAQ, command manual, FreeMarker templates for the public website: Tier-W presentation, **ledger #4**. Conceptually owned by the Faela deployment (a real deployment needs it too), a SQL bridge until the presentation loader (2d). Never an engine or world-package input. `db/dev` itself is gone (2c.4) |
| FreeMarker corpus, `org.karchan.oldpages` fragments | **W** | theme/lore compiled/served by the engine — Phase 2/3 |
| `docs/lore/*`, world bible | **W** | already untracked; never ships |
| `docs/`, `docs/adr/` | build-ops | project docs |
| `docker/`, `compose.yaml`, `config/`, `tools/` | build-ops | |

---

## Coupling ledger

Tier-W content living inside engine code today. **The ledger can only shrink** — the CI guard (below) fails
the build on any *new* Platform/R-core → World coupling; each phase removes entries.

| # | Coupling | Where | Resolve in |
|---|----------|-------|-----------|
| ~~1~~ | ~~**Emote vocabulary as Java constants**~~ — **RETIRED (Slice 3, 2026-08-19)**: moved to `mm_emotions`/`mm_adverbs`, resolved from the runtime snapshot; the `Emotions`/`Adverbs` classes + `Bow`/`Curtsey`/`Eyebrow` gesture classes deleted; CI guards against their return. Live parity proven byte-for-byte. | — | ✅ done |
| 2 | **Seed world in the build tree** — **narrowing.** (2a, 2026-08-19) split the engine-bootstrap floor to `db/bootstrap`; `db/dev` became the Faela **world fixture**, dropped by the world-empty profile (8b proven). (2b, 2026-08-20) the **emote vocabulary** now loads from `world/faela-dev/` via the `ContentLoader` (`FilesystemWorldProvider` → `WorldManifest` → stage→commit→activate; `R__seed_emotes.sql` retired). (2c.2, 2026-08-21) the **geography** (areas/rooms/exits) loads from `world/faela-dev/data/` by **upsert-by-slug** (`mm_rooms.slug`, `V10`; NULL-slug rows — bootstrap room 0, deputy-authored rooms — are invisible to the loader); the **spawn room is manifest policy** (`world.json` `spawnRoom`, the compiled `Room.STARTERS_ROOM` retired); `WorldState.READY` is now **install-authoritative** (the loader resolved a spawn room) and the room-count heuristic is gone; seeded players relocate from the holding room on `WorldBecameReady`. **Known limitation:** geography install is identity-preserving *insert/update* only — rooms/areas a later baseline drops are **not removed** (packaged deletion/reconciliation deferred to **2d** world-update semantics; a removed room may hold characters/items/boards/authored exits). (2c.3, 2026-08-21) the loader installs **characters** (NPCs), **items** (definitions by `mm_items.slug` + ensured placements) and minimal command-bound **Behaviors** (`mm_methods` + `mm_commands`); the **conformance world proves 8c live** (`conformance-world/`, CI-gated). The dev world itself declares none of these yet. (2c.4, 2026-08-21) **the game-side bridge is retired**: `db/dev` no longer exists. **boards** and wiki **pages** load from `world/faela-dev/data/` (both **seed-if-absent** — initial conditions, never continuing authority; a packaged board is world-owned, `owner = NULL`); the dev **accounts** moved to `db/devfixture` (Tier P — identity is not world content); the **site corpus** (help/faq/templates) moved to `db/site` as what it honestly is (ledger #4). The loader's own SQL is the last relational knowledge of the world; nothing world-shaped is a Flyway migration any more. **What remains of this entry is ledger #4.** | `db/site/*` (website presentation), FreeMarker/lore | **2d** (presentation loader; see #4) |
| 2a | **Operator identity is room-bound** — the engine's login/operator account is an `mm_usertable` player row (`room` NOT NULL FK → `mm_rooms`), so a world-empty engine still needs one reserved holding room. A world-agnostic engine ought to allow a roomless operator; today the coupling is contained behind the reserved `(engine)` area / room 0 (`slug = NULL`, so the loader's upsert-by-slug never touches it; since 2c.2 readiness is install-authoritative, so the floor needs no sentinel to be excluded from a room count). | `mm_usertable.room`, `mmv_users`/`mmv_groups` views | **later slice** (roomless operator account) |
| 2b | **Room slug conflates identity with provenance** — (2c.2, 2026-08-21) the loader upserts rooms by `mm_rooms.slug` and treats `slug = NULL` as "not loader-owned" (bootstrap room 0 *or* a deputy-authored room). That protects authored rooms from a packaged reinstall, but it makes NULL carry *provenance*, and a deputy-authored room is still World content that will need a stable slug of its own (the art pipeline keys on slugs; Behaviors; exits by identity; export back into a packaged baseline; authoring history). Intended model: **every room has a slug** (identity) + an explicit **origin** (`PACKAGED` / `AUTHORED`, management authority); the loader's reconcile scope is then "origin = PACKAGED", not "slug IS NOT NULL". **Resolved for rooms (2c.4, 2026-08-21):** `mm_rooms.origin` (`V12`, CHECK-bound `ENGINE` / `PACKAGED` / `AUTHORED`; backfill pinned as a transition-time assumption); the loader matches slugs only among `PACKAGED` and **refuses** a packaged slug carried by an authored/engine room (never renames); authored rooms get a title-derived slug **once** at creation (`RoomSlugs`, `RoomsRestService`), legacy ones at world-ready (`WorldReadyRoomSlugReconciler`, by ascending id); `Room.slug`/`origin` are `updatable = false`. **Still open: items** keep `slug` with no `origin` (no provenance is inferred from their slug nullability) — follows with the 2d ownership semantics; **boards** have no DB-level `name` uniqueness and an id-based deputy authoring surface (`BoardsRestService`), so board provenance (and any upsert/re-anchor authority) also waits for 2d — until then packaged boards are seed-if-absent and `BoardService.getBoard` fails loud on a duplicate name. | `mm_items.slug` (`V11`) | **2d** (item origin with the update semantics) |
| 3 | **Unsorted command set + services** | `mmud.commands.*`, `mmud.services`, game `rest.services`, `entities.web`, `org.karchan.wiki` | **Phase 3** (classify P / R-core / R-pack / W) |
| 4 | **Theme + lore compiled/served by engine** — **quantified (Phase 2a slice 2, 2026-08-19)**: the public website war renders its pages from FreeMarker templates stored **in the DB** (`Freemarker(database)` loader, seeded by `db/dev/R__seed_templates.sql`), so with `db/dev` dropped the world-empty stack 500s the public site root (`TemplateNotFoundException "header"`). This is expected Tier-W: the public themed website is world content. It does **not** affect the engine (game war boots world-empty), the deputy admin SPA (`/faela-app/` → 200), or health/admin REST — only the public FreeMarker presentation. (2c.4) the corpus now lives in `db/site/` — labelled Tier-W Faela site corpus, mounted by the dev compose, needed by any Faela deployment until a presentation loader exists. **(M11 A2, 2026-08-21) the artifact-level residue is zero:** the book, its metadata, the theme CSS, brand and fonts left `faela-web.war` for the `site/` mount; `tools/inv8a/ledger-4-residue.txt` is empty and the harness keeps scanning `faela-web.war` as the monitored presentation artifact so it stays that way. What remains of ledger #4 is *not in any artifact*: the FreeMarker/help/FAQ corpus in `db/site` (a SQL bridge the deployment mounts) and the Codex theme tokens inside the `faela-app` SPA's own stylesheet (engine UI, not world text — revisit with the presentation loader). | `db/site/*` (FreeMarker templates, help, FAQ), `org.karchan.oldpages` + `resources/oldpages` | **2d** (presentation loader) |

**Authored-flavor parity debt (Tier-W):** the `curtsey`-to-self response — *"Drop a curtsey to myself? What
are you trying to do?"* — was authored personality, not generic emote mechanism, so it was **not** kept in
the engine (that would re-import world-flavor into R-pack) and **not** expanded into the emote schema (no
`selfTargetFunnyMessage`). It is **temporarily removed and recorded here as Tier-W behaviour to restore
through the World/Behavior layer** once a clean command-hook exists — a deliberate, documented debt, not a
silent deletion (the mechanical emote parity above is exact; this one authored flourish crosses the seam
separately).

**The clean Platform core is already world-free** and is frozen so: `mmud.scripting` (+ sandbox),
`mmud.security`, `mmud.config`, `mmud.services.websocket`, `mmud.encryption`, `mmud.exceptions`,
`faela-security` import **no** ledger symbol today. The CI guard keeps it that way.

## Enforcement — the Inv. 8a proof (2c.5)

`tools/inv8a/prove.sh` (CI job *Engine builds with zero Tier-W input*) is the build-side half of ADR-0003 Inv. 9:
it exports HEAD with `git archive`, deletes every Tier-W root (`tools/inv8a/tier-w-roots.txt`) and the release
denylist, builds all four modules from that pruned tree, and scans the WARs and our nested jars for Tier-W markers
(`tools/inv8a/tier-w-markers.txt`). It states two facts separately: **Inv. 8a (engine purity)** — the pure engine
artifacts `faela-game.war`, `faela-app.war` and the engine jars contain zero Tier-W markers, absolute, any hit
fails; and **ledger #4 residue** — `faela-web.war` is a *monitored presentation artifact* whose known Tier-W
residue is enumerated in `tools/inv8a/ledger-4-residue.txt`, printed on every run, may only shrink, and must reach
zero for the public release gate; an unenumerated hit there fails too. Together with the world-empty boot (8b) and
the conformance world (8c) jobs, every commit re-proves Inv. 8.

## Enforcement — the Phase 0 guard

The CI backend job runs a **platform/world coupling guard** (mirroring the frontend "admin route residue"
grep): it fails if any file under the frozen Platform-core package roots imports a ledger World symbol
(currently `Emotions`/`Adverbs`). This is the mechanical half of ADR-0003 Invariant 5 ("draw before move") —
the boundary is documented *and* regression-guarded, before any code is relocated. Extend the guard's symbol
list as later phases move content out (e.g. once emotes are data, guard against re-introducing the constants).
