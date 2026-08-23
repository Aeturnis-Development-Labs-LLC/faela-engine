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

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * An immutable, point-in-time semantic snapshot of everything the production {@code Room} scripting surface
 * can read (ADR-0002 §2): id, the six directional exits, description/picture/title/image, attributes, and
 * item membership. {@code title}/{@code image} are read-only on the surface; the rest can be overlaid.
 *
 * @param id          the room id.
 * @param exits       destination room id by direction ({@code WEST}..{@code DOWN}); a {@code null} value
 *                    means no exit that way. The map always contains all six keys.
 * @param description {@code getDescription()} (the room contents text).
 * @param picture     {@code getPicture()}.
 * @param title       {@code getTitle()} (read-only).
 * @param image       {@code getImage()} (read-only).
 * @param attributes  attribute values by name.
 * @param items       item ids present in the room.
 * @param occupants   names of the persons present in the room at construction (players, bots, mobiles).
 *                    This is the set {@code Room.sendMessage(targetName, ...)} resolves against — matching
 *                    production's {@code Room.retrievePerson} (room membership, case-insensitive), <b>not</b>
 *                    the global {@code Persons.find} playing-set (ADR-0002 §2).
 */
public record RoomSnapshot(
  long id,
  Map<String, Long> exits,
  String description,
  String picture,
  String title,
  String image,
  Map<String, String> attributes,
  List<Integer> items,
  List<String> occupants)
{
  /** The six exit directions, in the order the production surface exposes them. */
  public static final List<String> DIRECTIONS = List.of("WEST", "EAST", "NORTH", "SOUTH", "UP", "DOWN");

  public RoomSnapshot
  {
    // Normalise the exit map to always hold all six keys (value may be null = no exit), then make immutable.
    // NB: Map.copyOf rejects null values, so exits uses an unmodifiable HashMap that permits them.
    Map<String, Long> normalised = new HashMap<>();
    for (String direction : DIRECTIONS)
    {
      normalised.put(direction, exits.get(direction));
    }
    exits = Collections.unmodifiableMap(normalised);
    attributes = Map.copyOf(attributes);
    items = List.copyOf(items);
    occupants = List.copyOf(occupants);
  }
}
