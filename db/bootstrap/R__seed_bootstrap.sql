-- Faela — ENGINE BOOTSTRAP seed (repeatable; applied in EVERY environment).
--
-- ADR-0004 Phase 2a, slice 2 (Invariant 8b). This is the "engine-bootstrap
-- allowlist": the *only* rows a world-agnostic MUD engine needs to exist while
-- **no world is loaded**. It is applied by both the seeded dev stack and the
-- world-empty stack (compose.worldempty.yaml). It is NOT world content.
--
-- Membership rule (the bar every row here must clear):
--   A row belongs in bootstrap ONLY if the engine itself requires it to exist
--   while no world exists — i.e. so an operator can authenticate and administer
--   (and, later, install a world). If a row exists merely because a particular
--   world/dev environment finds it convenient, it belongs in db/dev (world
--   fixture) instead, NOT here.
--
-- What that rule admits, and why:
--   * The OPERATOR IDENTITY "Karn". Admin/deputy auth resolves through two views
--     (db/migration V1): mmv_users (login) = mm_usertable WHERE god IN (0,1);
--     mmv_groups (roles) = mm_admin (deputy) ∪ mm_usertable (player/god) ∪ a
--     HARD-CODED 'Karn' -> 'god'. So "Karn is the engine's god operator" is
--     already baked into the schema — a world-agnostic superuser, not a Faela
--     character. Without a loginable operator, an empty engine could never be
--     administered or have a world installed. Hence Karn qualifies.
--       - mm_admin  'Karn'  -> the 'deputy' role.
--       - mm_usertable 'Karn' (god=1) -> the login credential + 'player'/'god'.
--
--   * A single ENGINE HOLDING location. This is NOT world content; it exists
--     only because the operator identity is structurally room-bound:
--     mm_usertable.room is BIGINT NOT NULL, FK -> mm_rooms(id); mm_rooms.owner
--     FK -> mm_admin(name); mm_rooms.area FK -> mm_area(area). So a loginable
--     operator drags in >=1 room + area. We give it a RESERVED, world-excluded
--     home so it can never be mistaken for a world:
--       - mm_area '(engine)' — the reserved bootstrap area. Since ADR-0004 2c.2
--         world-readiness is install-authoritative (the ContentLoader installed a
--         playable world), NOT a room count, so this area needs no sentinel to be
--         excluded — the engine floor is simply never a world. It stays a reserved,
--         world-excluded home purely so the operator's room can never be confused
--         with world geography.
--       - mm_rooms id 0 — the reserved holding room; also the pre-world home of the
--         seeded dev players until WorldReadyPlayerRelocator moves them to the world
--         spawn room. Its origin is ENGINE (V12), so the loader — which manages PACKAGED
--         rooms only — never touches it, and it carries no slug (no world identity).
--         No exits: it is not reachable from any world graph.
--     The room-bound operator identity is itself a Platform/World coupling
--     (ARCHITECTURE.md coupling ledger); a later slice may give the engine a
--     roomless operator account and retire this holding location.
--
-- Idempotent + self-cleaning (repeatable-migration safe): a checksum-change
-- re-run must not duplicate or FK-orphan. Ordering: this file's description
-- ("seed_bootstrap") sorts before "seed_dev"/"seed_emotes"/... so Flyway applies
-- the operator floor before any world fixture that references owner 'Karn'.
--
-- Password: 'secret' (throwaway). Stored as lowercase hex SHA-512; MariaDB
-- SHA2(x,512) is byte-for-byte identical to the app's HexEncoder(128)+SHA_512.
-- A real deployment replaces this file's credential with a provisioned secret.

SET FOREIGN_KEY_CHECKS = 0;

-- Clean prior bootstrap rows so a re-run is exact (children before parents when
-- checks are on; here checks are off, but keep the natural order anyway).
DELETE FROM mm_usertable WHERE name = 'Karn';
DELETE FROM mm_rooms     WHERE id = 0;
DELETE FROM mm_area      WHERE area = '(engine)';
DELETE FROM mm_admin     WHERE name = 'Karn';

-- The engine operator (deputy role + hard-coded god).
INSERT INTO mm_admin (name, created, email, ip, validuntil)
VALUES ('Karn', NOW(), 'operator@example.test', '127.0.0.1', '2099-12-31');

-- The reserved engine holding area + room. Excluded from world-presence.
INSERT INTO mm_area (area, shortdesc, description, owner, creation)
VALUES ('(engine)', '(engine)',
        'Reserved engine bootstrap area. Not world content; excluded from world-presence detection.',
        'Karn', NOW());

-- origin = ENGINE explicitly (ADR-0004 2c.4, V12): repeatable seeds run AFTER versioned migrations, so the
-- V12 backfill never sees this row — without this the holding room would default to AUTHORED and the
-- world-ready slug reconciler would treat it as an authored room. It stays slug = NULL: it has no world identity.
INSERT INTO mm_rooms (id, origin, title, contents, area, owner, creation)
VALUES (0, 'ENGINE', 'Engine Anteroom',
        'A reserved holding room the engine operator occupies while no world is loaded. It has no exits and is not part of any world.',
        '(engine)', 'Karn', NOW());

-- The operator login identity (god=1 -> login via mmv_users; 'god'/'player'
-- roles via mmv_groups). Home = the reserved engine room (id 0).
INSERT INTO mm_usertable (name, god, newpassword, room, active, title, realname, race, sex, age, height, creation_date)
VALUES ('Karn', 1, SHA2('secret', 512), 0, 1,
        'the Operator', 'Operator', 'human', 'other', 'adult', 'tall', NOW());

SET FOREIGN_KEY_CHECKS = 1;
