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
 * The read-only materialisation boundary for a sandbox test-run (ADR-0002 §2): it produces immutable
 * {@link PersonSnapshot}/{@link RoomSnapshot}/{@link ItemSnapshot} values from some world of record and
 * <b>never</b> exposes a managed entity. Production implements it with scalar/DTO projection queries inside
 * the deputy transaction (so nothing is ever managed and no flush can write); tests implement it in memory.
 *
 * <p>The lookup methods preserve the <b>live proxy semantics</b> that are part of the contract — in
 * particular {@link #findPlayingPerson(String)} resolves only a <i>currently-playing</i> person, exactly as
 * production {@code Persons.find} does, not merely "a person row exists".
 */
public interface SandboxSource
{
  /** A currently-playing person by name, or {@code null} if no such player is online. */
  PersonSnapshot findPlayingPerson(String name);

  /** A room by id, or {@code null} if none. */
  RoomSnapshot findRoom(long id);

  /** An existing item by id, or {@code null} if none. Used to lazily materialise inventory/room items. */
  ItemSnapshot loadItem(int id);

  /** The definition backing {@code Items.createItem}, or {@code null} if the definition number is unknown. */
  ItemDefinitionView findItemDefinition(int itemdefnr);

  /** A world-wide attribute value by name, or {@code null} if unset ({@code World.getAttribute}). */
  String worldAttribute(String name);

  /** The slice of an item definition the scripting surface can read off a created item. */
  record ItemDefinitionView(long id, String name, String description)
  {
  }
}
