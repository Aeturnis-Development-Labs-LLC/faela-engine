package mmud.world;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;

import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

/**
 * ADR-0004 2c.3 review corrections, pinned as regressions against a scripted {@link EntityManager}:
 * <ul>
 *   <li>a packaged NPC whose name collides with an existing <b>player</b> or the <b>bootstrap operator</b>
 *       ({@code god < 2}) is refused before any write — the upsert is keyed on the account name, so this is the
 *       only thing standing between a bad package and a mutated account;</li>
 *   <li>a Behavior's runtime health (quarantine / failures) is reset <b>iff</b> its source or ABI changed; an
 *       unchanged Behavior keeps it, so a prose-only baseline can never re-enable a quarantined script.</li>
 * </ul>
 * The test records every executed statement; the assertions are on what was (not) written.
 */
public class WorldContentCommitterTest
{
  private WorldContentCommitter committer;
  private final List<String> executed = new ArrayList<>();
  /** What SELECTs answer, keyed by a prefix of their SQL. */
  private Function<String, List<?>> selects = sql -> List.of();

  @BeforeMethod
  public void setUp()
  {
    committer = new WorldContentCommitter();
    committer.em = mock(EntityManager.class);
    executed.clear();
    when(committer.em.createNativeQuery(anyString())).thenAnswer(inv ->
    {
      String sql = inv.getArgument(0);
      Query query = mock(Query.class);
      when(query.setParameter(anyInt(), any())).thenReturn(query);
      when(query.getResultList()).thenAnswer(i -> selects.apply(sql));
      when(query.getSingleResult()).thenAnswer(i -> selects.apply(sql).get(0));
      when(query.executeUpdate()).thenAnswer(i ->
      {
        executed.add(sql);
        return 1;
      });
      return query;
    });
  }

  private static StagedCharacter npc(String name)
  {
    return new StagedCharacter(name, 2, "hall", null, "human", "other", null, null);
  }

  @Test
  public void aPackagedNpcNamedAfterARegisteredPlayerIsRefusedBeforeAnyWrite()
  {
    selects = sql -> sql.startsWith("SELECT god") ? List.of(0) : List.of(); // god 0 = ordinary player

    assertThatThrownBy(() -> committer.commitCharacters(List.of(npc("Hotblack")), Map.of("hall", 1L)))
      .isInstanceOf(WorldLoadException.class)
      .hasMessageContaining("'Hotblack'")
      .hasMessageContaining("player or operator");
    assertThat(executed).isEmpty();
  }

  @Test
  public void aPackagedNpcNamedAfterTheBootstrapOperatorIsRefusedBeforeAnyWrite()
  {
    selects = sql -> sql.startsWith("SELECT god") ? List.of(1) : List.of(); // god 1 = operator

    assertThatThrownBy(() -> committer.commitCharacters(List.of(npc("Karn")), Map.of("hall", 1L)))
      .isInstanceOf(WorldLoadException.class)
      .hasMessageContaining("'Karn'");
    assertThat(executed).isEmpty();
  }

  @Test
  public void aFreeOrExistingNpcNameIsUpserted()
  {
    selects = sql -> List.of(); // no such account
    committer.commitCharacters(List.of(npc("Custodian")), Map.of("hall", 1L));
    assertThat(executed).hasSize(1);
    assertThat(executed.get(0)).startsWith("INSERT INTO mm_usertable").contains("ON DUPLICATE KEY UPDATE");

    executed.clear();
    selects = sql -> sql.startsWith("SELECT god") ? List.of(3) : List.of(); // an existing mob of that name
    committer.commitCharacters(List.of(npc("Custodian")), Map.of("hall", 1L));
    assertThat(executed).hasSize(1); // reinstall updates the NPC in place
  }

  private static StagedBehavior behavior(String source, int api)
  {
    return new StagedBehavior("pull-lever", api, source, List.of(new StagedBehavior.Command("pull lever", null)));
  }

  @Test
  public void anUnchangedBehaviorKeepsItsRuntimeHealth()
  {
    String source = "function execute(ctx) { return null; }";
    selects = sql ->
    {
      if (sql.startsWith("SELECT src, api_version")) return java.util.Collections.singletonList((Object) new Object[]{source, 2});
      if (sql.startsWith("SELECT COUNT(*) FROM mm_commands")) return List.of(1L);
      return List.of();
    };

    committer.commitBehaviors(List.of(behavior(source, 2)), Map.of());

    // Nothing written to mm_methods at all: no source replace, and crucially no quarantine reset.
    assertThat(executed).noneMatch(sql -> sql.contains("mm_methods"));
  }

