/*
 *  Copyright (C) 2012 maartenl
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package mmud.world;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;

/**
 * The transactional <b>commit</b> step of world installation (ADR-0004 §3 step 5): it writes the staged
 * vocabulary, the staged geography, characters, items, Behaviors and the installed-world bookkeeping row in
 * <b>one</b> transaction.
 * Separated from the orchestrating {@link ContentLoader} deliberately — the {@code @Transactional} boundary
 * must have committed before the loader performs the runtime <i>activate</i> step (a fresh-transaction reload)
 * and resolves the spawn room, so the runtime is never derived from uncommitted state.
 *
 * <p><b>Vocabulary is a wholesale replace</b> (the manifest is the authority for the installed baseline).
 * <b>Geography is an upsert keyed by the room slug within the loader's scope</b> (2c.2/2c.4): rooms with
 * {@code origin = PACKAGED} are matched by their stable slug and updated in place (id-stable across reinstalls),
 * new rooms are inserted as PACKAGED with freshly-assigned ids, and rows the loader does not manage — the ENGINE
 * bootstrap room and AUTHORED (deputy-created) rooms — are never touched; a packaged slug colliding with one of
 * them is refused (ledger #2b: provenance is explicit, never inferred from slug nullability). The loader only calls
 * this on an actual install (empty store or a new baseline version), never on a skipped re-boot, so a
 * same-baseline reboot clobbers nothing.
 *
 * <p><b>Known limitation (2c): upsert, not reconciliation.</b> A new baseline <i>updates</i> rooms whose slug
 * remains and <i>inserts</i> new ones, but does <b>not remove</b> loader-owned rooms or areas that a later
 * baseline drops â a room present in 1.1 and absent from 1.2 stays in persistence. Packaged deletion is
 * deliberately deferred to the world-update semantics of ADR-0004 2d+: a removed room may still hold
 * characters, items, boards, or exits from locally authored rooms, so it needs a reconciliation policy, not a
 * {@code DELETE WHERE slug NOT IN (...)}. Until then "install a new baseline" means identity-preserving
 * insert/update only.
 *
 * <p><b>Provenance caveat.</b> {@code slug = NULL} is used here as a proxy for "not loader-owned", which
 * conflates room <i>identity</i> with room <i>provenance</i> (ARCHITECTURE.md coupling ledger #2b): a
 * deputy-authored room is still world content and will eventually need a stable slug of its own (art,
 * Behaviors, exits by identity, export into a packaged baseline). Do not build further logic on
 * "NULL slug means authored"; the intended model is an explicit origin (PACKAGED / AUTHORED) alongside a slug
 * every room carries.
 */
@ApplicationScoped
public class WorldContentCommitter
{
  /** The six canonical exit columns (mm_rooms), matched to {@link GeographyStager#DIRECTIONS}. */

  /** The loader's reconcile scope for rooms (ledger #2b): it manages {@code origin = PACKAGED} rows only. */
  static final String ORIGIN_PACKAGED = "PACKAGED";

  /** {@code mm_usertable.god} values below this are accounts (0 player, 1 operator); 2+ are NPC kinds. */
  static final int FIRST_NPC_GOD = 2;
  private static final List<String> EXIT_COLUMNS = List.of("north", "south", "east", "west", "up", "down");

  @PersistenceContext(unitName = "karchangamePU")
  EntityManager em; // package-private for tests

  @Inject
  InstalledWorldStore installedWorldStore;

  /**
   * Commit the staged package in one transaction: vocabulary (wholesale replace, only when the package declares
   * it), geography (upsert-by-slug), characters (upsert-by-name, refusing privileged-name collisions), items
   * (definitions upsert-by-slug, one placement seeded per declared room if absent), Behaviors (methods
   * upsert-by-name, command bindings ensured), then the installed-world bookkeeping row. Order follows the
   * foreign keys: rooms before anything that stands in or lies in one. Any refusal here is a RuntimeException,
   * so the REQUIRES_NEW transaction rolls back as a whole — nothing is ever half-installed.
   */
  @Transactional(Transactional.TxType.REQUIRES_NEW)
  public void commit(StagedWorld staged, String worldId, String contentVersion)
  {
    if (staged.vocabulary() != null)
    {
      commitVocabulary(staged.vocabulary());
    }
    Map<String, Long> roomIds = Map.of();
    if (staged.geography() != null)
    {
      roomIds = commitGeography(staged.geography());
    }
    commitCharacters(staged.characters(), roomIds);
    commitItems(staged.items(), roomIds);
    commitBehaviors(staged.behaviors(), roomIds);
    commitBoards(staged.boards(), roomIds);
    commitPages(staged.pages());
    installedWorldStore.recordInstalled(worldId, contentVersion);
  }

