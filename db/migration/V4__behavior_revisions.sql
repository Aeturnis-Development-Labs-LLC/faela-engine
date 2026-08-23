-- Faela — Behavior (Method) revisions (V4)
--
-- Immutable, attributed version history for deputy-authored Behaviors (A4.2). Every create/edit writes
-- a BehaviorRevision row for the *incoming* source (including the first version); mm_methods.
-- current_revision_id points at the current one, and mm_methods.src/version mirror it so the runtime
-- reads the source without a join.

CREATE TABLE mm_method_revisions (
  id                  BIGINT        NOT NULL AUTO_INCREMENT,
  behavior_name       VARCHAR(52)   NOT NULL,
  version             DECIMAL(11,0) NOT NULL,
  source              TEXT          NOT NULL,
  author              VARCHAR(52)   NOT NULL,
  created_at          DATETIME      NOT NULL,
  PRIMARY KEY (id),
  KEY idx_behavior_name (behavior_name)
);

ALTER TABLE mm_methods
  ADD COLUMN version             DECIMAL(11,0) NOT NULL DEFAULT 1,
  ADD COLUMN modified            DATETIME      NULL,
  ADD COLUMN editor              VARCHAR(52)   NULL,
  ADD COLUMN current_revision_id BIGINT        NULL;

-- Backfill: a v1 revision for each existing Behavior from its current source, attributed honestly to
-- the Behavior's owner (revisions authored before this feature can only be attributed to the owner, not
-- the true author), then point each Behavior at its v1 revision.
INSERT INTO mm_method_revisions (behavior_name, version, source, author, created_at)
  SELECT name, 1, src, COALESCE(owner, 'unknown/pre-A4.2'), creation FROM mm_methods;

UPDATE mm_methods m
  JOIN mm_method_revisions r ON r.behavior_name = m.name AND r.version = 1
  SET m.current_revision_id = r.id,
      m.modified = m.creation,
      m.editor = COALESCE(m.owner, 'unknown/pre-A4.2');