  @Test
  public void aChangedBehaviorSourceOrAbiResetsRuntimeHealth()
  {
    selects = sql ->
    {
      if (sql.startsWith("SELECT src, api_version")) return java.util.Collections.singletonList((Object) new Object[]{"function execute(ctx) { return 1; }", 2});
      if (sql.startsWith("SELECT COUNT(*) FROM mm_commands")) return List.of(1L);
      return List.of();
    };

    committer.commitBehaviors(List.of(behavior("function execute(ctx) { return 2; }", 2)), Map.of());

    assertThat(executed).anyMatch(sql -> sql.startsWith("UPDATE mm_methods SET src = ?1")
      && sql.contains("quarantined = 0") && sql.contains("failurecount = 0") && sql.contains("lasterror = NULL"));
  }

  @Test
  public void aNewBehaviorIsInsertedWithoutHealthColumns()
  {
    selects = sql -> sql.startsWith("SELECT COUNT(*) FROM mm_commands") ? List.of(0L) : List.of();

    committer.commitBehaviors(List.of(behavior("function execute(ctx) { return null; }", 2)), Map.of());

    assertThat(executed).anyMatch(sql -> sql.startsWith("INSERT INTO mm_methods"));
    assertThat(executed).anyMatch(sql -> sql.startsWith("INSERT INTO mm_commands"));
  }

  private static StagedGeography oneRoom(String slug)
  {
    return new StagedGeography(List.of(new StagedArea("area", "Area", "d", null)),
      List.of(new StagedRoom(slug, "Title", "Contents", "area", Map.of(), null)));
  }

  @Test
  public void aPackagedSlugCollidingWithAnAuthoredRoomIsRefusedBeforeAnyRoomWrite()
  {
    selects = sql ->
    {
      if (sql.startsWith("SELECT COALESCE(MAX(id), 0) FROM mm_rooms")) return List.of(9L);
      if (sql.startsWith("SELECT id, origin FROM mm_rooms")) return java.util.Collections.singletonList((Object) new Object[]{7L, "AUTHORED"});
      return List.of();
    };

    assertThatThrownBy(() -> committer.commitGeography(oneRoom("glass-orchard")))
      .isInstanceOf(WorldLoadException.class)
      .hasMessageContaining("'glass-orchard'")
      .hasMessageContaining("origin AUTHORED");
    assertThat(executed).noneMatch(sql -> sql.contains("mm_rooms")); // the area upsert ran; no room was touched
  }

  @Test
  public void aPackagedRoomIsUpdatedInPlaceAndANewOneIsInsertedAsPackaged()
  {
    selects = sql ->
    {
      if (sql.startsWith("SELECT COALESCE(MAX(id), 0) FROM mm_rooms")) return List.of(9L);
      if (sql.startsWith("SELECT id, origin FROM mm_rooms")) return java.util.Collections.singletonList((Object) new Object[]{7L, "PACKAGED"});
      return List.of();
    };
    Map<String, Long> ids = committer.commitGeography(oneRoom("hall"));
    assertThat(ids).containsEntry("hall", 7L);
    assertThat(executed).anyMatch(sql -> sql.startsWith("UPDATE mm_rooms SET title"));

    executed.clear();
    selects = sql -> sql.startsWith("SELECT COALESCE(MAX(id), 0) FROM mm_rooms") ? List.of(9L) : List.of();
    ids = committer.commitGeography(oneRoom("annex"));
    assertThat(ids).containsEntry("annex", 10L);
    assertThat(executed).anyMatch(sql -> sql.startsWith("INSERT INTO mm_rooms") && sql.contains("'PACKAGED'"));
  }

  @Test
  public void boardsAndPagesAreSeededOnlyWhenAbsent()
  {
    selects = sql ->
    {
      if (sql.startsWith("SELECT COALESCE(MAX(id), 0) FROM mm_boards")) return List.of(1000L);
      if (sql.startsWith("SELECT COUNT(*) FROM mm_boards")) return List.of(1L);   // already there: live state wins
      if (sql.startsWith("SELECT COUNT(*) FROM wikipages")) return List.of(1L);
      return List.of();
    };
    committer.commitBoards(List.of(new StagedBoard("logonmessage", "News.", "nexus")), Map.of("nexus", 1L));
    committer.commitPages(List.of(new StagedPage("FrontPage", "World", "<p>x</p>", null, false)));
    assertThat(executed).isEmpty();

    selects = sql ->
    {
      if (sql.startsWith("SELECT COALESCE(MAX(id), 0) FROM mm_boards")) return List.of(1000L);
      if (sql.startsWith("SELECT COUNT(*)")) return List.of(0L);                    // absent: seeded
      return List.of();
    };
    committer.commitBoards(List.of(new StagedBoard("logonmessage", "News.", "nexus")), Map.of("nexus", 1L));
    committer.commitPages(List.of(new StagedPage("FrontPage", "World", "<p>x</p>", null, false)));
    assertThat(executed).hasSize(2);
    assertThat(executed.get(0)).startsWith("INSERT INTO mm_boards").contains("owner").contains("NULL")
      .doesNotContain("ON DUPLICATE KEY UPDATE");
    assertThat(executed.get(1)).startsWith("INSERT INTO wikipages").doesNotContain("ON DUPLICATE KEY UPDATE");
  }
}
