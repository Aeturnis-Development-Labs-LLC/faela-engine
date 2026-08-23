-- ADR-0003 Phase 1 — the emote vocabulary moves from Java constants to data.
--
-- Tier note: these TABLES are the engine's emote MECHANISM (R-pack — a reusable rule module); the ROWS that
-- fill them are World content (a world's chosen gestures/adverbs), seeded separately in db/dev. Another MUD
-- can install the engine, provide a different vocabulary dataset, and get the same emote capability without
-- touching engine Java. See ARCHITECTURE.md coupling ledger #1.

CREATE TABLE mm_emotions (
  name        VARCHAR(32) NOT NULL,   -- first-person / imperative form, e.g. "agree", "hug"
  thirdperson VARCHAR(64) NOT NULL,   -- third-person form, e.g. "agrees", "hugs"
  targeted    TINYINT(1)  NOT NULL DEFAULT 0, -- 1 = requires a target (hug), 0 = standalone (agree)
  PRIMARY KEY (name)
);

CREATE TABLE mm_adverbs (
  name VARCHAR(32) NOT NULL,          -- e.g. "evilly", "warmly"
  PRIMARY KEY (name)
);
