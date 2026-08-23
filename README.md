# Faela engine

[![License: GPL-3.0-or-later](https://img.shields.io/badge/license-GPL--3.0--or--later-blue)](LICENSE)
[![Java](https://img.shields.io/badge/Java-25-blue?logo=openjdk&logoColor=white)](https://adoptium.net/)

**The Faela engine is a world-agnostic MUD (multiplayer text RPG) engine.** It is the platform and the
reusable game rules — rooms, actors, items, movement, speech, boards, a wiki, a deputy authoring workspace,
a sandboxed scripting ABI — and it ships **without a world**. A world (rooms, characters, items, emotes,
Behaviors, boards, pages) is a separately authored package the engine *loads* at runtime through a
versioned contract. This repository contains the engine only; **Faela — the game that runs on it — is not
here.** Its world, lore, site corpus and theme are developed privately and live at <https://faela.net>.

Provenance: a hardening fork of [Land of Karchan](https://github.com/maartenl/Land-of-Karchan) (upstream
v2.0.18), continued under the same **GPL-3.0-or-later** license. Every source header says "version 3 of the
License, or (at your option) any later version"; the `LICENSE` file is the GPLv3 text.

## What "world-agnostic" means here, and how it is proven

| Invariant | Meaning | Proof (every commit, CI) |
|---|---|---|
| **8a** build independence | the engine builds with zero world input and its artifacts contain no world material | `tools/inv8a/prove.sh` — builds from a tree with every world root deleted and scans the WARs |
| **8b** empty boot | the engine boots healthy with no world: `engineState=READY / worldState=NOT_LOADED`, admin and API work, gameplay answers 503 | the *public profile* job boots `compose.yaml` |
| **8c** foreign world | a tiny engine-owned conformance world loads and plays with no engine change | `compose.conformance.yaml` + `tools/conformance/verify.sh` |

The design is recorded in `docs/adr/0003-platform-world-separation.md` and `docs/adr/0004-world-loading.md`;
the tier map and coupling ledger are in `ARCHITECTURE.md`.

## Quick start (Docker)

With **JDK 25**, **Maven 3.9+** and **Docker** installed, from a clean checkout:

```bash
# 1. build the WARs the stack deploys (the Angular app builds via a pinned Node — no global npm/ng)
mvn -pl karchan,karchangame,karchanpersonal -am package -DskipTests

# 2. the engine, world-empty: MariaDB + Flyway (schema, engine bootstrap, dev accounts) + Payara Micro
docker compose up --build
```

Then `GET http://localhost:8080/faela-game/resources/public/worldstatus` reports
`{"engineState":"READY","worldState":"NOT_LOADED"}`; the website renders a neutral engine shell; the
player/deputy app is at `/faela-app/`. Dev-fixture accounts `Hotblack`, `Marvin`, `Slartibartfast` (players)
and `Karn` (engine operator) all use the password `secret` — development only.

**To play something**, run the engine-owned conformance world instead:

```bash
docker compose -f compose.conformance.yaml up -d --build
tools/conformance/verify.sh          # registers an actor, then look / move / say / get / drop / emote / Behavior
docker compose -f compose.conformance.yaml down -v
```

`docker compose down -v` stops a stack and discards its database. See `INSTALL.md` for a non-Docker setup.

## Writing a world

A world is a directory with a `world.json` manifest plus JSON content, mounted at runtime
(`FAELA_WORLD_PATH`). `conformance-world/` is the complete, minimal example — two rooms, an exit, an NPC, an
item, an emote and a v2 Behavior — and its `README.md` documents every file. The manifest declares the
world's identity, its `contentVersion` baseline (a numeric `MAJOR.MINOR.PATCH`, compared numerically), what it
requires of the engine (`worldContractVersion`, Behavior ABI versions) and its `inventory` (a closed set:
`geography`, `vocabulary`, `characters`, `items`, `behaviors`, `boards`, `pages`). The loader stages and
validates the whole package before writing, commits it in one transaction, and only then activates it;
a newer baseline upgrades in place, an equal one is skipped (in-world authoring is preserved), an older one
is refused. Behaviors are JavaScript against the v2 `execute(ctx)` ABI (`docs/adr/0001-*`, `0002-*`),
validated at load with the same gate the in-engine studio uses.

A deployment may also mount a **site presentation** (`FAELA_SITE_PATH`: a book the website's reader serves,
and a static docroot for theme/brand assets) and a Flyway location with its own website templates; without
them the engine shell is what the website shows. The Faela game's are not included.

## Modules

Maven coordinates are `dev.faela:faela-*`. Source directories keep their upstream `karchan*` names; the Java
packages (`org.karchan.*`, `mmud.*`) are internal.

| Directory | Artifact | What it is |
| --- | --- | --- |
| `karchangame` | `faela-game` | the game server — REST API, command engine, world loader, sandboxed scripting, chat websocket |
| `karchan` | `faela-web` | the website framework (FreeMarker over a mounted template corpus; engine shell fallback); player images |
| `karchanpersonal` | `faela-app` | the role-gated Angular app: player features plus the deputy authoring workspace |
| `karchanentities` | `faela-entities` | shared JPA entities and queries |
| `faela-security` | `faela-security` | JWT / remember-me / revocation / CSRF shared by the WARs |

## Building from source

Requires **JDK 25** and **Maven 3.9+**. `mvn -pl karchanentities,karchan,karchangame -am verify` builds and
tests the Java modules; the Angular app builds through the reactor via `frontend-maven-plugin`. CI runs the
Java and Angular builds, the three world-agnosticism proofs above, a Platform/World coupling guard and a
migration-immutability guard on every push.

## Versioning and releases

CalVer with a lifecycle stage (`YYYY.M.MICRO` + dev/alpha/beta/rc/release); the scheme is documented in
`CHANGELOG.md`, which also records what each release delivered. Only final releases are published here.

## Security

See `SECURITY.md` for the current posture, what is deliberately not yet built in, and how to report a
vulnerability privately.

## Contact

Aeturnis Development Labs, LLC — <contact@faela.net> — <https://faela.net>.
