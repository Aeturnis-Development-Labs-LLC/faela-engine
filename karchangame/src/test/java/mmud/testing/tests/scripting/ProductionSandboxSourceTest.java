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
package mmud.testing.tests.scripting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Collections;
import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;

import mmud.database.entities.characters.Person;
import mmud.database.entities.game.Room;
import mmud.scripting.sandbox.PersonSnapshot;
import mmud.scripting.sandbox.ProductionSandboxSource;
import mmud.scripting.sandbox.RoomSnapshot;
import org.testng.annotations.Test;

/**
 * A4.4b materialiser discipline (ADR-0002 §2, Invariant 1/12): the {@link ProductionSandboxSource} copies
 * values out of managed entities into plain snapshots and <b>detaches every entity it touches</b>, retaining
 * no managed reference and never persisting/merging/flushing — so a test-run cannot write the live world.
 * The live isolation (no DB row change end-to-end) is verified on the compose stack via the REST endpoint;
 * this proves the copy-then-detach contract in isolation, before any endpoint is wired around it.
 */
public class ProductionSandboxSourceTest
{
  @SuppressWarnings("unchecked")
  private static TypedQuery<Object[]> attributeQuery(EntityManager em, List<Object[]> rows)
  {
    TypedQuery<Object[]> query = mock(TypedQuery.class);
    when(em.createQuery(anyString(), eq(Object[].class))).thenReturn(query);
    when(query.setParameter(anyString(), org.mockito.ArgumentMatchers.any())).thenReturn(query);
    when(query.getResultList()).thenReturn(rows);
    return query;
  }

  @Test
  public void playingPersonIsCopiedIntoASnapshotAndTheEntityIsDetached()
  {
    EntityManager em = mock(EntityManager.class);
    Person person = mock(Person.class);
    Room room = mock(Room.class);
    when(person.isActive()).thenReturn(true);
    when(person.getName()).thenReturn("Marvin");
    when(person.getRoom()).thenReturn(room);
    when(room.getId()).thenReturn(1L);
    when(person.getMoney()).thenReturn(100);
    when(person.getItems()).thenReturn(Collections.emptySet());
    when(em.find(Person.class, "Marvin")).thenReturn(person);
    attributeQuery(em, List.<Object[]>of(new Object[]{"mood", "grumpy"}));

    ProductionSandboxSource source = new ProductionSandboxSource(em);
    PersonSnapshot snapshot = source.findPlayingPerson("Marvin");

    assertThat(snapshot).isNotNull();
    assertThat(snapshot.name()).isEqualTo("Marvin");
    assertThat(snapshot.roomId()).isEqualTo(1L);
    assertThat(snapshot.money()).isEqualTo(100);
    assertThat(snapshot.attributes()).containsEntry("mood", "grumpy");
    // The isolation-critical guarantee: the managed entity is detached, and nothing is written.
    verify(em).detach(person);
    verify(em, never()).merge(org.mockito.ArgumentMatchers.any());
    verify(em, never()).persist(org.mockito.ArgumentMatchers.any());
    verify(em, never()).flush();
  }

  @Test
  public void aNonPlayingPersonIsNotResolvedButIsStillDetached()
  {
    EntityManager em = mock(EntityManager.class);
    Person person = mock(Person.class);
    when(person.isActive()).thenReturn(false); // exists, but not currently playing
    when(em.find(Person.class, "Sleeper")).thenReturn(person);

    assertThat(new ProductionSandboxSource(em).findPlayingPerson("Sleeper")).isNull();
    // Even the not-resolved path retains no managed reference — the entity find() materialised is detached.
    verify(em).detach(person);
    verify(em, never()).flush();
  }

  @Test
  public void roomOccupantsComeFromRoomMembershipAndTheRoomIsDetached()
  {
    EntityManager em = mock(EntityManager.class);
    Room room = mock(Room.class);
    Person player = mock(Person.class);
    Person mobile = mock(Person.class); // a bot/mobile occupant, not necessarily in the playing-set
    when(player.getName()).thenReturn("Marvin");
    when(mobile.getName()).thenReturn("goblin");
    when(room.getItems()).thenReturn(Collections.emptySet());
    when(room.getPersons(null)).thenReturn(List.of(player, mobile));
    when(em.find(Room.class, 42L)).thenReturn(room);
    attributeQuery(em, Collections.emptyList()); // room attributes via scalar projection, not the entity set

    RoomSnapshot snapshot = new ProductionSandboxSource(em).findRoom(42L);

    assertThat(snapshot).isNotNull();
    assertThat(snapshot.occupants()).containsExactlyInAnyOrder("Marvin", "goblin");
    assertThat(snapshot.exits().get("WEST")).isNull(); // no exits stubbed
    // Room attributes are scalar-projected — the managed Roomattribute collection is never traversed.
    verify(room, never()).getAttributes();
    verify(em).detach(room);
    verify(em, never()).flush();
  }
}
