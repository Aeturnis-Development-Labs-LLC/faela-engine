# ADR-0004 — World Loading (what a world is, and how the engine acquires one)

- **Status:** **Accepted** (2026-08-19, after two adversarial-review rounds). Round 2 corrections at
  acceptance: 2a proves empty boot via a **world-empty profile** (not a seeded DB); activation atomicity
  narrowed to an **exclusive maintenance operation** (gameplay closed during `LOADING`; online world-replace
  deferred to 2d+); divergence tracked **transactionally** with authoring.
- **Date:** 2026-08-19
- **Builds on:** [ADR-0003](0003-platform-world-separation.md) — realises its **Invariant 8** (the engine
  builds and boots with *no* world; a world is *loaded*, never compiled in). Retires ADR-0003 coupling-ledger
  **#2** (seed world in the build tree).
- **Relates to:** [ADR-0001](0001-behavior-execution-contract-v2.md) — the Behavior `apiVersion` is *one*
  input to world compatibility, **not** the whole engine/world interface version (§2, blocker 1).
- **Milestone position:** the architectural work immediately preceding **M11 — Public Web Readiness**; M11's
  public artifact is the world-empty engine this ADR makes real.

> Phase 2 defines **what a Faela world physically is** and **how a world-agnostic engine acquires one** — the
> seam that lets the public engine ship with no world and Faela load into it. Two distinct concepts run
> throughout: **world installation** (a packaged world/version reconciled into persistence) and **world
> authoring** (deputy edits to an already-loaded world, proven in Phase 1). Both are legitimate.

---

## 1. Decision & scope

Define (a) the **physical form of a world** — a `world/` content tier, addressable and excludable from the
engine build — and (b) the two paths by which content reaches a running engine:

- **Installation** — `WorldProvider` (locate) → `WorldManifest` (declare + compatibility) → **stage → commit
  → activate** via `ContentLoader`; engine `WorldState`: `NOT_LOADED` → `LOADING` → `READY` | `LOAD_FAILED`.
- **Authoring** — deputy admin APIs mutate an already-loaded world (Phase 1), under the *same* validation and
  commit→publish discipline, producing local divergence from the installed baseline (§7).

**In scope:** the world tier + manifest, both paths, the engine-vs-world lifecycle, Invariant 8's three-part
gate, the engine-schema-vs-world-content boundary (with an engine-bootstrap allowlist), world-identity
collision protection, and staged-then-activated publication. **Out of scope:** multi-world hosting / live
world-swap, exporting authored divergence back to source-controlled world content (later), a world editor
beyond the existing deputy admin, and the presentation/semantic-event axis.

Draw-then-build, low-risk-first: the engine boots to `WorldState=NOT_LOADED` before any real content moves
behind the loader, and the current dev seed keeps working until each content type is migrated.

## 2. What a world *is* — the world data tier + manifest

A **world** is a self-contained tree of authored content the engine *loads*, distinct from engine schema.
**Canonical format is structured data + scripts + assets, not SQL** (§8 decision A): the loader owns the
mapping to the relational schema, so a world never names `mm_rooms`. SQL is permitted only as a *migration
bridge* while a content type is moved off today's seed.

```
world/
├── world.json                 (the WorldManifest — see below)
├── data/  rooms.json, items.json, npcs.json, guilds.json      (gameplay/content rows)
├── vocabulary/  emotions.json, adverbs.json                    (Phase 1 output)
├── behaviors/  *.js + command patterns                         (v2 execute(ctx))
├── config/  balance.json, starting-room, help                  (world policy/values)
└── assets/  theme, lore, images                                (versioned/content-addressed)
```

**`WorldManifest`** — a world's identity and requirements, distinct from the Behavior ABI (blocker 1):

