# ADR-0003 — Platform / World Separation (world-agnostic MUD engine)

- **Status:** **Accepted** (2026-08-19, after two adversarial-review rounds; Invariant 4 corrected to the
  optionality-aware inward-dependency topology at acceptance).
- **Date:** 2026-08-19
- **Milestone position:** implementing this ADR (Phases 0–2 at least) is the **architectural milestone
  immediately preceding M11 — Public Web Readiness**, since M11's public artifact *is* the world-empty engine.
- **Builds on:** [ADR-0001](0001-behavior-execution-contract-v2.md) (the Behavior ABI — the first deliberate
  platform seam) and [ADR-0002](0002-behavior-sandbox.md) (the sandbox, which already lives in Tier P).
- **Supersedes (on one axis):** `../repository-separation-plan.md` §7 content-classification + denylist —
  see §9.5. That plan keeps authority over *topology*; this governs *what is in the published tree*.

> The third separation axis. `repository-separation-plan.md` answers *where* source publishes (private dev →
> public shelf); `faela_architecture_and_long_horizon_vision.md` answers *how* the world is presented
> (text→2D→desktop). **This answers what is engine vs world** — and fixes the released artifact as the engine.

---

## 1. Decision & scope

**The released public source is the world-agnostic Faela MUD engine** *(owner decision, 2026-08-19)*. It
contains the **platform**, the **core MUD model**, and **reusable generic rule modules**; it contains **no
Faela world instance**. Faela-the-world lives only in the private dev repo. The public product is
*Faela, the engine* — something an unrelated MUD world could build on — not a redacted copy of one game.

Precisely: **world-agnostic ≠ game-agnostic.** The engine is unapologetically MUD-domain-specific (it knows
rooms, actors, items, guilds, movement). "World-agnostic" means it encodes *no particular world's* fiction,
map, vocabulary, or balance — not that it is free of a game domain. Framing the target this way makes the
Tier-R boundary (§2, §5) answerable by rule instead of taste.

**This supersedes the repo plan's denylist/curated-snapshot content model:** the release stops being "snapshot
the game, remove the private rows" and becomes **"publish the engine, proven world-empty."** The owner has
accepted the trade — a little more work each release (extract + prove) in exchange for a structurally safer,
allowlist-shaped publication (§5, Inv. 9).

**This phase draws the seam and moves the lowest-coupling content; it does not split modules.** The
destination is now fixed (a genuinely world-free engine artifact is required by the release model, so a real
consumer — the public engine — *exists by decision*), but the path there stays low-risk-first (§6).

## 2. The tiers

Faela is a **gradient**, not "engine + content." Naming the tiers governs the gradient.

- **Tier P — Platform** (world-agnostic; not even MUD-specific where avoidable). `faela-security`; the
  scripting engine/ABI/sandbox (ADR-0001/0002); persistence framework + Flyway; REST/JAX-RS + WebSocket
  transport; the command **dispatch** mechanism (`CommandRunner`/`CommandFactory` machinery, permission
  envelope, Behavior fallback); health/quarantine; the deputy authoring tools; the presentation contracts
  (`ScriptContract`, REST/JSON shapes, future semantic events).

- **Tier R — Rules** (the MUD *system*), split in two:
  - **R-core** — semantics the MUD runtime fundamentally assumes: the room graph + actor location, and the
    primitives `look` / movement / `say` / inventory-&-container interaction. The engine cannot meaningfully
    run without these.
  - **R-pack** — reusable, **optional** rule modules a third-party world may take or leave: guilds,
    shops/economy, equipment/wielding, hunger/thirst, riding, boards. **Ships in the public engine, but is
    *not* in the minimal boot dependency graph.**

