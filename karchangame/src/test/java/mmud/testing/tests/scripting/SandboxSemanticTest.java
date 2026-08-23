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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;

import mmud.exceptions.PersonNotFoundException;

import mmud.scripting.sandbox.ItemSnapshot;
import mmud.scripting.sandbox.PersonSnapshot;
import mmud.scripting.sandbox.RoomSnapshot;
import mmud.scripting.sandbox.SandboxItem;
import mmud.scripting.sandbox.SandboxItems;
import mmud.scripting.sandbox.SandboxPerson;
import mmud.scripting.sandbox.SandboxPersons;
import mmud.scripting.sandbox.SandboxRoom;
import mmud.scripting.sandbox.SandboxRooms;
import mmud.scripting.sandbox.SandboxSource;
import mmud.scripting.sandbox.SandboxWorld;
import mmud.scripting.sandbox.SideEffectKind;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

/**
 * A4.4b semantic gate (ADR-0002 §6.2): the sandbox's write-then-read behaviour matches production, and the
 * journal records only production-permitted effects. Exercised through the doubles directly (the GraalVM
 * dispatch path is covered separately once the sandbox execution context lands).
 */
public class SandboxSemanticTest
{
  private SandboxWorld world;

  private static PersonSnapshot person(String name, long room, int money, Map<String, String> attrs,
    List<Integer> inventory)
  {
    return new PersonSnapshot(name, "male", null, room, money, attrs, inventory, Map.of(), Map.of());
  }

  private static RoomSnapshot room(long id, String... occupants)
  {
    return new RoomSnapshot(id, Map.of(), "A plain room.", "plain.gif", "Room " + id, "room.gif",
      Map.of(), List.of(), List.of(occupants));
  }

  @BeforeMethod
  public void setup()
  {
    SandboxSource source = new InMemorySandboxSource()
      .withPerson(person("Marvin", 1, 100, Map.of("mood", "grumpy"), List.of()))
      .withPerson(person("Bob", 1, 0, Map.of(), List.of()))
      // Room 1 holds Marvin, Bob, and a non-playing mobile "goblin" (an occupant, not in the playing-set).
      .withRoom(room(1, "Marvin", "Bob", "goblin"))
      .withRoom(room(2))
      .withDefinition(new SandboxSource.ItemDefinitionView(50, "a brass lantern", "It glows softly."))
      .withWorldAttribute("season", "winter");
    world = new SandboxWorld(source);
  }

  @Test
  public void attributeWriteThenReadIsConsistent()
  {
    SandboxPerson marvin = world.findPlayingPerson("Marvin");
    assertThat(marvin.getAttribute("mood")).isEqualTo("grumpy"); // from snapshot
    marvin.setAttribute("mood", "cheerful");
    assertThat(marvin.getAttribute("mood")).isEqualTo("cheerful"); // overlay wins
    assertThat(marvin.isAttribute("mood")).isTrue();
    assertThat(marvin.removeAttribute("mood")).isTrue();
    assertThat(marvin.isAttribute("mood")).isFalse(); // removed, even though the snapshot had it
  }

  @Test
  public void moveWriteThenReadIsConsistent()
  {
    SandboxPerson marvin = world.findPlayingPerson("Marvin");
    SandboxRoom room2 = world.findRoom(2);
    assertThat(marvin.getRoom().getId()).isEqualTo(1L);
    marvin.setRoom(room2);
    assertThat(marvin.getRoom().getId()).isEqualTo(2L);
  }

  @Test
  public void roomExitWriteThenReadIsConsistent()
  {
    SandboxRoom room1 = world.findRoom(1);
    SandboxRoom room2 = world.findRoom(2);
    assertThat(room1.getWest()).isNull();
    room1.setWest(room2);
    assertThat(room1.getWest()).isNotNull();
    assertThat(room1.getWest().getId()).isEqualTo(2L);
    room1.setWest(null); // remove the exit
    assertThat(room1.getWest()).isNull();
  }

  @Test
  public void descriptionAndPictureWriteThenReadIsConsistent()
  {
    SandboxRoom room1 = world.findRoom(1);
    room1.setDescription("A room lit by a warm fire.");
    room1.setPicture("fire.gif");
    assertThat(room1.getDescription()).isEqualTo("A room lit by a warm fire.");
    assertThat(room1.getPicture()).isEqualTo("fire.gif");
  }

  @Test
  public void transferMoneySucceedsAndJournalsWhenAffordable()
  {
    SandboxPerson marvin = world.findPlayingPerson("Marvin");
    SandboxPerson bob = world.findPlayingPerson("Bob");
    assertThat(marvin.transferMoney(30, bob)).isTrue();
    assertThat(marvin.getMoney()).isEqualTo(70);
    assertThat(bob.getMoney()).isEqualTo(30);
    assertThat(world.journal()).anyMatch(e -> e.kind() == SideEffectKind.TRANSFER_MONEY);
  }

  @Test
  public void transferMoneyBeyondBalanceReturnsFalseAndJournalsNothing()
  {
    SandboxPerson bob = world.findPlayingPerson("Bob"); // has 0
    SandboxPerson marvin = world.findPlayingPerson("Marvin");
    assertThat(bob.transferMoney(50, marvin)).isFalse();
    assertThat(bob.getMoney()).isEqualTo(0);
    assertThat(marvin.getMoney()).isEqualTo(100);
    assertThat(world.journal()).noneMatch(e -> e.kind() == SideEffectKind.TRANSFER_MONEY);
  }