  private void commitVocabulary(StagedVocabulary vocabulary)
  {
    em.createNativeQuery("DELETE FROM mm_emotions").executeUpdate();
    for (StagedVocabulary.Emotion e : vocabulary.emotions())
    {
      em.createNativeQuery("INSERT INTO mm_emotions (name, first_person_phrase, third_person_phrase, targeted) "
          + "VALUES (?1, ?2, ?3, ?4)")
        .setParameter(1, e.name())
        .setParameter(2, e.firstPersonPhrase())
        .setParameter(3, e.thirdPersonPhrase())
        .setParameter(4, e.targeted() ? 1 : 0)
        .executeUpdate();
    }
    em.createNativeQuery("DELETE FROM mm_adverbs").executeUpdate();
    for (String adverb : vocabulary.adverbs())
    {
      em.createNativeQuery("INSERT INTO mm_adverbs (name) VALUES (?1)")
        .setParameter(1, adverb)
        .executeUpdate();
    }
  }

  /**
   * Upsert the geography. Areas upsert by their key; rooms upsert by slug (loader-owned rows keep their id,
   * new rooms get an id above the current max). Exits are wired in a second pass so a room may reference one
   * declared later in the list, and all six exit columns of every loader-owned room are (re)written from the
   * manifest — so a baseline that drops an exit clears it. NULL-slug rows (bootstrap/deputy) are never matched.
   */
  Map<String, Long> commitGeography(StagedGeography geography) // package-private for tests
  {
    // owner is nullable and, for genuine world content, null. A native query cannot infer the type of a bound
    // null, so owner is written as the literal NULL when absent and a bound parameter only when present (its
    // value is trusted world content but still parameterized, never inlined).
    for (StagedArea area : geography.areas())
    {
      boolean hasOwner = area.owner() != null;
      var query = em.createNativeQuery("INSERT INTO mm_area (area, shortdesc, description, owner, creation) "
          + "VALUES (?1, ?2, ?3, " + (hasOwner ? "?4" : "NULL") + ", NOW()) "
          + "ON DUPLICATE KEY UPDATE shortdesc = VALUES(shortdesc), description = VALUES(description), "
          + "owner = VALUES(owner)")
        .setParameter(1, area.area())
        .setParameter(2, area.shortdesc())
        .setParameter(3, area.description());
      if (hasOwner)
      {
        query.setParameter(4, area.owner());
      }
      query.executeUpdate();
    }

    // Pass 1: upsert each room by slug, assigning ids to new rooms above the current max, and record slug -> id.
    long nextId = ((Number) em.createNativeQuery("SELECT COALESCE(MAX(id), 0) FROM mm_rooms").getSingleResult())
      .longValue();
    Map<String, Long> slugToId = new LinkedHashMap<>();
    for (StagedRoom room : geography.rooms())
    {
      boolean hasOwner = room.owner() != null;
      List<?> existing = em.createNativeQuery("SELECT id, origin FROM mm_rooms WHERE slug = ?1")
        .setParameter(1, room.key())
        .getResultList();
      long id;
      if (!existing.isEmpty())
      {
        Object[] match = (Object[]) existing.get(0);
        if (!ORIGIN_PACKAGED.equals(String.valueOf(match[1])))
        {
          // Ledger #2b: the loader manages PACKAGED rooms only. A packaged slug that is already carried by an
          // AUTHORED (or ENGINE) room is a conflict between two identities — refused, never renamed (renaming
          // would silently break every world reference to that slug). The whole commit rolls back.
          throw new WorldLoadException("The package declares room '" + room.key() + "', but a room with that "
            + "slug already exists with origin " + match[1] + " (not loader-managed); refusing to overwrite it.");
        }
        id = ((Number) match[0]).longValue();
        var query = em.createNativeQuery("UPDATE mm_rooms SET title = ?1, contents = ?2, area = ?3, owner = "
            + (hasOwner ? "?4 WHERE id = ?5" : "NULL WHERE id = ?4"))
          .setParameter(1, room.title())
          .setParameter(2, room.contents())
          .setParameter(3, room.area());
        if (hasOwner)
        {
          query.setParameter(4, room.owner()).setParameter(5, id);
        }
        else
        {
          query.setParameter(4, id);
        }
        query.executeUpdate();
      }
      else
      {
        id = ++nextId;
        var query = em.createNativeQuery("INSERT INTO mm_rooms (id, slug, origin, title, contents, area, owner, "
            + "creation) VALUES (?1, ?2, '" + ORIGIN_PACKAGED + "', ?3, ?4, ?5, " + (hasOwner ? "?6" : "NULL")
            + ", NOW())")
          .setParameter(1, id)
          .setParameter(2, room.key())
          .setParameter(3, room.title())
          .setParameter(4, room.contents())
          .setParameter(5, room.area());
        if (hasOwner)
        {
          query.setParameter(6, room.owner());
        }
        query.executeUpdate();
      }
      slugToId.put(room.key(), id);
    }

    // Pass 2: (re)write all six exit columns from the manifest, resolving target slugs to the ids from pass 1.
    // Absent directions are written as the literal NULL rather than a bound null parameter — a native query
    // cannot infer the type of a null BIGINT bind, and only ids (numeric, loader-controlled) are ever bound.
    for (StagedRoom room : geography.rooms())
    {
      StringBuilder sql = new StringBuilder("UPDATE mm_rooms SET ");
      List<Long> exitIds = new ArrayList<>();
      for (int i = 0; i < EXIT_COLUMNS.size(); i++)
      {
        String target = room.exits().get(EXIT_COLUMNS.get(i));
        sql.append(EXIT_COLUMNS.get(i)).append(" = ");
        if (target == null)
        {
          sql.append("NULL");
        }
        else
        {
          exitIds.add(slugToId.get(target));
          sql.append('?').append(exitIds.size());
        }
        sql.append(i < EXIT_COLUMNS.size() - 1 ? ", " : " ");
      }
      sql.append("WHERE id = ?").append(exitIds.size() + 1);
      var query = em.createNativeQuery(sql.toString());
      for (int i = 0; i < exitIds.size(); i++)
      {
        query.setParameter(i + 1, exitIds.get(i));
      }
      query.setParameter(exitIds.size() + 1, slugToId.get(room.key()));
      query.executeUpdate();
    }
    return slugToId;
  }

