# ADR-0002 — Behavior Sandbox (non-mutating test-run)

- **Status:** Accepted (A4.4b design contract — 2026-08-19, after two adversarial-review rounds)
- **Date:** 2026-08-19
- **Builds on:** [ADR-0001](0001-behavior-execution-contract-v2.md) (the v2 `execute(ctx)` contract).
- **Context class:** highest-risk phase of A4, and the plan's designated **drop point**. Design-contract
  method (numbered invariants, low-risk-first phasing, adversarial review before build).

> This settles *how the sandbox isolates and simulates*. It is the reason we took the A4 gate and froze
> `execute(ctx)` first: the sandbox is built **once**, against that stable contract.

---

## 1. Decision

Add a **non-mutating test-run** for Behaviors: a deputy picks a trigger, focus, and (for commands) a
command string and a clock, runs **the source currently in the editor** in the Studio, and sees its result
plus an **ordered journal of the side effects it *would* have caused** — with **zero** effect on the live
world (no DB row, no `.log` append, no websocket push).

The unit of test is the **editor buffer, not the persisted Behavior**. The workflow the sandbox exists to
serve is *edit → validate → test this buffer → inspect effects → save only when satisfied*; testing only
`Method.src` would force a save into the live world before the deputy can see what the new code does —
which, absent a draft/publish lifecycle, defeats most of the point. So the request carries the exact
`source` from CodeMirror; it is **ephemeral** and never persisted. For an existing Behavior the server
derives `apiVersion` from the persisted row (the client cannot forge it) and validates the submitted source
against that version before executing.

Isolation is **structural, not transactional**: `CommunicationService` writes a file and pushes a websocket
*outside* JTA, so a DB rollback cannot undo them. Instead we run against **standalone `Sandbox*` doubles**
that never touch live JPA / `CommunicationService` / files / sockets, backed by an **immutable snapshot →
mutable sandbox-local overlay → `SideEffect` journal**. The doubles present the **same JS-visible surface**
as the production wrappers (parity-enforced), and are handed to the Behavior through the **same v2 `ctx`**
(and, later, the same `LegacyBehaviorAdapter` for v1), so a test-run is the real dispatch path with a
different world authority.

## 2. The isolation model (the crux)

Three layers, per test-run:

