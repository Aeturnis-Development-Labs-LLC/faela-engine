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
 * A staged item (ADR-0004 2c.3): an item <b>definition</b> plus, optionally, one <b>placement</b> of it in a
 * room. Validated but not yet committed.
 *
 * <p>Identity is the {@code key} — a stable lowercase-kebab-case slug persisted as {@code mm_items.slug}
 * (V11), the item analogue of the room slug: the loader assigns the numeric {@code mm_items.id} and keeps it
 * stable across reinstalls by matching on the slug. The player-facing words are {@code adjectives} +
 * {@code name}: {@code get brass key} matches an item whose name is {@code key} and whose adjectives contain
 * {@code brass}.
 *
 * @param key         the definition slug.
 * @param name        the noun the player types last ({@code key} in {@code get brass key}).
 * @param adjectives  space/comma-separated adjectives the player may prefix; may be empty, never null.
 * @param title       the short title shown when looked at.
 * @param description the long description.
 * @param room        the slug of the room one instance is placed in, or {@code null} for a definition only.
 * @param getable     whether a player can pick it up.
 * @param dropable    whether a player can put it down.
 * @param weight      weight units (the engine's inventory arithmetic).
 */
public record StagedItem(String key, String name, String adjectives, String title, String description,
                         String room, boolean getable, boolean dropable, int weight)
{
}
