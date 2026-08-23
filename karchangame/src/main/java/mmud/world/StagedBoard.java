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
package mmud.world;

/**
 * A staged message board (ADR-0004 2c.4): the <i>initial conditions</i> of a board — name, description, the
 * room it hangs in. Identity is the {@code name}. Boards are <b>seed-if-absent</b>: a package supplies a board
 * that does not exist yet and never overwrites or re-anchors one that does (re-anchoring is a 2d reconciliation
 * policy). A packaged board is world/system-owned ({@code owner = NULL}); the engine treats a board named
 * {@code logonmessage} as the news board by convention, but no world is required to declare one.
 *
 * @param name        the board name ({@code mm_boards.name}, ≤ 80).
 * @param description the board's description (shown when read).
 * @param room        the slug of the room the board hangs in.
 */
public record StagedBoard(String name, String description, String room)
{
}