  /**
   * Upsert NPCs by name (the {@code mm_usertable} natural key). {@code active = 1} is load-bearing: the room's
   * person collection is filtered on it (EclipseLink {@code PersonsFilter}), so an inactive NPC is invisible
   * to {@code look}, room communication and the sandbox. A baseline is the authority for where an NPC stands.
   *
   * <p><b>Fail closed on a privileged-name collision.</b> The stager only admits NPC kinds, but the upsert is
   * keyed on the account name, so a package naming an existing ordinary player or the bootstrap operator
   * ({@code god < 2}) would otherwise mutate that account into an NPC. Such a package is refused before any
   * write (the whole commit rolls back); NPC provenance proper is 2d, account protection is not negotiable now.
   */
  void commitCharacters(List<StagedCharacter> characters, Map<String, Long> roomIds) // package-private for tests
  {
    for (StagedCharacter c : characters)
    {
      List<?> existing = em.createNativeQuery("SELECT god FROM mm_usertable WHERE name = ?1")
        .setParameter(1, c.name())
        .getResultList();
      if (!existing.isEmpty() && existing.get(0) != null && ((Number) existing.get(0)).intValue() < FIRST_NPC_GOD)
      {
        throw new WorldLoadException("The package declares NPC '" + c.name() + "', but an account of that name "
          + "already exists as a player or operator (god = " + existing.get(0) + "); refusing to overwrite it.");
      }
      new NativeRow()
        .col("name", c.name()).col("god", c.god()).col("room", roomIds.get(c.room())).raw("active", "1")
        .col("title", c.title()).col("race", c.race()).col("sex", c.sex()).col("age", c.age())
        .col("height", c.height()).raw("creation_date", "NOW()")
        .upsert(em, "mm_usertable", List.of("god", "room", "active", "title", "race", "sex", "age", "height"));
    }
  }