- **Tier W — World** (the "game"): the room graph *instance*, item definitions, NPCs, guild *instances* +
  ranks, quests/scheduled events, the deputy **Behaviors** (`mm_methods`) and patterns, the **lore**, the
  **theme/skin** (Wayfarer's Codex), the **vocabulary** (emotions/adverbs), balance values/currency names,
  help text, and the seed world (`db/dev`).

```
Public engine tree                    Faela private world
├── Platform (P)                      ├── world data (rooms/items/NPCs/guild instances)
├── Core MUD rules (R-core)           ├── Behaviors + patterns (scripts)
└── Optional generic rule packs       ├── lore
    (R-pack)                          ├── vocabulary (emotes/adverbs)
                                      ├── balance / config / help text
                                      └── Faela-only rules
```

## 3. The seam (the interface, not a folder)

World content reaches the engine through a **versioned interface**, never through engine Java:

1. **The Behavior ABI** (`ScriptContract` / `execute(ctx)`, ADR-0001) — world behaviour as scripts.
2. **The schema** (`db/migration`) — the engine defines the *tables*; the world supplies the *rows*.
3. **Config** (MicroProfile) — instance knobs.
4. **REST/JSON + WebSocket shapes** — how clients/projections read the world.
5. **(Future) semantic events** — the vision doc's richest platform→world→client contract.
6. **(New, implied by Inv. 8)** a **world-load contract** — `WorldProvider` / `WorldManifest` schema /
   `ContentLoader` — by which a world instance is *loaded into* a running engine.

## 4. Coupling inventory (where reality violates the seam today)

| Coupling | Where | Should be | Severity |
|----------|-------|-----------|----------|
| **Emotes triple-baked** | `constants/Emotions.java` + `constants/Adverbs.java` + per-gesture classes (`BowCommand`/`CurtseyCommand`/`EyebrowCommand`/`EmotionCommand`…) | W vocabulary, via an R-pack generic emote mechanism | **High** — content as Java ([[feelings-adverbs-admin-backlog]]) |
| **Seed world in the build tree** | `db/dev/R__seed_dev.sql` | W (a world data tier the engine loads) | **Medium** |
| **Built-in command set is unsorted** | ~41 classes in `mmud.commands`, one registry mixing all tiers | classify P / R-core / R-pack / W (below) | **Medium** |
| **Theme + lore compiled/served by engine** | FreeMarker corpus, Old-Pages classpath fragments | W | **Low–Medium** |
| **Karchan-era identifiers** | `mmud.*`, `mm_*`, `karchangamePU` | naming only | **Accepted / do-not-touch** (repo-plan ruling) |

**The `CommandFactory` registry is the concrete test case** — it mixes navigation, social gestures, chat,
guild admin, item mechanics, bodily state, economy, and authored verbs. Classify by *class*, not by "seems
common":

| Class | Examples | Destination |
|-------|----------|-------------|
| Platform mechanism | parse/dispatch, command registration, permission envelope, Behavior fallback | **P** |
| MUD primitives | `look`, movement, `say`, inventory/container interaction | **R-core** |
| Optional generic rule systems | guilds, shops/economy, equipment/wielding, hunger/drink, riding, boards | **R-pack** |
| World policy/content | prices, currency values/names, guild instances/ranks, help text | **W** |
| Expressive authored vocabulary | bow, curtsey, eyebrow, emotions/adverbs | **W** (driven by a generic emote mechanism) |
| Lore/quest verbs | anything whose meaning exists only because Faela exists | **W** |

## 5. Invariants (the design contract)

1. **Content plugs into the engine; the engine never imports content.** No Tier-P/R class names a Faela room,
   NPC, quest, currency, or authored verb.
2. **World content is data / script / config / asset — never engine Java.**
3. **The seam is a versioned interface**, extended additively (Behavior ABI `apiVersion`, schema via Flyway,
   REST/JSON shapes, the world-load contract, future semantic events). Breaking a contract is a version bump.
4. **Dependencies point inward (optionality-aware).** Because R-pack is *optional*, the arrow is not a single
   chain — a world that wants no guilds/economy/riding must not conceptually depend on the R-pack tier.
   Precisely: **R-core** may depend only on Platform; **R-pack** may depend on R-core, Platform, and its own
   internals; **World** may depend on Platform, R-core, and any R-packs it *elects* to use. **Platform and
   R-core never depend on R-pack or World; R-pack never depends on World.** **Cross-pack dependencies are
   prohibited by default** — if two packs need a shared abstraction, promote it deliberately into R-core/
   Platform rather than silently coupling the packs (else optionality decays into a ball of packs). The
   future architecture-test matrix:

   | Source | May depend on |
   |--------|---------------|
   | **P** (Platform) | P |
   | **R-core** | P, R-core |
   | **R-pack** | P, R-core, same-pack internals |
   | **W** (World) | P, R-core, *selected* R-packs, W |
5. **Draw before move.** Classification + guardrail tests land before any relocation.
6. **Karchan-era names are out of scope** — a *boundary* exercise, not a rename.
7. **The seam serves three consumers at once:** hardening (harden P hardest, then R), worldbuilding (author
   against a frozen surface), release (the public product *is* the engine). A boundary that fails any is suspect.
8. **The engine is world-agnostic *operationally* — a three-part gate.** It may require a world *contract*
   without requiring a world *instance* (§3.6): needing a `WorldProvider` / `WorldManifest` / `ContentLoader`
   and a `WORLD_NOT_LOADED` state is fine; needing room #1, `"Faela"`, `Marvin`, the Codex, a default guild,
   or a starter sword is not.
   - **8a — Build independence:** the engine compiles/packages with **zero Tier-W inputs**.
   - **8b — Empty boot:** the packaged engine starts with **no world installed** and reaches an explicit
     healthy state (`ENGINE_READY` / `WORLD_NOT_LOADED`); admin/health/loading facilities work; gameplay may
     correctly be unavailable.
   - **8c — Substitute-world proof:** a tiny **engine-owned conformance world** with *no Faela material* (~2
     rooms, 1 actor, 1 item; `look`/move/`say`) loads and is exercised **without changing engine code**. This
     is **test-fixture** material — never the default public game world. ("Boots empty" proves Faela isn't
     required; "boots a foreign fixture" proves the content interface actually works — different claims.)
9. **The public engine contains no Faela world — allowlist-shaped, proven per release.** Publication is
   "**known engine inputs = public tree**", not "private tree minus forbidden things". Each release proves it
   by build + boot (8a/8b/8c) + a content scan; a Tier-W leak is a release-blocking defect (as a secret leak
   is in the repo plan).

**Tier-R classification rule (resolves the old §9 #2):** *Tier R belongs in the public engine when it defines
reusable MUD semantics independent of any authored world. Tier R may contain optional rule modules; inclusion
in the public source does not imply membership in the minimal boot dependency graph. World-specific policy,
vocabulary, values, instances, narrative meaning, and authored verbs remain Tier W.* Classify each capability
with four questions:
1. Could a completely unrelated fantasy/sci-fi/etc. MUD use this unchanged?
2. Does changing it alter game-*system* semantics, or merely this world's authored state?
3. Does it contain fixed fiction/balance/vocabulary belonging to an *author* rather than an engine developer?
4. Must the *minimal* engine depend on it, or is it an optional reusable rule pack?

## 6. Phasing (low-risk-first; each shippable; explicit drop point)

- **Phase 0 — Draw + guard.** Ratify tiers + invariants. Add a **build-gating guardrail** (an architecture
  test asserting Tier-P/R-core packages reference no Tier-W content), and an `ARCHITECTURE.md` tagging each
  package's tier. *No code moves.* This alone scopes hardening and worldbuilding.
- **Phase 1 — Emotes to data (canonical first move).** Execute [[feelings-adverbs-admin-backlog]]: emotions/
  adverbs → DB + admin workspace; collapse the per-gesture classes into one data-driven emote command
  (an R-pack mechanism consuming W vocabulary). Proves the pattern on the least-risky content.
- **Phase 2 — Name the world data tier + the world-load contract.** Define how world content is expressed/
  located (a `world/` tree the engine *loads*, distinct from `db/migration` which stays engine) and the
  `WorldProvider`/`WorldManifest`/`ContentLoader` seam that makes Inv. 8b/8c possible.
- **Phase 3 — Sort Tier R.** Classify the command set + mechanics into P / R-core / R-pack / W per §5.
- **⟂ Drop point.** After Phase 2 the seam is drawn, guarded, and proven once — enough to guide hardening,
  worldbuilding, and the release split. **Exit criterion (changed):** physical module extraction no longer
  waits on a *hypothetical* second game — the public engine is a real consumer, so the release must eventually
  produce a genuinely world-free artifact/tree. That does not mean a new Maven module tomorrow; it means
  physical separation now has a concrete reason to exist **once the logical seam is ready** (Phase 4+).

## 7. How this serves the imminent passes

- **Hardening** is scoped, not spread thin: Tier P earns the highest bar (attack surface *and* reusable
  asset), R next; Tier W is reviewed for correctness + spoilers, not pen-tested.
- **Worldbuilding** targets a declared surface (Behaviors, data, config) and cannot reach back into engine
  Java — so it can't quietly fork the platform.
- **Release** ships the engine, proven world-empty — a stronger guarantee than a denylist (nothing to forget
  to exclude), at the cost of the engine genuinely running without Faela (Inv. 8). It also gives the public
  repo a real identity: *Faela, the engine*.

## 8. Out of scope (here)

Physical module extraction; a published `faela-engine` artifact; renaming Karchan-era identifiers; the
semantic-event system (its own design); any repo-topology change (the other plan). No code moves in Phase 0.

## 9. Open decisions / to verify

1. **Owner ratification — DONE (2026-08-19):** Accepted after the Invariant-4 correction. Phase 0 begins.
2. **Tier-R sorting** is now governed by the §5 rule + four questions; the per-command classification is
   Phase 3 execution, not an open architectural question.
3. **World data-tier format & location** (Phase 2): shape of the `world/` tree + the world-load contract.
4. **GPL / licensing — verify with counsel; make no novel claims.** Findings so far: `LICENSE` is the GPLv3
   text; inherited file headers say *"version 3 or, at your option, any later version"* (e.g. `CommandFactory`);
   the README says simply *"GPL-3.0"*. Before any SPDX-style assertion, **audit the governing notices/provenance**
   (`-only` vs `-or-later`) rather than infer from the root `LICENSE`. On framing:
   - **Do not** say "hosted ⇒ no distribution obligation." GPLv3 says mere network interaction without transfer
     is not *conveying* — **but** Faela ships an Angular frontend. Safe wording: *"Mere remote use of the
     server-side engine does not itself convey the server program under GPLv3. Any covered code actually supplied
     to users — including downloadable binaries or client-side program code — must be analysed separately as
     conveyance."*
   - **Do not** treat runtime-loading as a legal safe harbour. Combined-work analysis considers the interface's
     nature and the intimacy of communication, not solely whether code is compiled into one file — and Behaviors
     call a rich host API via `ctx`. Safe wording: *"Physical and operational separation is required by Faela's
     architecture and release policy. Its effect on copyright/license scope is not assumed; world assets, data,
     and Behavior scripts receive an explicit licensing determination before public distribution."*
   - Creative assets (art/audio/prose) may be separately licensed in principle. **Get actual legal review before
     any public distribution or licensing assertion.** Fold the outcome into `repository-separation-plan.md` §4.
5. **Reconcile `repository-separation-plan.md`.** Its §7 content-classification + §8 denylist assumptions are
   superseded by the allowlist "publish the engine, proven world-empty" model. That plan **retains** authority
   over topology, provenance, curated-release mechanics, the mutation-safety gate, secret scans, and one-way
   publication; update its content sections once this ADR is accepted so the two agree.

---

*Optimises, in order: a boundary true to today's messy reality · serving the hardening + worldbuilding +
release passes about to run · every phase shippable · physical seams only when earned · no Karchan-era
renames · no speculative architecture · no invented legal doctrine.*
