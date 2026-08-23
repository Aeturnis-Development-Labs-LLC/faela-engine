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

import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;

/**
 * Relocates ordinary players out of the engine bootstrap holding room and into the world's spawn room when a
 * world becomes READY (ADR-0004 2c.2).
 *
 * <p>Why this exists: the engine bootstrap floor gives every account a home room, and mm_usertable.room is NOT
 * NULL, so the dev seed must place its seeded players <i>somewhere</i> before any world is loaded — it uses the
 * reserved {@code (engine)} holding room (id 0). Once the loader has installed geography and resolved a spawn
 * room, those players belong in the world, not the anteroom. Doing it as a <b>world-ready observer</b> keeps
 * the relocation out of the login path (login consumes an already-valid world; ADR-0004 2c.2 decision) and out
 * of {@link WorldStateService} (world policy stays in the world layer, like {@link WorldReadyChronicleReconciler}).
 *
 * <p><b>Scope: ordinary players only ({@code god = 0}).</b> The engine operator ({@code Karn}, {@code god = 1})
 * is deliberately left in its {@code (engine)} anteroom — it administers the world through the deputy SPA, and
 * relocating the operator into world geography would re-introduce the very Platform/World coupling 2c is
 * unwinding. Idempotent: it targets only accounts still sitting in room 0, so a re-boot after players have
 * moved relocates nobody, and it never disturbs a player who has since walked elsewhere.
 */
@ApplicationScoped
public class WorldReadyPlayerRelocator
{
  private static final Logger LOGGER = Logger.getLogger(WorldReadyPlayerRelocator.class.getName());

  /** The engine bootstrap holding room (db/bootstrap room id 0) ordinary players are seeded into pre-world. */
  static final long BOOTSTRAP_HOLDING_ROOM = 0L;

  /** God discriminator for an ordinary player (God.DEFAULT_USER). Wizards/operators (god >= 1) are excluded. */
  static final int ORDINARY_PLAYER = 0;

  @PersistenceContext(unitName = "karchangamePU")
  EntityManager em; // package-private for the observer test

  @Transactional(Transactional.TxType.REQUIRES_NEW)
  void onWorldReady(@Observes WorldBecameReady event)
  {
    // The spawn id rides on the event: the event fires synchronously during WorldStateService's @Singleton
    // startup, so calling back into that still-initializing Singleton for it would be an illegal EJB loopback.
    long spawn = event.spawnRoomId();
    int moved = em.createNativeQuery(
        "UPDATE mm_usertable SET room = ?1 WHERE god = ?2 AND room = ?3")
      .setParameter(1, spawn)
      .setParameter(2, ORDINARY_PLAYER)
      .setParameter(3, BOOTSTRAP_HOLDING_ROOM)
      .executeUpdate();
    LOGGER.log(Level.INFO, "World READY ({0}): relocated {1} player(s) from the holding room into spawn room {2}.",
      new Object[]{event.trigger(), moved, spawn});
  }
}
