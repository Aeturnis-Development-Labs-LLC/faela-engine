-- ADR-0004 Phase 2c.2 — the stable world-level room identity.
--
-- A room's identity, as far as a world author (and downstream consumers such as the art/asset pipeline,
-- adlmud_art) is concerned, is a stable lowercase-kebab-case SLUG — not the numeric mm_rooms.id. The id is an
-- incidental, loader-managed detail: the ContentLoader assigns ids to freshly-installed world rooms and keeps
-- them stable across reinstalls by matching existing rows on slug (upsert-by-slug). Exits, spawn declarations,
-- and asset briefs all reference rooms by slug, so a room survives id reassignment.
--
-- NULL is allowed and meaningful. A room with slug = NULL is NOT loader-owned world content: it is either the
-- engine bootstrap holding room (db/bootstrap room id 0) or a room a deputy authored in-world after install.
-- The loader's upsert matches on slug, so a NULL-slug row is INVISIBLE to it and is never touched on reinstall
-- — the geography analogue of the emote "flomp-clobber" guard: loader reinstalls replace loader-owned rows
-- (matched by slug) wholesale, but never clobber rows the loader does not own. MariaDB permits multiple NULLs
-- in a UNIQUE index, so any number of NULL-slug (deputy/bootstrap) rooms coexist; only real slugs are unique.
--
-- Unmapped on the JPA Room entity by intent: the loader manages the column via native SQL (like the
-- mm_installed_world bookkeeping row), and persistence.xml sets schema-generation action = none, so an
-- entity that does not map the column is fine.

ALTER TABLE mm_rooms ADD COLUMN slug VARCHAR(64) NULL UNIQUE AFTER id;