```
WorldManifest
├── worldId                       (stable identity, e.g. "faela")
├── contentVersion                (the packaged BASELINE version)
├── requires
│   ├── worldContractVersion      (THIS ADR's engine↔world interface version — NOT Behavior apiVersion)
│   ├── behaviorApiVersions: [2]  (which Behavior ABIs the world's scripts need — ADR-0001)
│   └── rulePacks:  { guilds: ">=1", economy: ">=1" }   (required R-packs + versions, ADR-0003 R-pack)
└── inventory                     (which content types this world carries)
```

The engine tracks what is actually installed as an **`InstalledWorld`** record (§7, blocker/decision):

```
InstalledWorld
├── worldId
├── baseContentVersion            (the manifest version that was installed)
└── localRevision / dirty         (local authored divergence since install — Phase 1 edits live here)
```

`contentVersion` means **"the packaged baseline that was installed"**, *never* "whatever is in the DB right
now" — a deputy edit sets `dirty`/bumps `localRevision`, it does not rewrite world identity (§8 decision B).

**`contentVersion` grammar and ordering (world contract v1, pinned 2026-08-21 — M11 review).** The value is a
canonical non-negative numeric triplet `MAJOR.MINOR.PATCH` (no leading `v`, no prerelease/build suffix, no leading
zeros other than `0` itself); semantic-versioning *meaning* is not required — CalVer such as `2026.8.0` fits. The
loader compares **numerically by tuple, never lexically** (`1.10.0 > 1.9.0`), and the four outcomes are part of the
contract:

| manifest vs installed baseline | outcome |
|---|---|
| equal | skip the install, re-activate from the durable rows (authored divergence preserved) |
| manifest **newer** | install / upgrade (the existing upsert + seed-if-absent semantics) |
| manifest **older** | **`LOAD_FAILED`** — a downgrade is refused before any write or activation; it is never a silent rollback over newer content (the backup/restore axis in M11 §6.3) |
| malformed / non-canonical | compatibility refusal before staging (like an unsupported `worldContractVersion`) |

**Implemented 2026-08-22 (M11 Track B3 pull-in, `ContentVersion`):** parsed during compatibility validation, compared
by tuple against the installed baseline, downgrade refused before staging; the installed baseline is parsed too and
fails closed if malformed. Frozen before the engine is public so the first public engine implements the contract it
documents.

## 3. The load contract — stage → commit → activate

Installation is **staged, then activated** (blocker 3) — it does *not* claim a single cross-storage atomic
transaction, which is not achievable across MariaDB + filesystem + config without an elaborate coordinator we
don't want. Instead:

1. **Locate** — `WorldProvider` resolves a world for this deployment (a directory, packaged artifact, or
   config pointer). The engine ships with no provider result by default (world-empty).
2. **Read + validate the manifest** — check `requires` against the engine: `worldContractVersion`, the
   available Behavior `apiVersions`, and installed rule-packs. An incompatible world is **refused**
   (`WorldState=LOAD_FAILED`), never half-loaded.
3. **Identity check** — a persistence store is **bound to one `worldId`** (§7). Loading a *different* worldId
   into a non-empty store is **refused** unless an explicit reset/import prepared the store (blocker 5).
4. **Stage** — validate all content out-of-band (data shape, script syntax, asset presence, compatibility);
   write assets to a **versioned/content-addressed** location (e.g. `world-store/faela/<version>/…`) without
   touching the active pointer.
