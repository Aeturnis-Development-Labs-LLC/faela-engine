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

/**
 * A stable, value-based handle for an entity in the sandbox overlay and journal (ADR-0002 §2): a person is
 * keyed by name, a room by id, an item by (possibly synthetic) id. Two doubles for the same target share
 * one {@code EntityRef}, so the {@link SandboxWorld} cache returns the same double and the same overlay
 * slice (Invariant 3 — write-then-read consistency).
 */
public record EntityRef(Type type, String key)
{
  public enum Type
  {
    PERSON, ROOM, ITEM
  }

  public static EntityRef person(String name)
  {
    return new EntityRef(Type.PERSON, name);
  }

  public static EntityRef room(long id)
  {
    return new EntityRef(Type.ROOM, Long.toString(id));
  }

  public static EntityRef item(int id)
  {
    return new EntityRef(Type.ITEM, Integer.toString(id));
  }

  /** The room id for a {@code ROOM} ref. */
  public long roomId()
  {
    return Long.parseLong(key);
  }

  /** The item id for an {@code ITEM} ref. */
  public int itemId()
  {
    return Integer.parseInt(key);
  }
}
