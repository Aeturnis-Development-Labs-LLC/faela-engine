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

import java.util.HashMap;
import java.util.Map;

import mmud.scripting.sandbox.ItemSnapshot;
import mmud.scripting.sandbox.PersonSnapshot;
import mmud.scripting.sandbox.RoomSnapshot;
import mmud.scripting.sandbox.SandboxSource;

/**
 * A tiny in-memory {@link SandboxSource} for sandbox unit tests: no DB, no managed entities — just the
 * immutable snapshot values a test wires up. Proves the sandbox behaves against any world of record, which
 * is the whole point of the materialisation boundary.
 */
final class InMemorySandboxSource implements SandboxSource
{
  private final Map<String, PersonSnapshot> playing = new HashMap<>();
  private final Map<Long, RoomSnapshot> rooms = new HashMap<>();
  private final Map<Integer, ItemSnapshot> items = new HashMap<>();
  private final Map<Integer, ItemDefinitionView> definitions = new HashMap<>();
  private final Map<String, String> worldAttributes = new HashMap<>();

  InMemorySandboxSource withPerson(PersonSnapshot person)
  {
    playing.put(person.name(), person);
    return this;
  }

  InMemorySandboxSource withRoom(RoomSnapshot room)
  {
    rooms.put(room.id(), room);
    return this;
  }

  InMemorySandboxSource withItem(ItemSnapshot item)
  {
    items.put(item.id(), item);
    return this;
  }

  InMemorySandboxSource withDefinition(ItemDefinitionView def)
  {
    definitions.put((int) def.id(), def);
    return this;
  }

  InMemorySandboxSource withWorldAttribute(String name, String value)
  {
    worldAttributes.put(name, value);
    return this;
  }

  @Override
  public PersonSnapshot findPlayingPerson(String name)
  {
    return playing.get(name);
  }

  @Override
  public RoomSnapshot findRoom(long id)
  {
    return rooms.get(id);
  }

  @Override
  public ItemSnapshot loadItem(int id)
  {
    return items.get(id);
  }

  @Override
  public ItemDefinitionView findItemDefinition(int itemdefnr)
  {
    return definitions.get(itemdefnr);
  }

  @Override
  public String worldAttribute(String name)
  {
    return worldAttributes.get(name);
  }
}