5. **Apply the transactional DB portion + commit** — the relational rows go in under one DB transaction
   (reusing Phase 1's commit discipline for that medium).
6. **Activate** — only after staging + DB commit succeed, publish runtime snapshots (vocabulary,
   registrations) and switch the active-world pointer. `WorldState=READY`.

**Installation is an exclusive maintenance operation: gameplay is unavailable while `WorldState=LOADING`.**
This is deliberate and matters — today's game reads *live* tables (`mm_rooms`, `mm_items`, `mm_usertable`, …),
so a committed DB write is visible immediately, before any pointer flips. An active-world pointer therefore
does **not** control DB visibility, and claiming "the previous world stays observable through the commit"
would require versioned/shadow persistence the current schema does not have. Closing gameplay during `LOADING`
makes the guarantee honest and implementable: nobody observes intermediate DB state, and an initial-load
failure leaves `WorldState=NOT_LOADED`/`LOAD_FAILED` with no world active. **Online replacement of an
already-active world** (keeping the old world playable until the new one activates) needs shadow/versioned
persistence and is **deferred to 2d+ with its own visibility/rollback semantics** — ADR-0004 does not solve
hot world upgrades. Durable staging artifacts may linger (garbage-collected later); they are never activated.

## 4. Engine vs world lifecycle (two dimensions, not one)

Engine health and world presence are **separate** (blocker 4) — the engine is healthy while no world is
loaded, so health endpoints and M11 inherit crisp semantics:

```
EngineState:  STARTING → READY → (FAILED)
WorldState:   NOT_LOADED → LOADING → READY | LOAD_FAILED
```

- **Empty boot (Inv. 8b):** `EngineState=READY`, `WorldState=NOT_LOADED`. Admin/health/loading facilities
  work; gameplay is correctly unavailable — not a crash, not a terminal state.
- **Loading (maintenance):** `EngineState=READY`, `WorldState=LOADING` — **gameplay is unavailable** while a
  world is installed (§3), so no one observes intermediate DB state; admin/health stay up.
- **World loaded:** `EngineState=READY`, `WorldState=READY`.
- **Load failed:** `EngineState=READY`, `WorldState=LOAD_FAILED` (surfaced via health; retry possible).

## 5. Invariant 8 realised (the acceptance gate — ADR-0003 Inv. 8)

- **8a — Build independence.** The engine module(s) compile/package with **zero Tier-W inputs**; the `world/`
  tree is off the engine build path. **Proven 2026-08-21 (2c.5):** `tools/inv8a/prove.sh` (a CI job) exports
  HEAD hermetically, deletes every Tier-W root (`world/`, `db/site`, the lore) and the release denylist, builds all
  four modules from that pruned tree, and scans the three WARs (+ our nested jars) for Tier-W markers. **Two
  facts, stated separately:** the *pure engine artifacts* (`faela-game.war`, `faela-app.war`, the engine jars)
  contain **0 Tier-W markers** — that is 8a, absolute; `faela-web.war` is scanned as a *monitored presentation
  artifact* carrying **9 known ledger #4 residues** (`tools/inv8a/ledger-4-residue.txt`: the Old Pages prose,
  reader, menu wiring, theme CSS) — not an exemption to 8a, a visible debt that may only shrink and must reach
  zero for the public release gate (ADR-0003 Inv. 9).
- **8b — Empty boot.** The engine reaches `EngineState=READY`/`WorldState=NOT_LOADED` with admin/health
  working and gameplay unavailable.
- **8c — Substitute-world proof.** A tiny **engine-owned conformance world** (no Faela material) installs via
  the contract and is exercised without engine-code change. **Kept deliberately minimal — a test vector, not
  a mini-MUD:** 2 rooms + 1 bidirectional exit, 1 playable actor, 1 NPC, 1 item, 1 generic emote, 1 simple
  Behavior; exercises `look` / move / `say` / inventory (`get`/`drop`) / emote / Behavior dispatch. Then stop.
  **Proven 2026-08-21 (2c.3):** `conformance-world/` (engine tree, public) installs through the loader on a
  world-empty store (`compose.conformance.yaml`) and `tools/conformance/verify.sh` drives all seven surfaces over
  REST — a CI job. The playable actor is *registered* through the engine; the package ships no credentials.

## 6. Phasing (low-risk-first; each shippable; drop point)