1. **Immutable snapshot.** As the script navigates the world (`ctx.actor`, `ctx.persons.find('Marvin')`,
   `ctx.rooms.find(3)`), the needed entity state is read from the live DB **once**, into plain immutable
   snapshot values — **not** managed entities. Materialisation is lazy and cached in the `SandboxWorld` so a
   second `find` of the same target returns the *same* double (stable identity + one overlay). Nothing read
   is ever written back.

   **A snapshot is a *semantic* snapshot of everything the scripting API can read — not a projection of
   convenient columns.** 4b-i presents the whole surface, so every production *read* method must have a
   defined snapshot source. Concretely:
   - `PersonSnapshot` — name, sex, guild, room id, money, attribute map, inventory (item ids + item-def
     ids), worn/wielded relationships — whatever `Person`'s read surface (`getName/getRoom/getAttribute/
     inventory/…`) needs.
   - `RoomSnapshot` — id, the six exit room-ids, description, picture, title, image, attribute map, item
     membership (with item-def ids for `getItems(defId)`), and the occupant identities `sendMessage`
     targeting needs.
   - `ItemSnapshot` — id, item-definition, description, attribute map, containment state.

   (Exact Java record shapes are an implementation detail; the contract is that **no production read method
   is left without a snapshot source**.) The lookup proxies keep their **real semantics**, which are part of
   the contract, not incidental: `persons.find(name)` resolves a **currently-playing** person (a live
   session), *not* "a Person row exists" — so the sandbox's `SandboxPersons.find` must reproduce the
   playing-set semantics (materialising from the same source the live proxy uses), and this gets a semantic
   test just as mutation does. Getting this wrong would let a test find someone the live engine never could.

   **Mechanism (named, because the goal alone won't hold it).** The sandbox runs inside a deputy REST call
   that is class-level `@Transactional` on a live `karchangamePU` context, so an `em.find` would return a
   *managed* entity that a later flush could write. Materialisation therefore reads via **scalar/DTO
   projection queries** (`SELECT p.name, p.money, p.room.id FROM Person p WHERE …`, and companion projection
   queries for the attribute rows and the inventory item-def ids) — the query returns values, never entity
   instances, so nothing is ever managed. Where a projection is awkward, the fallback is `find` immediately
   followed by `em.detach` and a field copy into the snapshot record, retaining no managed reference. The
   sandbox path never calls `persist`/`merge`/`flush`. The isolation test (§6.3) is the backstop that
   asserts no DB row changed regardless.
2. **Mutable sandbox-local overlay.** State lives in an in-memory overlay keyed by entity: attributes,
   current room, money, inventory. **Reads consult overlay-then-snapshot**, so a write is visible to a later
   read in the same run (Invariant 3) — `setAttribute('x','y')` then `getAttribute('x')` returns `'y'`;
   `setRoom(r)` then `getRoom()` returns `r`. The overlay is private to `SandboxWorld`; the doubles never
   write it directly (see layer 3).
3. **Ordered `SideEffect` journal, written with the overlay at one choke-point.** A double's mutator does
   not touch the overlay itself — it builds a `SideEffect{kind, target, detail}` and calls the single
   `SandboxWorld.applyEffect(effect)`, which applies the overlay change **and** appends the journal entry
   atomically (§5). The overlay has no other writer, so the journal cannot fall out of step with the state.
   The journal is what the deputy sees; it is the observable output alongside the return.

No JPA `persist/merge/flush`, no managed entity retained past materialisation, no `CommunicationService`
call — so there is nothing to roll back and nothing escapes.

**Snapshot coherence (stated, not over-promised).** Materialisation is lazy — the actor at T0, a room at
T2, `Marvin` at T4 — so "snapshot" could in principle straddle several moments. But because the whole
test-run's materialisation happens inside the **one** `@Transactional` deputy call, and InnoDB's default
**REPEATABLE READ** establishes a consistent read view at the transaction's first read that all later plain
`SELECT`s read from, the lazy reads in fact observe a **single transaction-consistent point in time** — for
free, with no added locking. The guarantee we claim is therefore the strong one: *a test run observes a
transaction-consistent DB snapshot*. This rests on the single-transaction materialisation + REPEATABLE READ
assumption; if a future change materialised across multiple transactions, the honest fallback statement is
"lazy, individually stable per entity; cross-entity point-in-time atomicity not guaranteed" — and we would
say that rather than keep claiming more than holds.

**The assumption is a gate, not a footnote.** Because the ADR now *claims* transaction-consistency, 4b-i
must *prove* the precondition rather than trust the deployment: the integration gate asserts the effective
session isolation is `REPEATABLE-READ` (via `SELECT @@transaction_isolation` on the sandbox connection),
and the sandbox **fails closed** if it ever finds a weaker level. That converts "our compose stack happens
to run InnoDB defaults" into "the system verifies the assumption its guarantee depends on" — so a future
JDBC-pool or engine change that silently weakened isolation reds the build instead of quietly degrading the
snapshot claim (Invariant 12).

## 3. Standalone doubles (no delegation)

`SandboxPerson` / `SandboxRoom` / `SandboxItem` and the `SandboxPersons` / `SandboxRooms` / `SandboxItems`
/ `SandboxWorld` lookup proxies are **independent classes** — they do **not** extend or wrap the production
wrappers and hold **no** live entity. This is the mechanical guarantee behind isolation: a method that
falls through to a live object is impossible because *there is no live object to fall through to*. A missing
sandbox method is a **parity-test failure** (§6), never a silent live mutation.

`SandboxItems.createItem(defnr)` creates a **sandbox-local** item with a synthetic id (no DB row), matching
production's "transient item, not yet allocated" semantics; `addItem` then journals placing it.

## 4. Same contract, both ABIs

- **v2** — the server builds a `SandboxExecutionContext`: the identical `ctx` shape (ADR-0001 §3), whose
  world half is the `Sandbox*` proxies and whose `actor`/`subject`/`room` are `Sandbox*` doubles; `ctx.now`
  is the deputy-chosen clock (ADR-0001 §13.3 — this is why `now` is settable). It is run via the engine's
  v2 path with a **Sandbox host-access allow-list** built by the *same* `ScriptContextFactory` (Invariant
  9 of ADR-0001: one envelope, differing only in allow-list + bindings). No globals, exactly as production.
- **v1** — runs through the same `LegacyBehaviorAdapter`, with sandbox globals and a `SandboxPerson`/
  `SandboxRoom` focus, so a legacy Behavior test-runs identically to how it dispatches. *(Phased — see §8;
  v2 sandbox lands first since new authoring is v2.)*

**Same dispatch, but health-neutral.** A test-run is the real engine path — but A4.3 health/quarantine is a
property of **live** executions, not authoring experiments. A deputy deliberately running
`function execute(ctx){ throw new Error("testing"); }` must not walk the Behavior Healthy → Degraded →
Quarantined; a passing test must not reset a live failure streak. This falls out cleanly: `BehaviorEngine`
lets execution exceptions propagate and the *live call sites* own `MethodHealthService`, so the test
endpoint runs through the engine/core **without** invoking `MethodHealthService` at all — no
`recordFailure`/`recordSuccess`/`release`, no `failureCount`/`lastFailure`/`lastError`/`quarantined`
write. And because health never gates the test path, a **quarantined Behavior is still testable** —
otherwise the one tool a deputy needs to diagnose a quarantine would be unusable exactly when it matters.

## 5. The `SideEffect` journal vocabulary (v2.0 surface)

`{ kind, target, detail }`, ordered. The kinds must cover the **entire** production mutator surface — 4b-i
promises the whole JS-visible surface, so a mutator without a journal kind would be a silent gap. Auditing
`scripting.entities.{Person,Room,Item}` and the proxies, the mutators are messaging, attributes, movement,
money, inventory — **and `Room`'s world-topology setters** (`setWest/East/North/South/Up/Down`,
`setDescription`, `setPicture`; `title`/`image` are read-only). Kinds:

`MESSAGE_ROOM` · `MESSAGE_PERSON` · `MESSAGE_SELF` · `MESSAGE_ROOM_EXCL` · `SET_ATTRIBUTE` ·
`REMOVE_ATTRIBUTE` · `MOVE` · `TRANSFER_MONEY` · `ADD_ITEM` · `REMOVE_ITEM` · `CREATE_ITEM` ·
`SET_ROOM_EXIT` · `SET_ROOM_DESCRIPTION` · `SET_ROOM_PICTURE`.

`SET_ROOM_EXIT` carries `detail = { direction: WEST|EAST|NORTH|SOUTH|UP|DOWN, destination: <roomId|null> }`
(a **null** destination is the `setWest(null)` "remove the exit" case). These are real state, not just log
lines: the overlay holds the room's exits/description/picture too, so `ctx.room.setWest(other)` then
`ctx.room.getWest()` returns `other` **within the run** — which is exactly the write-then-read fidelity the
sandbox exists to reproduce (§6.2 asserts it).

**The journal records effects production *would have caused*, not calls the script attempted.** This is a
semantic rule, not just plumbing. A double's mutator first evaluates the operation under **production
semantics**; only if production would have *succeeded* does it record the effect. Take
`ctx.actor.transferMoney(999999, bob)` when the actor is broke: production returns `false` and moves
nothing, so the journal must **not** contain `TRANSFER_MONEY 999999 → Bob` — that is not something
production would have caused. The mutator returns/throws exactly what production would (here, `false`), the
overlay is untouched, and nothing is appended. (If a raw call/attempt trace is ever useful for diagnostics,
it gets a *separate* mechanism — it never contaminates the `SideEffect` journal.)

**One choke-point (structural completeness, not disciplined authoring).** "Every mutator remembers to
journal" is a convention, and conventions rot — the day a new double method mutates the overlay but forgets
the `journal.add(...)`, the headline output is silently wrong and no test necessarily catches it. So the
overlay and the journal are written by **one** method and no other: `SandboxWorld.applyEffect(SideEffect)`
performs *both* the overlay mutation and the journal append, atomically, and it is the **only** code path
that touches either. A double's `setAttribute`/`setRoom`/`transferMoney`/`addItem`/… validates the
operation under production semantics, and **on success** constructs the `SideEffect` and calls
`applyEffect`; on failure it returns/throws as production would and calls nothing. The double never mutates
its own fields; the overlay is private to `SandboxWorld` and has no other writer. Two properties then hold
by construction: (a) a successful state change **cannot** skip the journal (no other path touches the
overlay), and (b) a *failed* operation leaves **both** untouched. A new mutator physically cannot mutate
without producing a journal entry, and it must name a `kind` to build the `SideEffect` — the parity +
semantic tests (§6) still gate that the kind exists, but completeness no longer *depends* on those tests.

## 6. Testing (the five gates)

1. **Structural parity** (extend the A4.0 `ScriptApiSurface` harness): the JS-visible surface of each
   `Sandbox*` **equals** its production counterpart (`mmud.scripting.entities.*` / the `Persons/Rooms/
   Items/World` proxies) by method name + parameter shape. Drift fails the build — a missing double method
   would let a test-run behave unlike production.

   **4b-i strengthens the harness to include return shape.** The A4.0 `ScriptApiSurface.signature()`
   deliberately compares only name + parameter simple-types and *omits* return types (its javadoc says so),
   leaving return-equivalence to the semantic tests. That is too weak for the promise here: a
   `SandboxRoom.getRoom()` that returned some nonsensical type would still satisfy the name+params
   signature and pass. 4b-i extends the harness to compare, per method, **name + parameter count + parameter
   shapes + return shape + overloads**.

   **Comparator normalisation (or the strengthened gate fails on day one).** `SandboxRoom.getRoom()` returns
   a `SandboxRoom`, not a `Room`; `SandboxPerson.getRoom()` likewise. A naive return-type comparison would
   see `Room getRoom()` vs `SandboxRoom getRoom()` as drift and red the build even when the surfaces are
   perfectly parallel. The comparator therefore **canonicalises the `Sandbox` type-name prefix** on both
   sides before comparing: every `Sandbox<Name>` in a parameter or return type is folded to `<Name>`, so
   `SandboxRoom getRoom()` ≡ `Room getRoom()`, `SandboxItems getItems()` ≡ `Items getItems()`. Non-scripting
   types (`String`, `long`, `boolean`, the `SideEffect` journal type) are compared verbatim. The gate then
   asserts the *shape modulo the double-substitution*, which is exactly the invariant we want: the doubles
   present the same doors, take the same arguments, and return more doubles — never a live object, and never
   a wrong shape.
2. **Semantic contract**: write-then-read is consistent in the sandbox exactly as it is in production —
   `setAttribute`→`getAttribute`, `setRoom`→`getRoom`, `setWest`→`getWest` (and the other five exits),
   `setDescription`/`setPicture`→their getters, `transferMoney`→balances, `addItem`/`removeItem`→
   `inventory`. Same script, asserted against both the live wrappers (in a fixture) and the doubles. Two
   semantic rules get their own assertions: (a) a **failed** operation journals nothing and returns/throws
   as production —`transferMoney` beyond balance returns `false`, moves no money, appends no `TRANSFER_MONEY`
   (§5); (b) `persons.find` resolves a **currently-playing** person only, matching the live proxy's
   playing-set semantics (§2), not an arbitrary DB row.
3. **Isolation / non-interference** (the headline guarantee): a script that sends messages, sets
   attributes, moves the actor, rewires a room's exits, transfers money, and adds/removes items produces
   **no** live DB row change, **no** `.log` append, and **no** websocket push — only journal entries.
   Asserted with spies on `CommunicationService` and the DB.
4. **Health-neutrality** (§4): a sandbox run touches `MethodHealthService` **never**. Four assertions on a
   live Behavior — `failureCount` unchanged after a sandbox **success** and after a sandbox **failure**;
   `quarantined` unchanged after each — plus: a **quarantined** Behavior is still testable (the test path
   does not gate on health).
5. **Snapshot-coherence precondition** (§2): the integration gate asserts the sandbox connection's effective
   isolation is `REPEATABLE-READ`, and the sandbox fails closed on anything weaker — so the
   transaction-consistent-snapshot claim is mechanically verified, not assumed (Invariant 12).

## 7. REST + Studio Test tab

- `POST /administration/methods/{name}/test` — body `{ source, triggerKind: COMMAND|SCHEDULE, focusType:
  PERSON|ROOM|NONE, focusId?, command?, now? }` → `{ ok, display?, sideEffects:[{kind,target,detail}],
  error?{message,line,column} }`. Deputy-authorised. **`source` is the editor buffer** and is executed
  as-is; the persisted Behavior supplies only its `apiVersion` (client cannot forge it), against which the
  submitted source is validated before running. The submitted source is never persisted.
- `POST /administration/methods/test` *(later)* — the same, for an **unsaved new** Behavior; body adds an
  explicit `apiVersion` (closed set {1,2}) since there is no persisted row. Testing the unsaved buffer of an
  *existing* Behavior (the first endpoint) is the gate that must land in 4b-i; the unsaved-*new* case is a
  follow-on.
- **Valid trigger/focus matrix (server-enforced, 400 on nonsense).** Not every field combination maps to a
  real production invocation; the server rejects those the live engine can never produce, so the sandbox
  cannot simulate an impossible context and quietly break the "same contract as production" claim:

  | trigger    | focus        | command            | resulting ctx                                   |
  |------------|--------------|--------------------|-------------------------------------------------|
  | `COMMAND`  | `PERSON` only| **required**       | `actor` = person; `room` = actor's room; `subject` = null |
  | `SCHEDULE` | `PERSON`     | forbidden (400)    | `subject` = person; `room` = person's room; `actor` = null |
  | `SCHEDULE` | `ROOM`       | forbidden (400)    | `subject` = null; `room` = room; `actor` = null |
  | `SCHEDULE` | `NONE`       | forbidden (400)    | `actor`/`subject`/`room` = null                 |

  `COMMAND`+`ROOM`, `COMMAND`+`NONE`, and any `SCHEDULE`+`command` are **400**, mirroring ADR-0001's
  trigger/focus rules — the request builder produces the exact `ctx` the engine produces for that trigger.
- **Test tab** = a **context builder** (ADR-0001 §6): pick trigger, actor/room (via `AdminEntityPicker`),
  command text, and time → **Run** → send the current editor source → show the return/display, the ordered
  side-effect journal, and any error at line/column. Because it targets `ctx`, it does not need redesigning
  when new trigger kinds arrive. The trigger/focus control only offers the valid rows above.

## 8. Phasing within A4.4b (low-risk-first; each independently shippable)

The parity gate (§6.1) compares a whole class's surface — it is **all-or-nothing per class**, not
per-method: a `SandboxPerson` missing `transferMoney` is drift, and the build reds. So the phase boundary
cannot be "some of Person's methods now, the rest later" — 4b-i must present the **complete** `Sandbox*`
surface, and 4b-ii deepens the *semantics* of the money/inventory subset behind that already-complete
surface.

- **4b-i — v2 sandbox core, complete surface.** `SandboxWorld` (snapshot + overlay + journal + the single
  `applyEffect` choke-point), `Sandbox*` doubles implementing the **entire** JS-visible Person/Room/Item/
  proxy surface — every method present so structural parity is green on the whole class, with messaging +
  attribute + move fully realised and money/inventory implemented straightforwardly (balance arithmetic on
  the overlay, item add/remove/create against the overlay + journal). `SandboxExecutionContext`, the
  Sandbox allow-list via `ScriptContextFactory`, the engine's v2 path taking a sandbox world, `POST
  .../test`, the Test tab. Gates: **full** structural parity, semantic (messaging/attribute/move),
  isolation.
- **4b-ii — money + inventory semantic depth.** Not *adding* the methods (they exist from 4b-i) but
  hardening their semantics + isolation: transfer balance edge cases (insufficient funds, self-transfer),
  createItem synthetic-id allocation, add/remove/`inventory()` consistency across a run, each with its
  semantic + isolation test. (Split out because money/inventory balance semantics are the fiddly part —
  worth their own focused test pass even though the surface shipped in 4b-i.)
- **4b-iii — v1 in the sandbox.** The `LegacyBehaviorAdapter` sandbox path so legacy Behaviors test-run too.

**Drop points:** 4b-i alone delivers a working test-run for the full v2 surface (4b-ii only hardens
money/inventory semantics); 4b-iii is optional (v1 is legacy). And A4.4b as a whole remains the plan's drop
point — A4.0–v2.1 already ship a complete authoring/validation/health/versioning/v2 platform.

## 9. Out of scope

Persisting a test-run; "apply these side effects for real"; multi-step/interactive sessions; simulating
other players' reactions; time-series/accelerated world simulation; sandboxing anything beyond the current
scripting API surface. The journal is a *preview*, never a commit.

## 10. Invariants (the design contract)

1. **Isolation is structural, not transactional.** No JPA write, no `CommunicationService`, no file, no
   socket — by construction (standalone doubles), not by rollback.
2. **One envelope.** The sandbox context is built by the *same* `ScriptContextFactory` (allow-list + no
   class lookup + statement limit); it differs from production only in *which* doubles are allow-listed.
3. **Write-then-read is consistent** within a run (overlay-then-snapshot reads).
4. **Doubles are standalone and surface-identical**, parity-enforced; a missing method fails the build, it
   does not fall through to live.
5. **The journal never under-reports — structurally.** Overlay writes and journal appends happen in one
   choke-point (`SandboxWorld.applyEffect`); the overlay has no other writer, so a state change without a
   journal entry is not expressible. A new mutator must name a `kind` to construct its `SideEffect`
   (test-gated that the kind exists), but completeness holds by construction, not by author discipline.
6. **Same dispatch as production.** A test-run is the real engine path (`execute(ctx)` / adapter) with a
   different world authority — not a second interpreter.
7. **Preview only.** A test-run cannot change the world, now or later; there is no "commit" path (§9).
8. **The test executes the submitted editor source, not the persisted Behavior.** Submitted test source is
   ephemeral — never persisted, never able to replace or mutate the live Behavior. For an existing Behavior
   the server derives `apiVersion` from the persisted row (client cannot forge it) and validates the
   submitted source against it before running.
9. **Sandbox runs are health-neutral.** A test-run invokes `MethodHealthService` never: a test success does
   not reset a live failure streak; a test failure does not increment `failureCount`, stamp
   `lastFailure`/`lastError`, quarantine, or release. A quarantined Behavior remains testable.
10. **Journals record production-permitted effects only.** A simulated operation that production would
    reject produces the same return/exception and **no** `SideEffect`; the journal is never a trace of
    attempts (§5).
11. **Only real production contexts are constructible.** The server enforces the trigger/focus matrix (§7);
    a combination the live engine can never produce is a 400, so the sandbox cannot simulate an impossible
    invocation.
12. **Snapshot coherence is verified, not assumed.** Sandbox materialisation occurs within one transaction
    under REPEATABLE READ; the 4b-i integration gate verifies the effective transaction isolation and the
    sandbox fails closed on anything weaker. If deployment semantics change, the strong
    transaction-consistent-snapshot claim must either stay mechanically satisfied or be deliberately revised
    (to the §2 per-entity fallback wording) — never silently left overstated.

## 11. Risks & mitigations

- **A double silently falls through to live** → *the* failure mode. Mitigated by standalone doubles (no
  live reference exists) + the structural parity gate + the isolation spy test.
- **Snapshot materialisation accidentally writes** (managed-entity flush) → read into plain snapshot
  values, retain no managed entity, never `flush` on the sandbox path; isolation test asserts no DB change.
- **Sandbox surface drifts from production** → parity test fails the build on any method delta.
- **Scope creep into v1 up front** → phased (§8); 4b-i ships the complete v2 surface, 4b-ii deepens
  money/inventory semantics, v1 (4b-iii) is a separate optional phase.
- **`ctx.now` / focus mis-wired vs production** → the Test tab builds the same `ctx` the engine builds;
  covered by reusing the ADR-0001 §13 guarantees.
