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
package mmud.scripting.sandbox;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import jakarta.persistence.EntityManager;

import mmud.database.entities.characters.Person;
import mmud.database.entities.characters.User;
import mmud.database.entities.game.Room;
import mmud.database.entities.game.Worldattribute;
import mmud.database.entities.items.Item;
import mmud.database.entities.items.ItemDefinition;
import mmud.database.enums.Wearing;
import mmud.database.enums.Wielding;

/**
 * The production {@link SandboxSource}: materialises immutable snapshots from the live database for a sandbox
 * test-run (ADR-0002 §2), <b>copying values out and retaining no managed entity</b>. This is the one place
 * where structural isolation could be accidentally violated, so the discipline is explicit:
 *
 * <ul>
 *   <li>attributes are read via <b>scalar projection queries</b> ({@code SELECT a.name, a.value …}) — the
 *       result is values, never a managed {@code *attribute} entity;</li>
 *   <li>each root entity is {@code em.find}-ed, its needed fields/associations copied into a plain snapshot
 *       <b>while managed</b>, then {@link EntityManager#detach} detaches it — the snapshot holds only
 *       Strings/numbers/ids, no managed reference, and the sandbox never calls {@code persist/merge/flush};</li>
 *   <li>lookup semantics mirror the live proxies: {@link #findPlayingPerson} returns a person only when
 *       {@code isActive()} (the playing-set), and {@link #findRoom}'s occupants come from the room's
 *       active-persons association ({@code Room.getPersons(null)}, incl. bots/mobiles) — the set
 *       {@code Room.sendMessage(targetName, …)} resolves against.</li>
 * </ul>
 *
 * The run itself must execute under REPEATABLE READ within a single transaction so these lazily-materialised
 * reads observe one consistent snapshot (ADR-0002 §2, Invariant 12) — the REST layer asserts that precondition.
 */
public final class ProductionSandboxSource implements SandboxSource
{
  private final EntityManager em;

  public ProductionSandboxSource(EntityManager em)
  {
    this.em = em;
  }

  @Override
  public PersonSnapshot findPlayingPerson(String name)
  {
    Person person = em.find(Person.class, name);
    if (person == null)
    {
      return null;
    }
    if (!person.isActive())
    {
      // Playing-set semantics (as Persons.find): a non-playing person does not resolve. Detach the entity
      // we materialised so this path retains no managed reference either (the isolation-boundary discipline).
      em.detach(person);
      return null;
    }
    String sex = person.getSex() == null ? null : person.getSex().toString();
    String guild = (person instanceof User user && user.getGuild() != null) ? user.getGuild().getName() : null;
    long roomId = person.getRoom().getId();
    int money = person.getMoney() == null ? 0 : person.getMoney();
    List<Integer> inventory = person.getItems().stream().map(Item::getId).toList();
    Map<String, Integer> worn = new HashMap<>();
    for (Wearing position : Wearing.values())
    {
      Item item = person.wears(position);
      if (item != null)
      {
        worn.put(position.name(), item.getId());
      }
    }
    Map<String, Integer> wielded = new HashMap<>();
    for (Wielding position : Wielding.values())
    {
      Item item = person.wields(position);
      if (item != null)
      {
        wielded.put(position.name(), item.getId());
      }
    }
    Map<String, String> attributes = personAttributes(name);
    em.detach(person);
    return new PersonSnapshot(name, sex, guild, roomId, money, attributes, inventory, worn, wielded);
  }

  @Override
  public RoomSnapshot findRoom(long id)
  {
    Room room = em.find(Room.class, id);
    if (room == null)
    {
      return null;
    }
    Map<String, Long> exits = new HashMap<>();
    exits.put("WEST", exitId(room.getWest()));
    exits.put("EAST", exitId(room.getEast()));
    exits.put("NORTH", exitId(room.getNorth()));
    exits.put("SOUTH", exitId(room.getSouth()));
    exits.put("UP", exitId(room.getUp()));
    exits.put("DOWN", exitId(room.getDown()));
    Map<String, String> attributes = roomAttributes(id); // scalar projection, not managed Roomattribute entities
    List<Integer> items = room.getItems().stream().map(Item::getId).toList();
    List<String> occupants = room.getPersons(null).stream().map(Person::getName).toList();
    RoomSnapshot snapshot = new RoomSnapshot(id, exits, room.getContents(), room.getPicture(),
      room.getTitle(), room.getImage(), attributes, items, occupants);
    em.detach(room);
    return snapshot;
  }

  @Override
  public ItemSnapshot loadItem(int id)
  {
    Item item = em.find(Item.class, id);
    if (item == null)
    {
      return null;
    }
    ItemDefinition definition = item.getItemDefinition();
    long itemdef = definition.getId();
    String name = definition.getName();
    String description = item.getDescription();
    Map<String, String> attributes = itemAttributes(id);
    // container is not needed here: inventory membership is seeded from the person/room snapshots that own
    // the item; loadItem materialises an already-placed item the script reached (getItems/wears/wields).
    ItemSnapshot snapshot = new ItemSnapshot(id, itemdef, name, description, attributes, null);
    em.detach(item);
    return snapshot;
  }

  @Override
  public ItemDefinitionView findItemDefinition(int itemdefnr)
  {
    ItemDefinition definition = em.find(ItemDefinition.class, (long) itemdefnr);
    if (definition == null)
    {
      return null;
    }
    ItemDefinitionView view = new ItemDefinitionView(definition.getId(), definition.getName(),
      definition.getDescription());
    em.detach(definition);
    return view;
  }

  @Override
  public String worldAttribute(String name)
  {
    Worldattribute attribute = em.find(Worldattribute.class, name);
    if (attribute == null)
    {
      return null;
    }
    String value = attribute.getContents(); // Worldattribute stores its value in the "contents" column
    em.detach(attribute);
    return value;
  }

  private static Long exitId(Room room)
  {
    return room == null ? null : room.getId();
  }

  private Map<String, String> personAttributes(String personName)
  {
    // Scalar projection: values, never a managed Charattribute entity.
    List<Object[]> rows = em.createQuery(
        "SELECT c.name, c.value FROM Charattribute c WHERE c.person.name = :person", Object[].class)
      .setParameter("person", personName)
      .getResultList();
    return toAttributeMap(rows);
  }

  private Map<String, String> roomAttributes(long roomId)
  {
    List<Object[]> rows = em.createQuery(
        "SELECT a.name, a.value FROM Roomattribute a WHERE a.room.id = :roomid", Object[].class)
      .setParameter("roomid", roomId)
      .getResultList();
    return toAttributeMap(rows);
  }

  private Map<String, String> itemAttributes(int itemId)
  {
    List<Object[]> rows = em.createQuery(
        "SELECT a.name, a.value FROM Itemattribute a WHERE a.item.id = :itemid", Object[].class)
      .setParameter("itemid", itemId)
      .getResultList();
    return toAttributeMap(rows);
  }

  private static Map<String, String> toAttributeMap(List<Object[]> rows)
  {
    Map<String, String> map = new HashMap<>();
    for (Object[] row : rows)
    {
      String value = (String) row[1];
      if (value != null) // a null-valued attribute reads as "unset", matching getAttribute semantics
      {
        map.put((String) row[0], value);
      }
    }
    return map;
  }
}
