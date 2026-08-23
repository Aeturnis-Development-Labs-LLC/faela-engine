-- Faela — Behavior (Method) runtime health (V5)
--
-- Consecutive-failure health for deputy-authored Behaviors (A4.3). A run that throws a PolyglotException
-- increments failurecount (a streak); a successful run resets it. At the quarantine threshold the Behavior
-- is quarantined: excluded from command resolution (so the built-in fallback still runs) and skipped on the
-- event path, until a deputy releases it. Written only by MethodHealthService.

ALTER TABLE mm_methods
  ADD COLUMN quarantined  TINYINT(1) NOT NULL DEFAULT 0,
  ADD COLUMN failurecount INT        NOT NULL DEFAULT 0,
  ADD COLUMN lastfailure  DATETIME   NULL,
  ADD COLUMN lasterror    TEXT       NULL;
