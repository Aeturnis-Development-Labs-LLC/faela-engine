package mmud.world;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;

import org.testng.annotations.Test;

/**
 * ADR-0004 2c.4: authored rooms that predate slugs get one at world-ready — deterministically by ascending id,
 * against the slugs already taken, never touching a room that has one. Scripted EntityManager; the assertions
 * are on the UPDATEs issued (slug, id).
 */
public class WorldReadyRoomSlugReconcilerTest
{
  private final List<String> updates = new ArrayList<>();

  private WorldReadyRoomSlugReconciler reconciler(List<Object[]> pending, List<Object> taken)
  {
    updates.clear(); // TestNG reuses the instance across methods
    WorldReadyRoomSlugReconciler r = new WorldReadyRoomSlugReconciler();
    r.em = mock(EntityManager.class);
    when(r.em.createNativeQuery(anyString())).thenAnswer(inv ->
    {
      String sql = inv.getArgument(0);
      Query q = mock(Query.class);
      Object[] params = new Object[3];
      when(q.setParameter(anyInt(), any())).thenAnswer(i ->
      {
        params[i.getArgument(0)] = i.getArgument(1);
        return q;
      });
      when(q.getResultList()).thenAnswer(i -> sql.startsWith("SELECT id, title") ? pending : taken);
      when(q.executeUpdate()).thenAnswer(i ->
      {
        updates.add(params[1] + "@" + params[2]);
        return 1;
      });
      return q;
    });
    return r;
  }

  @Test
  public void legacyAuthoredRoomsGetDeterministicSlugsAndExistingSlugsAreNeverTouched()
  {
    List<Object[]> pending = Arrays.asList(
      new Object[]{7L, "The Glass Orchard"},
      new Object[]{9L, "The Glass Orchard"},   // same title: deterministic suffix by ascending id
      new Object[]{11L, "Hall"});              // collides with a packaged slug already taken
    WorldReadyRoomSlugReconciler r = reconciler(pending, List.of("hall", "annex"));

    r.onWorldReady(new WorldBecameReady("BOOT", 1L));

    assertThat(updates).containsExactly("the-glass-orchard@7", "the-glass-orchard-2@9", "hall-2@11");
  }

  @Test
  public void nothingPendingMeansNoWrites()
  {
    WorldReadyRoomSlugReconciler r = reconciler(List.of(), List.of("hall"));
    r.onWorldReady(new WorldBecameReady("BOOT", 1L));
    assertThat(updates).isEmpty();
  }
}
