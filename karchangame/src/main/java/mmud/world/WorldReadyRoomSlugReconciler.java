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

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;

/**
 * Gives every <b>authored</b> room that predates 2c.4 its stable slug when a world becomes READY (ADR-0004
 * 2c.4, ledger #2b). From 2c.4 on, {@code RoomsRestService} assigns the slug at creation; this reconciler exists
 * for rows created before that and is a no-op once they all carry one.
 *
 * <p>Why a world-ready observer and not migration SQL: it is a reconciliation of existing rows (title-derived,
 * uniqueness-aware), it must be idempotent, and versioned migrations are immutable — so it belongs outside
 * them, next to {@link WorldReadyPlayerRelocator}. Deterministic: rooms are processed by ascending id against
 * the set of slugs already taken, so the same store always yields the same slugs (ADR review rule). It never
 * touches a room that already has a slug — a slug is assigned once.
 */
@ApplicationScoped
public class WorldReadyRoomSlugReconciler
{
  private static final Logger LOGGER = Logger.getLogger(WorldReadyRoomSlugReconciler.class.getName());

  @PersistenceContext(unitName = "karchangamePU")
  EntityManager em; // package-private for the observer test

  @Transactional(Transactional.TxType.REQUIRES_NEW)
  void onWorldReady(@Observes WorldBecameReady event)
  {
    @SuppressWarnings("unchecked")
    List<Object[]> pending = em.createNativeQuery(
        "SELECT id, title FROM mm_rooms WHERE origin = 'AUTHORED' AND slug IS NULL ORDER BY id")
      .getResultList();
    if (pending.isEmpty())
    {
      return;
    }
    Set<String> taken = new HashSet<>();
    for (Object slug : em.createNativeQuery("SELECT slug FROM mm_rooms WHERE slug IS NOT NULL").getResultList())
    {
      taken.add(String.valueOf(slug));
    }
    int assigned = 0;
    for (Object[] row : pending)
    {
      long id = ((Number) row[0]).longValue();
      String slug = RoomSlugs.unique(row[1] == null ? null : String.valueOf(row[1]), taken::contains);
      taken.add(slug);
      // "AND slug IS NULL" keeps this a strict assign-once even if something else slugged the row meanwhile.
      assigned += em.createNativeQuery("UPDATE mm_rooms SET slug = ?1 WHERE id = ?2 AND slug IS NULL")
        .setParameter(1, slug)
        .setParameter(2, id)
        .executeUpdate();
    }
    LOGGER.log(Level.INFO, "World READY ({0}): assigned slugs to {1} authored room(s) that had none.",
      new Object[]{event.trigger(), assigned});
  }
}
