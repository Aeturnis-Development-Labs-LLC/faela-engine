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

import java.util.Map;

/**
 * An immutable, point-in-time semantic snapshot of everything the production {@code Item} scripting surface
 * can read (ADR-0002 §2): id, item-definition, name/description, attributes, and its initial containment.
 * A synthetic item created during a run ({@code Items.createItem}) is represented by an {@code ItemSnapshot}
 * with a synthetic id and {@code container == null} (not yet allocated).
 *
 * @param id          the item id (real, or synthetic for created items).
 * @param itemdef     the item-definition id ({@code getItemdef()}).
 * @param name        the item-definition name ({@code getName()}).
 * @param description {@code getDescription()}.
 * @param attributes  starting attribute values by name.
 * @param container   where the item starts (person/room/item), or {@code null} if unallocated.
 */
public record ItemSnapshot(
  int id,
  long itemdef,
  String name,
  String description,
  Map<String, String> attributes,
  EntityRef container)
{
  public ItemSnapshot
  {
    attributes = Map.copyOf(attributes);
  }
}
