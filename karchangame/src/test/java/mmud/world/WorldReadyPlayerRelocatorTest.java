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

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;

import org.testng.annotations.Test;

/**
 * ADR-0004 2c.2: on WorldBecameReady the relocator moves ordinary players (god = 0) out of the engine holding
 * room (0) into the resolved spawn room — and touches nobody else. The bound parameters ARE the safety
 * contract (right room target, right god scope, right source room), so the test asserts them.
 */
public class WorldReadyPlayerRelocatorTest
{
  @Test
  public void itRelocatesOrdinaryPlayersFromTheHoldingRoomToSpawn()
  {
    WorldReadyPlayerRelocator relocator = new WorldReadyPlayerRelocator();
    relocator.em = mock(EntityManager.class);

    Query query = mock(Query.class);
    when(relocator.em.createNativeQuery(anyString())).thenReturn(query);
    when(query.setParameter(anyInt(), org.mockito.ArgumentMatchers.any())).thenReturn(query);
    when(query.executeUpdate()).thenReturn(3);

    // The spawn id rides on the event (no callback into WorldStateService).
    relocator.onWorldReady(new WorldBecameReady("BOOT", 1L));

    verify(query).setParameter(1, 1L);                                          // -> spawn room
    verify(query).setParameter(2, WorldReadyPlayerRelocator.ORDINARY_PLAYER);   // only god = 0
    verify(query).setParameter(3, WorldReadyPlayerRelocator.BOOTSTRAP_HOLDING_ROOM); // only room 0 occupants
    verify(query).executeUpdate();
  }
}
