-- Faela — Behavior execution contract version (V6, ADR-0001)
--
-- Each Behavior (Method) carries the version of the scripting contract its source is written against:
-- 1 = the legacy command(person,command)/event(...) ABI; 2 = execute(ctx). Existing Behaviors are v1;
-- the v2-aware Studio will default new ones to 2. The runtime dispatches on this (BehaviorEngine): v1 runs
-- unchanged through LegacyBehaviorAdapter. Immutable via the ordinary edit path (see ADR-0001 §4).

ALTER TABLE mm_methods
  ADD COLUMN api_version INT NOT NULL DEFAULT 1;
