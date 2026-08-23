# The conformance world

The engine-owned **substitute-world proof** (ADR-0003 / ADR-0004 Invariant 8c): a deliberately tiny
world that contains no Faela material and exists only to prove the engine's world-loading contract works
for a world the engine has never heard of. **A test vector, not a mini-MUD** — it is never the public game.

| content | declared in | count |
|---|---|---|
| rooms + one bidirectional exit | `data/rooms.json`, `data/areas.json` | 2 rooms, `hall` ⇄ `annex` |
| NPC | `data/characters.json` | 1 (`Custodian`, in the annex) |
| item | `data/items.json` | 1 (a brass key, in the hall; get/drop-able) |
| emote | `vocabulary/emotions.json` (+ one adverb) | 1 (`wave`) |
| Behavior | `behaviors/behaviors.json` + `pull-lever.js` | 1 (v2 command Behavior bound to `pull lever`) |

The **playable actor** is not shipped in the package: a world package must never carry credentials. The
conformance run creates it through the engine's own registration endpoint.

## Running it

```sh
docker compose -f compose.conformance.yaml up -d --build   # boots the engine on :8082 with THIS world
tools/conformance/verify.sh                                 # register, enter, look/move/say/get/drop/emote/Behavior
docker compose -f compose.conformance.yaml down -v
```

`verify.sh` is the 8c gate CI runs. `ConformanceWorldTest` additionally stages this directory in the unit
suite and scans it for Faela material, so the fixture can't drift without a red build.
