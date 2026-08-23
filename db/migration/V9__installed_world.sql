-- ADR-0004 Phase 2b — the world-installation bookkeeping row.
--
-- The engine records what world (identity + baseline version) the ContentLoader has installed into THIS
-- persistence store. Per ADR-0004 Invariant 3 this is an *engine operational* concern (loader bookkeeping),
-- so the TABLE is engine schema (db/migration) — but it starts EMPTY and is valid world-empty: no row means
-- "no world installed", which is exactly the world-empty boot profile (Invariant 8b). The ContentLoader writes
-- the single row on install; nothing else does.
--
-- It is what makes two ADR-0004 guarantees real:
--   * Identity binding (Inv. 7): a store is bound to one worldId — loading a different worldId is refused.
--   * Install-vs-authoring safety: the loader installs the baseline only when the store is empty or the
--     manifest carries a NEW baseline version; a re-boot against the same baseline SKIPS the wholesale content
--     replace, so deputy-authored divergence (Phase 1) is never clobbered.
--
-- Single-row by construction: id is pinned to 1 (a singleton guard), so there is exactly one installed-world
-- record per store. localRevision/dirty track authored divergence since install (populated by a later slice —
-- ADR-0004 Inv. 8 divergence retrofit; 0/false until then).

CREATE TABLE mm_installed_world (
  id                   INT          NOT NULL DEFAULT 1,
  world_id             VARCHAR(64)  NOT NULL,
  base_content_version VARCHAR(64)  NOT NULL,
  local_revision       BIGINT       NOT NULL DEFAULT 0,
  dirty                TINYINT(1)   NOT NULL DEFAULT 0,
  installed_at         DATETIME(6)  NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT ck_mm_installed_world_singleton CHECK (id = 1)
);
