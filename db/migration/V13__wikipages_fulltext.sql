-- M11 B1 (2026-08-22) — restore the wiki search index.
--
-- Wikipage.searchWikipages / searchWikipagesAsDeputy run `MATCH(content) AGAINST (? IN BOOLEAN MODE)`, which
-- needs a FULLTEXT index on exactly that column list. The upstream schema had one; the entity-generated V1
-- baseline (schema-from-entities, Milestone 6) could not express it, so /wiki/search.html has answered 500
-- for any query ever since ("Can't find FULLTEXT index matching the column list", MariaDB error 1191).
-- Surfaced by the public-route crawl (tools/site-corpus/crawl.py) once the Search page got a template.
-- Engine schema (Tier P): the index is what the engine's own named queries require.

ALTER TABLE wikipages ADD FULLTEXT INDEX ft_wikipages_content (content);