- **2a — Manifest + provider + lifecycle + a world-empty boot profile.** Define `WorldManifest`/
  `InstalledWorld`, `WorldProvider`, the `EngineState`×`WorldState` machine, and the identity binding. Deliver
  8b honestly with **two profiles**, because `WorldState=NOT_LOADED` while `R__seed_dev.sql` has already
  populated rooms/actors/items/guilds would be a bookkeeping lie, not an operational truth:
  - **Seeded dev profile (unchanged)** — today's `db/dev` seed still runs (retired in **2c.4**: the world loads from `world/`, accounts are a Tier-P dev fixture in `db/devfixture`, the site corpus a Tier-W bridge in `db/site`); existing gameplay works; **kept for
    regression** until each content type migrates.
  - **World-empty profile (new)** — schema + the *engine-bootstrap allowlist* only, **no Tier-W seed rows**,
    no `WorldProvider` result → `EngineState=READY`, `WorldState=NOT_LOADED`, gameplay genuinely unavailable,
    admin/health/load facilities available. This is the real 8b proof, and it forces the bootstrap-row
    allowlist (Inv. 3) to start becoming concrete.
- **2b — ContentLoader proof on one content type.** Load the **emote vocabulary** (already structured data,
  Phase 1) from a `world/` manifest via `ContentLoader` (stage→commit→activate), replacing
  `R__seed_emotes.sql`. Smallest, safest content; proves the whole path incl. identity + activation.