  @Test
  public void createAddInventoryRemoveIsConsistent()
  {
    SandboxItems items = new SandboxItems(world);
    SandboxPerson marvin = world.findPlayingPerson("Marvin");
    SandboxItem lantern = items.createItem(50);
    assertThat(lantern).isNotNull();
    assertThat(lantern.getName()).isEqualTo("a brass lantern");
    assertThat(marvin.inventory()).isEmpty();
    assertThat(marvin.addItem(lantern)).isSameAs(lantern);
    assertThat(marvin.inventory()).hasSize(1);
    assertThat(marvin.inventory()[0].getItemdef()).isEqualTo(50L);
    marvin.removeItem(lantern);
    assertThat(marvin.inventory()).isEmpty();
  }

  @Test
  public void createItemWithUnknownDefinitionReturnsNull()
  {
    SandboxItems items = new SandboxItems(world);
    assertThat(items.createItem(9999)).isNull();
  }

  @Test
  public void findResolvesOnlyCurrentlyPlayingPersons()
  {
    SandboxPersons persons = new SandboxPersons(world);
    assertThat(persons.find("Marvin")).isNotNull();
    assertThat(persons.find("Ghost")).isNull(); // exists nowhere / not playing
    assertThat(persons.find("goblin")).isNull(); // a room occupant, but NOT in the playing-set
  }

  @Test
  public void roomMessageToAnOrdinaryOccupantSucceeds()
  {
    SandboxRoom room1 = world.findRoom(1);
    room1.sendMessage("Bob", "Welcome.");
    assertThat(world.journal()).last().satisfies(e ->
    {
      assertThat(e.kind()).isEqualTo(SideEffectKind.MESSAGE_PERSON);
      assertThat(e.target().key()).isEqualTo("Bob");
    });
  }

  @Test
  public void roomMessageToANonPlayingMobileOccupantSucceeds()
  {
    // The key separation: "goblin" is a room occupant but not in the playing-set. Room messaging must
    // resolve it via room membership (Room.retrievePerson), not Persons.find — else this would wrongly throw.
    SandboxRoom room1 = world.findRoom(1);
    room1.sendMessage("goblin", "Grrr.");
    assertThat(world.journal()).last().satisfies(e ->
      assertThat(e.target().key()).isEqualTo("goblin"));
  }

  @Test
  public void roomMessageTargetingIsCaseInsensitiveAndCanonicalises()
  {
    SandboxRoom room1 = world.findRoom(1);
    room1.sendMessage("bOb", "Hi."); // case-insensitive match, like Room.retrievePerson
    assertThat(world.journal()).last().satisfies(e ->
      assertThat(e.target().key()).isEqualTo("Bob")); // canonical occupant name
  }

  @Test
  public void roomMessageToAnAbsentPersonThrows()
  {
    SandboxRoom room1 = world.findRoom(1);
    assertThatThrownBy(() -> room1.sendMessage("Zaphod", "Hi."))
      .isInstanceOf(PersonNotFoundException.class);
  }

  @Test
  public void roomMessageToSomeoneWhoMovedAwayThrows()
  {
    SandboxRoom room1 = world.findRoom(1);
    SandboxRoom room2 = world.findRoom(2);
    world.findPlayingPerson("Bob").setRoom(room2); // Bob leaves room 1
    assertThatThrownBy(() -> room1.sendMessage("Bob", "Still there?"))
      .isInstanceOf(PersonNotFoundException.class);
  }

  @Test
  public void roomMessageReachesSomeoneWhoMovedIn()
  {
    // The complementary half: Bob starts in room 1, moves to room 2, and room 2 can now message him
    // (a materialised person who moved in) while room 1 can no longer reach him.
    SandboxRoom room1 = world.findRoom(1);
    SandboxRoom room2 = world.findRoom(2); // Bob is not a snapshot occupant of room 2
    world.findPlayingPerson("Bob").setRoom(room2);
    room2.sendMessage("Bob", "Welcome next door.");
    assertThat(world.journal()).last().satisfies(e ->
    {
      assertThat(e.kind()).isEqualTo(SideEffectKind.MESSAGE_PERSON);
      assertThat(e.target().key()).isEqualTo("Bob");
    });
    assertThatThrownBy(() -> room1.sendMessage("Bob", "Come back?"))
      .isInstanceOf(PersonNotFoundException.class);
  }

  @Test
  public void roomsAndWorldProxyReadThrough()
  {
    SandboxRooms rooms = new SandboxRooms(world);
    assertThat(rooms.find(2L).getId()).isEqualTo(2L);
    assertThat(rooms.find(999L)).isNull();
    assertThat(world.worldAttribute("season")).isEqualTo("winter");
  }

  @Test
  public void findReturnsTheSameDoubleForTheSameTarget()
  {
    // Stable identity + one overlay slice (Invariant 3): a second find sees the first find's write.
    world.findPlayingPerson("Marvin").setAttribute("mood", "elated");
    assertThat(world.findPlayingPerson("Marvin").getAttribute("mood")).isEqualTo("elated");
  }
}