  /**
   * Item definitions upsert by slug ({@code mm_items.slug}, V11), keeping their id across reinstalls; new
   * definitions get a positive id above the current max (ids {@code <= 0} are the engine's reserved
   * not-visible / not-getable range). A declared placement <i>seeds one if absent</i>: at least one
   * free-standing instance of the definition (not carried, not contained) exists in that room afterwards. It
   * deliberately does not collapse duplicates, reclaim a copy a player carried away, or move anything —
   * exact cardinality / removal / movement authority belongs to the 2d update semantics.
   */
  private void commitItems(List<StagedItem> items, Map<String, Long> roomIds)
  {
    long nextId = Math.max(0L, ((Number) em.createNativeQuery("SELECT COALESCE(MAX(id), 0) FROM mm_items")
      .getSingleResult()).longValue());
    for (StagedItem item : items)
    {
      List<?> existing = em.createNativeQuery("SELECT id FROM mm_items WHERE slug = ?1")
        .setParameter(1, item.key())
        .getResultList();
      long id;
      if (!existing.isEmpty())
      {
        id = ((Number) existing.get(0)).longValue();
        em.createNativeQuery("UPDATE mm_items SET name = ?1, adjectives = ?2, title = ?3, description = ?4, "
            + "getable = ?5, dropable = ?6, weight = ?7, visible = 1 WHERE id = ?8")
          .setParameter(1, item.name()).setParameter(2, item.adjectives()).setParameter(3, item.title())
          .setParameter(4, item.description()).setParameter(5, item.getable() ? 1 : 0)
          .setParameter(6, item.dropable() ? 1 : 0).setParameter(7, item.weight()).setParameter(8, id)
          .executeUpdate();
      }
      else
      {
        id = ++nextId;
        new NativeRow()
          .col("id", id).col("slug", item.key()).col("name", item.name()).col("adjectives", item.adjectives())
          .col("title", item.title()).col("description", item.description())
          .col("getable", item.getable() ? 1 : 0).col("dropable", item.dropable() ? 1 : 0)
          .col("weight", item.weight()).raw("visible", "1").raw("container", "0").raw("isopenable", "0")
          .raw("bound", "0").raw("discriminator", "0").raw("creation", "NOW()")
          .insert(em, "mm_items");
      }
      if (item.room() != null)
      {
        Long roomId = roomIds.get(item.room());
        Number placed = (Number) em.createNativeQuery("SELECT COUNT(*) FROM mm_itemtable WHERE itemid = ?1 "
            + "AND room = ?2 AND belongsto IS NULL AND containerid IS NULL")
          .setParameter(1, id).setParameter(2, roomId).getSingleResult();
        if (placed.longValue() == 0)
        {
          em.createNativeQuery("INSERT INTO mm_itemtable (discriminator, creation, itemid, room) "
              + "VALUES (0, NOW(), ?1, ?2)")
            .setParameter(1, id).setParameter(2, roomId).executeUpdate();
        }
      }
    }
  }