- **2c — Conformance world + migrate the seed world + Inv. 8a.** Build the conformance world (8c); move the
  core seed world (rooms/items/NPCs/guilds) behind the loader (structured data; SQL bridge retired); engine
  builds with zero Tier-W (8a). Gates: 8a/8b/8c green. *2c.2 scope note:* geography install is
  identity-preserving insert/update by room slug; **packaged deletion/reconciliation of dropped rooms and areas is
  deferred to 2d** (a removed room may hold characters/items/boards/authored exits), and "`slug = NULL` means
  authored" is a provenance proxy to be replaced by an explicit origin (ARCHITECTURE.md ledger #2b).
  *2c.3 (done):* `characters` / `items` / `behaviors` inventories behind the loader (closed-set inventory; v2
  command-bound Behaviors only), the conformance world, and the 8c gate. *2c.4 (done, 2026-08-21):* the game-side
  SQL bridge is retired — `boards` / `pages` inventories (seed-if-absent), `db/dev` gone (accounts → `db/devfixture`
  as Tier-P fixture, site corpus → `db/site` as Tier-W bridge, ledger #4); explicit room `origin` (V12) with
  authored-room slugs and refuse-never-rename collisions; the logon-news endpoint tolerates a world without a news
  board. No deletion/reconciliation of dropped content (2d). *2c.5 (done, 2026-08-21):* the 8a proof as a CI
  gate. **Phase 2c is closed: 8a, 8b and 8c are all green in CI.**
- **⟂ Drop point.** After 2c the engine is world-agnostic-operational (builds + boots world-empty, loads a
  foreign world). Enough for M11 and the release model. **Reached 2026-08-21.** Deferred past it, by decision:
  dropped-content reconciliation / world update semantics, item and board provenance, the presentation loader
  (ledger #4), hot world replacement — all 2d+.
- **2d+ — Remaining content + versioning.** Behaviors, config/balance, assets/lore behind the loader; world
  update/versioning semantics; exporting local divergence to a new world version; (later) multi-world/swap.

## 7. Invariants (the design contract)

1. **The engine builds and boots with no world** (8a/8b) and runs a foreign conformance world (8c) with no
   engine-code change. `EngineState=READY` with `WorldState=NOT_LOADED` is a **healthy** state.
2. **Two legitimate paths, one installer.** `ContentLoader` is the **only** path that *installs / reconciles a
   packaged world or world version* into persistence. **Runtime deputy authoring** may mutate an
   already-loaded world through engine-governed admin APIs, under the *same* validation and commit→publish
   discipline (Phase 1). Installation and authoring are distinct, both valid.
3. **Three storage categories, explicitly.** *Schema* (tables) is engine (`db/migration`). *Engine
   operational/bootstrap rows* (loader bookkeeping, migration state, system metadata, any bootstrap admin
   identity) are engine — **enumerated in an allowlist** and valid **world-empty**. *Gameplay/content rows*
   are World. No row is forced into World to preserve a slogan.
4. **World content enters via the contract, never as engine Java or a Flyway migration.** Flyway defines
   *tables only*; world content is loaded (installation) or authored (deputy), always mapped by the engine.
5. **Staged, then activated — under maintenance.** Installation stages content before mutating the database,
   and **gameplay is unavailable while `WorldState=LOADING`** (an exclusive maintenance operation), so no one
   observes intermediate DB state. A world reaches `READY` only after staged content validates, the DB portion
   commits, and runtime/asset activation succeeds; an initial-load failure leaves no world active. No
   cross-medium byte-atomic rollback is required. **Online replacement of an already-active world** — keeping
   the old world playable until the new one activates — needs versioned/shadow persistence the current schema
   lacks, and is **deferred to 2d+** with its own visibility/rollback semantics; ADR-0004 does not solve hot
   world upgrades.
6. **Compatibility is its own surface.** A world declares `worldContractVersion` + required Behavior
   `apiVersions` + rule-pack requirements; the Behavior `apiVersion` **must not** double as the engine/world
   interface version. An incompatible world is refused, not half-loaded.
7. **A store is bound to one `worldId`.** Loading a different worldId into a non-empty store is refused unless
   an explicit reset/import operation prepared the store — collision protection even though multi-world is out
   of scope.
8. **Manifest version = installed baseline; divergence is tracked transactionally.** Deputy edits create local
   divergence (`dirty`/`localRevision`), never a silent rewrite of world identity — version identity survives
   authoring. A Tier-W deputy mutation and its `InstalledWorld` divergence update commit in the **same database
   transaction**, so the world can never diverge while the manifest still reads clean. (Applied as each
   authoring surface migrates behind ADR-0004; not a 2a retrofit of every admin endpoint.)
9. **The conformance world contains no Faela material** — engine-owned test vector, never shipped as a game.
10. **No world in the engine artifact** (8a; ADR-0003 Inv. 9): the `world/` tree is off the engine build path
    and the public engine ships world-empty.

## 8. Decisions resolved this round, and what stays open

**Decided — content format (A):** a **mixed, manifest-driven package** — structured data (JSON) + scripts +
assets, with the loader owning the schema mapping (`RoomContentLoader` etc.). **Raw SQL is a migration bridge
only** (permitted in 2b/2c while moving a type off the seed), never the canonical world contract — a world
must not know Faela's relational representation.

**Decided — version semantics (B):** `contentVersion` in the manifest is the **installed baseline**; live
deputy edits produce **local divergence** (`InstalledWorld.dirty`/`localRevision`), analogous to a git tag +
working-tree edits. Exporting/promoting that divergence into a new world version is 2d+.

**Still open (for review / implementation):**
1. **Loader mechanism per type** — JPA persist (validated, entity-coupled) vs bulk upsert (fast,
   schema-coupled); likely per content type.
2. **The exact engine-bootstrap allowlist** (Inv. 3) — enumerate which current seed rows are engine bootstrap
   vs world (e.g. is a bootstrap admin identity engine or world? depends on the auth model).
3. **World-update application** — full reload vs incremental delta, and how it reconciles with existing local
   divergence.
4. **Boot performance** — eager load at boot vs lazy/on-demand; does empty-boot + explicit load matter for M11.
5. **Answered (2c.4):** `world/faela-dev` *is* the (dev) Faela world; `db/dev` was only ever a bridge and is gone —
   accounts are a Tier-P dev fixture (`db/devfixture`), the site corpus a Tier-W bridge (`db/site`). Original
   question: **Is the dev seed *the* Faela world or a dev fixture?** (Whether `db/dev` becomes `world/faela` or stays a
   throwaway.)

---

*Optimises, in order: realise ADR-0003 Invariant 8 concretely · installation AND authoring both first-class ·
honest staged-then-activated semantics over unachievable cross-storage atomicity · a compatibility surface
that isn't the Behavior ABI · world-identity safety · schema/bootstrap/world storage clarity · every phase
shippable with the dev stack never broken · no speculative multi-world work.*
