# ADR-0001 — Behavior Execution Contract v2 (`execute(ctx)`)

- **Status:** Accepted (2026-08-18) — gate decision for A4.4b; v2.0 implementation authorised.
- **Date:** 2026-08-18
- **Deciders:** project owner; drafted with Claude
- **Supersedes:** none — this begins the ADR log for Faela.
- **Context class:** architectural seam. Follows the design-contract method (numbered invariants,
  low-risk-first phasing with a drop point, adversarial review before build).

> This is the output of the A4 **decision gate**. It settles *what the contract is*. It does **not**
> authorise building all of scripting v2 — see §9 (Out of scope) and §10 (Phasing). Nothing here is
> implemented until this ADR is approved.

---

## 1. Decision

Freeze a deliberately small **v2 Behavior execution contract** with a single entry point:

```javascript
function execute(ctx) {
    // ...
}
```

The difference between a command and a scheduled event becomes **data in `ctx`**, not a different
JavaScript ABI. v1 (`command(person, command)` / `event(person|room|)`) stays alive through a
`LegacyBehaviorAdapter`; each Behavior carries an `apiVersion` and the runtime dispatches on it. We
implement **only** the `COMMAND` and `SCHEDULE` triggers against v2 now, then build A4.4b's sandbox
against this stable contract so the hard simulation work is done **once**.

## 2. Why now (and why not more)

The sandbox (A4.4b) is the first A4 piece whose implementation is *shaped by the scripting API itself*.
Everything through A4.4a — authoring, revisions, health, authoritative validation — is independent of the
ABI and already delivered. Building a faithful simulation around the v1 multi-shape ABI would mean
building it, then rebuilding it when triggers/items/NPCs/domain-events/world-memory/capabilities arrive.

The counter-risk is turning the gate into "build all of scripting v2." We explicitly reject that. We
freeze the **smallest useful execution envelope** — enough to run today's two triggers — designed so the
future can be *added* rather than *reshaped*.

---

## 3. The contract

### 3.1 Entry point

A v2 Behavior defines exactly one top-level function:

```javascript
function execute(ctx) { /* ... */ }
```

There are **no global bindings** in v2. All world access arrives through `ctx`. (This strengthens
Contract #5a: source load is pure by construction — there is nothing global to touch at the top level.)

### 3.2 `ctx` shape

```text
ExecutionContext (ctx)
├── apiVersion : number            // 2
│
│   ── why / who / what / where / with-what / when  (the "context" half) ──
├── trigger
│   ├── kind      : "COMMAND" | "SCHEDULE"   // open enum (§8)
│   └── bindingId : number | null            // the UserCommand / Event id that fired this
├── actor    : Person | null        // who CAUSED this invocation
├── subject  : Person | null        // whom/what this invocation is ABOUT
├── room     : Room   | null        // spatial context
├── args     : object               // trigger-specific structured arguments
├── now      : Now                   // structured execution time (§3.4) — NOT a bare string
│
│   ── world access (the "world" half) ──
├── persons  : Persons              // same proxies as v1 globals
├── rooms    : Rooms
├── items    : Items
└── world    : World
```

The **context half** (`trigger/actor/subject/room/args/now`) and the **world-access half**
(`persons/rooms/items/world`) are deliberately separate. The world half is where a future capability
model narrows authority (§8); the context half is where future triggers add meaning.

### 3.3 Field semantics by trigger (nullability is part of the contract)

| field    | `COMMAND`               | `SCHEDULE` (person focus) | `SCHEDULE` (room focus) | `SCHEDULE` (no focus) |
|----------|-------------------------|---------------------------|-------------------------|-----------------------|
| `actor`  | the player              | `null`                    | `null`                  | `null`                |
| `subject`| `null` (see note)       | the person                | `null`                  | `null`                |
| `room`   | actor's room            | person's room             | the room                | `null`                |
| `args`   | `{raw, command}`        | `{}`                      | `{}`                    | `{}`                  |

`args.raw` is the exact text the player typed; `args.command` is the (currently identical) normalised
command string — kept as two fields so a future grammar can populate structured args without changing the
envelope. A Behavior must treat any `ctx` field it reads as possibly `null` per this table.

**`subject` for `COMMAND` is `null`, deliberately — not `= actor`.** `subject` means "whom/what this
invocation is *about*", which for a command is only known once a command grammar parses a target
(`give sword to Marvin`). Until then it is genuinely undetermined, and `null` says exactly that. Setting
it equal to `actor` would be a coincidence no Behavior could safely rely on, and would force a version
bump (or a third field) the day a real target appears. A command Behavior that needs "who typed this"
reads `actor`; `subject` stays reserved for the future grammar to populate — an additive change (§8), no
bump. (For `SCHEDULE` person-focus, `subject` *is* the focused person — there the "about whom" is known.)

### 3.4 `ctx.now` is structured, and the sandbox sets it

`SCHEDULE` Behaviors are exactly the time-sensitive ones, and v1 gave scripts *no* clock at all, so this
is new surface worth getting right. `ctx.now` is a small structure, not a bare ISO string, so a Behavior
asking "is it night?" reads a field instead of parsing text:

```text
Now
├── iso        : string   // ISO-8601, for display/logging
├── epochMillis: number   // for arithmetic/comparison
├── year       : number
├── month      : number   // 0–11  (matches the Event scheduler convention)
├── dayOfMonth : number   // 1–31
├── dayOfWeek  : number   // 1–7, Sunday = 1  (matches the Event scheduler convention)
├── hour       : number   // 0–23
└── minute     : number   // 0–59
```

The calendar fields intentionally use the **same conventions as the existing `Event` schedule matcher**
(`month` 0–11, `dayOfWeek` 1–7 Sunday=1), so schedule logic and "now" speak the same language. Because the
sandbox test-builder must be able to *set* the clock (§6 shows "Time: 19:00"), `now`'s type is part of the
**sandbox contract**, not an implementation detail — the sandbox constructs a `Now` from the deputy's
chosen time exactly as production constructs it from the server clock.

### 3.5 Return contract (unified)

`execute(ctx)` returns either:

- a **display object** `{ title?, image?, body? }` (the getter-form `getTitle()/getImage()/getBody()` is
  also accepted, as today), or
- `null` / `undefined`.

Interpretation by the runtime:

- `COMMAND`: the display is rendered to the player; `null` means "no custom display — show the actor's
  room" (identical to v1 `command`'s behaviour today).
- `SCHEDULE`: the return is **ignored** (world side effects are the point).

This unifies v1's two different returns. It is safe: v1 `command` already returns the display object, and
v1 `event`'s `boolean` return is **discarded at every call site** today (`EventsRestService.events`,
`EventsService.runSingleEvent`), so no meaning is lost.

