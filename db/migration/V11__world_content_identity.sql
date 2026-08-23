-- ADR-0004 Phase 2c.3 — identity for loader-installed item definitions, and one schema correction.
--
-- 1. mm_items.slug — the stable world-level identity of an ITEM DEFINITION, the exact analogue of
--    mm_rooms.slug (V10): a lowercase-kebab-case key the world author (and downstream consumers such as
--    the art pipeline) reference, independent of the numeric mm_items.id the loader assigns. The
--    ContentLoader upserts definitions by slug, so a definition keeps its id across reinstalls. NULL is
--    allowed (a deputy-authored definition, or one that predates 2c.3) and, as for rooms, NULL carries
--    NO provenance meaning by design (ARCHITECTURE.md coupling ledger #2b) — the loader simply never
--    matches it. Unmapped on the JPA ItemDefinition entity by intent (native SQL, schema-generation none).
--
-- 2. mm_itemtable.shopkeeper — NOT NULL → NULL. mm_itemtable is a SINGLE_TABLE inheritance root
--    (Item → NormalItem / ShopkeeperList); `shopkeeper` is mapped only on the ShopkeeperList subclass
--    (@JoinColumn(nullable = false) there). Generating the schema from the entities turned that subclass
--    constraint into a table-wide NOT NULL with no default, so under STRICT_TRANS_TABLES (MariaDB's
--    default) no plain item instance can be inserted without naming a shopkeeper — a constraint that
--    holds for 0% of NormalItem rows. The FK to mm_usertable(name) stays; the column is now nullable,
--    which is what the entity model actually says. The alternative — having the loader stamp the engine
--    bootstrap operator into world item rows — would be a new Platform/World coupling.

ALTER TABLE mm_items ADD COLUMN slug VARCHAR(64) NULL UNIQUE AFTER id;

ALTER TABLE mm_itemtable MODIFY shopkeeper VARCHAR(255) NULL;