  /**
   * Behaviors upsert by name ({@code mm_methods}). <b>Runtime health follows the source:</b> the quarantine /
   * failure state is reset <i>iff</i> the source or ABI version actually changed — that state described the
   * script being replaced. A baseline that leaves a Behavior byte-for-byte identical preserves its health, so a
   * reinstall that only touches room prose can never silently re-enable a quarantined script. Command bindings
   * are identified by {@code (behavior, regex, room)} and ensured present and callable; {@code room = NULL} is
   * a global command. Dispatch picks the rows up after {@code CommandFactory.clearUserCommandStructure()} in
   * the loader's activate step.
   */
  void commitBehaviors(List<StagedBehavior> behaviors, Map<String, Long> roomIds) // package-private for tests
  {
    for (StagedBehavior b : behaviors)
    {
      List<?> existing = em.createNativeQuery("SELECT src, api_version FROM mm_methods WHERE name = ?1")
        .setParameter(1, b.name())
        .getResultList();
      if (existing.isEmpty())
      {
        em.createNativeQuery("INSERT INTO mm_methods (name, src, creation, version, api_version) "
            + "VALUES (?1, ?2, NOW(), 1, ?3)")
          .setParameter(1, b.name()).setParameter(2, b.source()).setParameter(3, b.apiVersion())
          .executeUpdate();
      }
      else
      {
        Object[] row = (Object[]) existing.get(0);
        boolean changed = !b.source().equals(String.valueOf(row[0]))
          || b.apiVersion() != ((Number) row[1]).intValue();
        if (changed)
        {
          em.createNativeQuery("UPDATE mm_methods SET src = ?1, api_version = ?2, modified = NOW(), "
              + "quarantined = 0, failurecount = 0, lastfailure = NULL, lasterror = NULL WHERE name = ?3")
            .setParameter(1, b.source()).setParameter(2, b.apiVersion()).setParameter(3, b.name())
            .executeUpdate();
        }
      }
      for (StagedBehavior.Command c : b.commands())
      {
        Long roomId = c.room() == null ? null : roomIds.get(c.room());
        // A null room means "global"; SQL needs IS NULL for that, and a null cannot be bound anyway.
        String roomClause = roomId == null ? "room IS NULL" : "room = ?3";
        var count = em.createNativeQuery("SELECT COUNT(*) FROM mm_commands WHERE method_name = ?1 "
            + "AND command = ?2 AND " + roomClause)
          .setParameter(1, b.name()).setParameter(2, c.command());
        if (roomId != null)
        {
          count.setParameter(3, roomId);
        }
        if (((Number) count.getSingleResult()).longValue() == 0)
        {
          new NativeRow()
            .raw("callable", "1").col("command", c.command()).raw("creation", "NOW()")
            .col("method_name", b.name()).col("room", roomId)
            .insert(em, "mm_commands");
        }
        else
        {
          var enable = em.createNativeQuery("UPDATE mm_commands SET callable = 1 WHERE method_name = ?1 "
              + "AND command = ?2 AND " + roomClause)
            .setParameter(1, b.name()).setParameter(2, c.command());
          if (roomId != null)
          {
            enable.setParameter(3, roomId);
          }
          enable.executeUpdate();
        }
      }
    }
  }

  /**
   * Boards are <b>seed-if-absent</b> (2c.4 review): the package supplies a board's initial name / description /
   * room; once a board of that name exists, live state wins — re-anchoring or overwriting is a 2d reconciliation
   * policy, and there is no board provenance to make an upsert safe. A packaged board is world/system-owned:
   * {@code owner = NULL} (any deputy may administer it under the existing OwnerHelper semantics); no operator
   * or dev identity is ever stamped into a World row. {@code mm_boards.id} is non-auto, assigned {@code MAX+1}.
   */
  void commitBoards(List<StagedBoard> boards, Map<String, Long> roomIds) // package-private for tests
  {
    if (boards.isEmpty())
    {
      return;
    }
    long nextId = Math.max(0L, ((Number) em.createNativeQuery("SELECT COALESCE(MAX(id), 0) FROM mm_boards")
      .getSingleResult()).longValue());
    for (StagedBoard b : boards)
    {
      Number present = (Number) em.createNativeQuery("SELECT COUNT(*) FROM mm_boards WHERE name = ?1")
        .setParameter(1, b.name()).getSingleResult();
      if (present.longValue() > 0)
      {
        continue; // live state wins
      }
      new NativeRow()
        .col("id", ++nextId).col("name", b.name()).col("description", b.description())
        .col("room", roomIds.get(b.room())).raw("owner", "NULL").raw("creation", "NOW()")
        .insert(em, "mm_boards");
    }
  }

