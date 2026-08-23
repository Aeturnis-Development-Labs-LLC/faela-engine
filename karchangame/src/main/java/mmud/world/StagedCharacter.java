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
 * A staged non-player character (ADR-0004 2c.3): a world-declared NPC, validated but not yet committed.
 *
 * <p>Identity is the {@code name} — the natural key of {@code mm_usertable} — so a reinstall updates the
 * same row. Only NPC kinds are stageable: a world package never carries player accounts (those are created
 * through the engine's registration path; a package must not ship credentials) nor operators.
 *
 * @param name   the character's name (the {@code mm_usertable} primary key; letters only, 3–20 chars).
 * @param god    the {@code mm_usertable.god} discriminator: {@code 2} (bot, not fightable) or {@code 3} (mob).
 * @param room   the slug of the room the character stands in.
 * @param title  optional display title.
 * @param race   the race (free text, ≤50).
 * @param sex    one of {@code male}, {@code female}, {@code other} (the engine's closed {@code Sex} set).
 * @param age    optional age descriptor (≤20).
 * @param height optional height descriptor (≤20).
 */
public record StagedCharacter(String name, int god, String room, String title, String race, String sex,
                              String age, String height)
{
}