---

## 4. Versioning & v1 compatibility

- Each Behavior carries **`apiVersion`** (new column on `mm_methods`, default `1`). Existing Behaviors
  stay `1`; Behaviors authored by the v2-aware Studio default to `2`.
- **`apiVersion` is fixed at create and immutable via the normal edit path.** A plain edit changes source
  only, never the version — so a Behavior can never silently become "v2 with no `execute`" (which the
  A4.4a syntax gate would pass, then fail at runtime into quarantine). The *only* mutator is the explicit
  **Convert-to-v2** action (v2.1), which validates that the converted source defines `execute` (the
  binding-time entry-point check for the target version) **before** it flips the version, and refuses
  otherwise. Until that action exists, the version cannot change after create.
- The runtime **always constructs an `ExecutionContext`**. It then dispatches on the Behavior's version:
  - `apiVersion = 2` → call `execute(ctx)` natively.
  - `apiVersion = 1` → a **`LegacyBehaviorAdapter`** unpacks `ctx` into the legacy call and installs the
    v1 globals for that call only:
    - `COMMAND` → `command(ctx.actor, ctx.args.command)`.
    - `SCHEDULE` → **strict precedence**: `subject` non-null ⇒ `event(ctx.subject)`; else `room` non-null
      ⇒ `event(ctx.room)`; else `event()`.

  The precedence is unambiguous *because of the §3.3 table, not in spite of it*: person-focus is the only
  SCHEDULE case with a non-null `subject`, so the `subject`-first rule selects `event(person)` there even
  though `room` is also set (the person's room); room-focus has `subject = null` and falls through to
  `event(room)`; no-focus falls through to `event()`. This precedence is **part of the contract** — the
  adapter derives the variant from `ctx` alone (so the sandbox, which only has `ctx`, adapts v1 identically
  to production) rather than needing a side-channel focus. Note this rule is independent of Fix-1's
  `COMMAND.subject = null`, since it governs only the `SCHEDULE` branch.
- There is **no flag-day**. A persistent world with authored content must never have its scripting ABI
  changed underneath it. Migration is deliberate and later; v1 remains supported until it is worth
  removing.

`ScriptContract.API_VERSION` — foresight until now — becomes a real protocol concept: the contract
endpoint advertises both v1 and v2, and the Studio knows which contract a Behavior is written against.

---

## 5. Server owns context construction

The deputy's source never builds `ctx`. The engine constructs it from **authenticated live state**:
`actor` from the session/dispatch, `room` from the actor/focus, `args` from the server-parsed command,
`now` from the server clock, `bindingId` from the resolved binding. A Behavior therefore cannot forge who
it is acting as, where, or (later) with what authority. This is the anchor for the future capability
model.

## 6. The sandbox consumes exactly this contract

A4.4b builds a `SandboxExecutionContext` with the **identical shape** (`trigger/actor/subject/room/args/
now` + `Sandbox*` world doubles) and calls `execute(ctx)` — for v1 Behaviors, via the same
`LegacyBehaviorAdapter`. The Studio Test tab becomes a **context builder** (pick trigger, actor, room,
command / focus, time → run → observe sandbox state + `SideEffect` journal), which does not need
redesigning each time Faela learns a new way to invoke a Behavior. The parity gate (Contract #6) and the
isolation test (Contract #5) attach to this single contract.

---

## 7. Validation & health under v2 (extends A4.4a)

- A v2 Behavior's **required entry point is `execute`** (not `command`/`event`). `BehaviorBindings` /
  `BehaviorValidator` / the binding-time check become **`apiVersion`-aware**: v2 bound ⇒ require
  `execute`; v1 bound ⇒ require `command`/`event` as today; unbound ⇒ syntax only.
- The A4.4a save gate (reject invalid syntax; missing-entry advisory) and A4.3 health/quarantine apply
  unchanged — they key on the Behavior, not the ABI. Because `apiVersion` is immutable via edit (§4), a
  save can never move a Behavior to a version its source does not satisfy; only the validated
  Convert-to-v2 action can change the version, so there is no "flipped to v2 without `execute`" hole.
- The one security envelope (`ScriptContextFactory`) governs v2 execution too; validation still installs
  **no** globals (in v2 there are none to install), discovering `typeof execute === 'function'`.

---

## 8. Extension rules (how the future attaches without churn)

- **Additive, no version bump** when a new field's *absence is the safe default* and existing Behaviors
  ignore it: e.g. later `ctx.history`, `ctx.state`, `ctx.capabilities`, `ctx.event`. A v2 Behavior must
  tolerate unknown/absent optional fields.
- **`trigger.kind` is an open enum.** Adding `DOMAIN_EVENT | ITEM | NPC | MANUAL | SYSTEM` later does
  **not** bump `apiVersion`; a v2 Behavior must treat an unrecognised `kind` defensively.
- **Version bump required** when an existing field's meaning or nullability changes, a field is removed
  or repurposed, or a new field's absence would change behaviour.
- The **world half** is the natural authority boundary: later, `ctx.world/state/history` can be
  constructed per the Behavior's declared capabilities. v2 must not be shaped in a way that prevents this
  (hence world access lives on `ctx`, not as ambient globals).

---

## 9. Explicitly out of scope for v2 (deferred, will consume this contract later)

Domain Events; World Memory (`ctx.history`); capability declaration + enforcement (`ctx.capabilities`);
typed/persistent `ctx.state`; a new command grammar / structured `args`; item & NPC triggers; reactive
triggers. **v2 ships `COMMAND` + `SCHEDULE` only.**

---

## 10. Phased implementation (after this ADR is approved)

Low-risk-first, each phase shippable; **v2.0 is itself a valid drop point** (adapter + `execute(ctx)`
running the two live triggers) even before the sandbox, and A4.4b remains the ultimate drop point.

- **v2.0 — Engine plumbing (backend, behaviour-preserving for v1).**
  `ExecutionContext` (server-owned builder) + `BehaviorEngine.dispatch(method, trigger, focus…)` that
  branches on `apiVersion`; `LegacyBehaviorAdapter` for v1; Flyway V6 `api_version` on `mm_methods`
  (default 1). Route `COMMAND` (`ScriptCommand`) and `SCHEDULE` (`EventsRestService.events`,
  `EventsService.runSingleEvent`) through the engine. `apiVersion`-aware validation/binding checks.
  Gate: **every existing v1 Behavior runs unchanged through the adapter under both triggers** (the real
  regression risk — the existing RunScript/command/event tests must stay green, now exercised via the
  engine+adapter path); and a hand-written v2 Behavior runs both triggers.
- **v2.1 — Studio awareness (frontend).** Editor knows `apiVersion`; new Behaviors default to v2 with an
  `execute(ctx)` scaffold; contract endpoint advertises both; an "API: v2 / Legacy v1" badge.
  (Convert-to-v2 tooling deferred.)
- **A4.4b — Sandbox against v2.** `SandboxExecutionContext` + `Sandbox*` doubles + `POST …/{name}/test`
  + Test tab (context builder), parity- and isolation-tested. v1 runs via the adapter.

---

## 11. Invariants (the design contract v2 must hold)

1. **One v2 entry point:** `execute(ctx)`. Trigger differences are data in `ctx`, never a different ABI.
2. **Server owns `ctx`.** Deputy source never forges `actor`/`room`/`args`/(future) capabilities.
3. **`ctx` is an extensible envelope**, with the *context* half separate from the *world-access* half.
4. **`apiVersion` is a real, per-Behavior protocol version**; the runtime dispatches on it.
5. **No flag-day.** v1 stays alive via `LegacyBehaviorAdapter`; authored content's ABI is never changed
   underneath it. Migration is deliberate and later.
6. **The sandbox consumes exactly this contract**, so the hard simulation is built once.
7. **Additive extension only when absence is the safe default;** meaning/nullability changes bump the
   version.
8. **v2 scope is `COMMAND` + `SCHEDULE` only;** everything in §9 is deferred.
9. **One security envelope** (`ScriptContextFactory`) governs all v2 execution; validation installs no
   globals (there are none in v2).
10. **Unified return:** `execute` returns a display object or `null`; `SCHEDULE` ignores it. (v1's
    `event` boolean is already discarded, so nothing is lost.)

---

## 12. Consequences

- **Positive:** the sandbox and every future trigger attach to one stable seam; the capability boundary
  has a home; `apiVersion` becomes meaningful; existing content keeps running.
- **Cost:** an added engine indirection (`BehaviorEngine` + adapter) and a new column now, before the
  sandbox pays it back. Two code paths (native v2 + adapted v1) until v1 is retired.
- **Risk:** the `actor`/`subject` distinction is a bet on future triggers. Mitigated by keeping v2 tiny,
  both fields present-but-nullable from day one, and — per Fix-1 — `subject` left `null` for `COMMAND`
  rather than coincidentally equal to `actor`, so a future command grammar populates it as an additive
  change (§8) with no bump. If the distinction proves wrong entirely, §8 permits a version bump.

---

## 13. Implementation cautions (binding test obligations for v2.0)

Accepted alongside the ADR; these are contract-level guarantees the v2.0 tests must prove, not optional
polish.

1. **The context half is read-only to the Behavior.** `ctx.trigger`, `ctx.args`, and `ctx.now` (and
   `ctx` itself) are exposed so a Behavior cannot mutate them — `ctx.trigger.kind = "SCHEDULE"` or
   `ctx.args.command = "…"` must not alter the engine's conception of the invocation. Context *describes*
   the invocation; a Behavior cannot rewrite it mid-execution. (Implementation: `ProxyObject`s whose
   `putMember` throws. The world half — `persons/rooms/items/world` and the `actor/subject/room` wrappers
   — remains mutable, because mutating the world is the whole point.)
2. **`ctx.room` is a snapshot of spatial context at construction, not a live alias for
   `ctx.actor.getRoom()`.** If a Behavior calls `ctx.actor.setRoom(other)`, `ctx.room` must still be the
   room the invocation was constructed in, while `ctx.actor.getRoom()` reflects where the actor is now.
   (Implementation: build `ctx.room` from the focus room entity captured at construction, independent of
   the actor's mutable room field.) A test asserts the divergence.
3. **`ctx.now` is a single execution timestamp, not a live clock.** Two reads of `ctx.now.epochMillis`,
   before and after arbitrary work, must be equal — the Behavior was invoked *at* a time; it is not
   carrying a clock service. A test asserts stability. (This is also what lets the sandbox pin a
   deterministic clock.)
4. **`bindingId` stays a plain id disambiguated by `trigger.kind`** for v2 (`kind` says whether it is a
   `UserCommand` or an `Event`). No change now; if future trigger classes ever share a `kind`, add
   `trigger.bindingType` additively (§8) rather than overloading the integer.

### v2.0 acceptance criterion — differential v1 parity (the primary gate)

"Every existing v1 Behavior runs unchanged" is the **main** v2.0 acceptance criterion, not one test among
many. For each of the four legacy shapes — `command(person, command)`, `event(person)`, `event(room)`,
`event()` — a differential test runs the **same source / same fixture / same invocation** two ways and
asserts equivalence:

```text
legacy direct RunScript outcome  ==  BehaviorEngine → LegacyBehaviorAdapter outcome
```

across: arguments received, globals present, return interpretation, side effects, thrown errors,
health/quarantine recording, and resource-limit behaviour. **If the adapter cannot reproduce v1 exactly,
v2.0 stops there.** (Implementation note: the surest way to reproduce v1 exactly is for the adapter to
invoke the *same* `RunScript` v1 code path with the same focus entities the engine would place in `ctx` —
so v1 execution is byte-for-byte today's path, merely routed through the engine seam.)