  /**
   * Wiki pages are <b>seed-if-absent, never overwritten</b>: players and deputies author and edit pages in-world
   * (with history), so a packaged page is an initial condition only — an existing live page of that title always
   * wins (ADR-0004 Inv. 8, where the players are the authors). No history row is written for a seeded page:
   * the first in-world edit starts its history, exactly as for any page created in-world. Pages arrive from the
   * stager in parent-before-child order (cycles refused there), which the {@code parentTitle} foreign key needs.
   */
  void commitPages(List<StagedPage> pages) // package-private for tests
  {
    for (StagedPage p : pages)
    {
      Number present = (Number) em.createNativeQuery("SELECT COUNT(*) FROM wikipages WHERE title = ?1")
        .setParameter(1, p.title()).getSingleResult();
      if (present.longValue() > 0)
      {
        continue; // live state wins
      }
      new NativeRow()
        .col("title", p.title()).col("name", p.author()).col("content", p.content())
        .col("parentTitle", p.parent()).col("administration", p.administration() ? 1 : 0)
        .raw("version", "'1.0'").raw("createDate", "NOW()").raw("modifiedDate", "NOW()")
        .insert(em, "wikipages");
    }
  }

  /**
   * A small native INSERT / upsert builder. Column names and raw expressions are code-controlled constants
   * (never content); every content value is a bound parameter, and a {@code null} value becomes the SQL
   * literal {@code NULL} because a native query cannot infer the type of a bound null.
   */
  private static final class NativeRow
  {
    private final List<String> columns = new ArrayList<>();
    private final List<String> values = new ArrayList<>();
    private final List<Object> params = new ArrayList<>();

    NativeRow col(String column, Object value)
    {
      columns.add(column);
      if (value == null)
      {
        values.add("NULL");
      }
      else
      {
        params.add(value);
        values.add("?" + params.size());
      }
      return this;
    }

    NativeRow raw(String column, String sqlExpression)
    {
      columns.add(column);
      values.add(sqlExpression);
      return this;
    }

    void insert(EntityManager em, String table)
    {
      run(em, insertSql(table));
    }

    void upsert(EntityManager em, String table, List<String> updateColumns)
    {
      run(em, insertSql(table) + " ON DUPLICATE KEY UPDATE "
        + updateColumns.stream().map(c -> c + " = VALUES(" + c + ")").collect(Collectors.joining(", ")));
    }

    private String insertSql(String table)
    {
      return "INSERT INTO " + table + " (" + String.join(", ", columns) + ") VALUES ("
        + String.join(", ", values) + ")";
    }

    private void run(EntityManager em, String sql)
    {
      var query = em.createNativeQuery(sql);
      for (int i = 0; i < params.size(); i++)
      {
        query.setParameter(i + 1, params.get(i));
      }
      query.executeUpdate();
    }
  }


  /**
   * Resolve a room slug to its committed numeric id, in its own transaction so it sees the just-committed
   * geography regardless of any ambient REPEATABLE-READ snapshot (the same read-after-commit hazard the
   * activate step avoids). Called uniformly on both the fresh-install and skip paths. A slug that resolves to
   * no room is a hard {@link WorldLoadException}: it means the world declares a spawn the installed geography
   * does not contain (typically a baseline already recorded as installed whose geography predates this spawn —
   * bump {@code contentVersion} or reset the store), and must gate gameplay rather than silently pick a room.
   */
  @Transactional(Transactional.TxType.REQUIRES_NEW)
  public long resolveSpawnRoomId(String slug)
  {
    List<?> rows = em.createNativeQuery("SELECT id FROM mm_rooms WHERE slug = ?1 AND origin = '" + ORIGIN_PACKAGED + "'")
      .setParameter(1, slug)
      .getResultList();
    if (rows.isEmpty())
    {
      throw new WorldLoadException("The world declares spawnRoom '" + slug + "', but no installed room carries "
        + "that slug. If a baseline is already recorded as installed, its geography may predate this spawn — "
        + "bump the manifest contentVersion (a new baseline reinstalls geography) or reset the store.");
    }
    return ((Number) rows.get(0)).longValue();
  }
}
