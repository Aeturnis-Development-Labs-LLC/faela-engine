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

import java.util.List;
import java.util.Map;

/**
 * An immutable, point-in-time semantic snapshot of everything the production {@code Person} scripting
 * surface can read (ADR-0002 §2): identity, location, money, attributes, inventory, and worn/wielded
 * relationships. Read once from a currently-playing person, never written back — all mutation goes to the
 * {@link SandboxWorld} overlay.
 *
 * @param name      the person's name (immutable identity, also the {@link EntityRef} key).
 * @param sex       {@code getSex()}.
 * @param guild     guild name, or {@code null} (non-users / no guild).
 * @param roomId    the room the person starts in.
 * @param money     starting copper.
 * @param attributes starting attribute values by name.
 * @param inventory  item ids in the person's inventory.
 * @param worn       item id by wear position (e.g. {@code ON_HEAD}).
 * @param wielded    item id by wield position (e.g. {@code WIELD_LEFT}).
 */
public record PersonSnapshot(
  String name,
  String sex,
  String guild,
  long roomId,
  int money,
  Map<String, String> attributes,
  List<Integer> inventory,
  Map<String, Integer> worn,
  Map<String, Integer> wielded)
{
  public PersonSnapshot
  {
    attributes = Map.copyOf(attributes);
    inventory = List.copyOf(inventory);
    worn = Map.copyOf(worn);
    wielded = Map.copyOf(wielded);
  }
}
