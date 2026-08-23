-- Faela — DEV FIXTURE ACCOUNTS (repeatable, dev profile ONLY). Tier P, not world content.
--
-- ADR-0004 Phase 2c.4: player accounts are PLATFORM IDENTITY, not world content — a world package never ships
-- credentials (settled in 2c.3: the conformance world registers its actor through the engine). These three
-- throwaway accounts exist only so a developer (and the CI smoke test) can log in against the compose stack
-- without going through registration. NEVER loaded into a real deployment: known password 'secret'.
--
-- Applied only when Flyway runs with the db/devfixture location (compose.yaml). The world-empty and
-- conformance stacks do not mount it. The operator 'Karn' is engine bootstrap (db/bootstrap), not seeded here.
--
-- They are seeded into the engine holding room (0): the loader may not have installed geography yet at Flyway
-- time, and mm_usertable.room is NOT NULL. When the world becomes READY, WorldReadyPlayerRelocator moves every
-- god = 0 occupant of room 0 into the resolved spawn room. Idempotent — a reboot relocates nobody.
--
-- Logon requires (verified against the code): a User row (god = 0), a valid room, not banned, and a password
-- stored as lowercase hex SHA-512 — MariaDB SHA2(x, 512) is byte-for-byte identical to the app's hashing.
-- Repeatable + self-cleaning so re-running (checksum change) is safe. ZERO footprint on world tables.

SET FOREIGN_KEY_CHECKS = 0;

DELETE FROM mm_usertable WHERE name IN ('Hotblack', 'Marvin', 'Slartibartfast');

INSERT INTO mm_usertable (name, god, newpassword, room, active, title, realname, race, sex, age, height, creation_date)
VALUES ('Hotblack', 0, SHA2('secret', 512), 0, 1,
        'Guitar player of the rock group Disaster Area', 'Unknown', 'human', 'male', 'young', 'tall', NOW());
INSERT INTO mm_usertable (name, god, newpassword, room, active, title, realname, race, sex, age, height, creation_date)
VALUES ('Marvin', 0, SHA2('secret', 512), 0, 1,
        'The Paranoid Android', 'Unknown', 'robot', 'other', 'old', 'tall', NOW());
INSERT INTO mm_usertable (name, god, newpassword, room, active, title, realname, race, sex, age, height, creation_date)
VALUES ('Slartibartfast', 0, SHA2('secret', 512), 0, 1,
        'the Campaign for Real Time', 'Unknown', 'human', 'male', 'old', 'tall', NOW());

SET FOREIGN_KEY_CHECKS = 1;
