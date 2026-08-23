-- ADR-0004 Phase 2c.4 — explicit room provenance (ARCHITECTURE.md coupling ledger #2b).
--
-- mm_rooms.origin says WHO MANAGES a room, separately from WHAT IT IS (slug = identity):
--   ENGINE    the engine bootstrap floor (db/bootstrap holding room 0) — never world content
--   PACKAGED  installed by the ContentLoader from a world package; the loader upserts these by slug
--   AUTHORED  created in-world through the deputy authoring surface; the loader never touches these
-- A closed set, enforced here by CHECK. Fixed at creation: code maps the column updatable = false.
--
-- Until now "slug IS NULL" doubled as the provenance proxy (2c.2); that conflation is retired here. The loader
-- matches slugs only among origin = PACKAGED, and a packaged slug colliding with an AUTHORED/ENGINE room is
-- refused (never renamed). Authored rooms get their own stable slug at creation from 2c.4 on; rows that predate
-- that are given one by WorldReadyRoomSlugReconciler at world-ready (deterministically, by ascending id) —
-- a reconciliation of existing rows that belongs outside immutable migration SQL.
--
-- TRANSITION-TIME ASSUMPTION, PINNED: the backfill "slug IS NOT NULL ⇒ PACKAGED" is valid only because, before
-- this migration, the ContentLoader was the ONLY writer of room slugs (V10, 2c.2). It is not a timeless rule:
-- from this migration on, authored rooms carry slugs too, and origin — never slug nullability — is the authority.

ALTER TABLE mm_rooms
  ADD COLUMN origin VARCHAR(16) NOT NULL DEFAULT 'AUTHORED' AFTER slug,
  ADD CONSTRAINT chk_mm_rooms_origin CHECK (origin IN ('ENGINE', 'PACKAGED', 'AUTHORED'));

UPDATE mm_rooms SET origin = 'ENGINE'   WHERE id = 0;
UPDATE mm_rooms SET origin = 'PACKAGED' WHERE slug IS NOT NULL AND id <> 0;
