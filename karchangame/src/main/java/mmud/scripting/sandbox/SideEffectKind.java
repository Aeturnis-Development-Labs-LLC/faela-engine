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
 * The closed vocabulary of side effects a sandbox test-run can journal (ADR-0002 §5). Each kind maps to a
 * mutating operation on the production scripting surface; a new scripting mutator must add a kind here (and
 * a {@link SideEffect} factory), so the journal can never silently under-report an effect.
 *
 * <p>The full production mutator surface is: messaging, attributes, movement, money, inventory, and
 * {@code Room}'s world-topology setters (exits/description/picture). {@code title}/{@code image} are
 * read-only and therefore produce no kind.
 */
public enum SideEffectKind
{
  MESSAGE_ROOM,
  MESSAGE_PERSON,
  MESSAGE_SELF,
  MESSAGE_ROOM_EXCL,
  SET_ATTRIBUTE,
  REMOVE_ATTRIBUTE,
  MOVE,
  TRANSFER_MONEY,
  ADD_ITEM,
  REMOVE_ITEM,
  CREATE_ITEM,
  SET_ROOM_EXIT,
  SET_ROOM_DESCRIPTION,
  SET_ROOM_PICTURE
}
