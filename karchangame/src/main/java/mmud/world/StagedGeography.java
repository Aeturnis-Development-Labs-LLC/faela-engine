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

import java.util.List;

/**
 * A world's staged geography — its areas and the room graph within them (ADR-0004 §2 {@code data/}). This is
 * the minimal playable core: rooms + exits + their areas, validated together (every room's area exists, every
 * exit targets a known room) so the room graph is internally consistent before any database write. Actors and
 * items are staged separately (they land with the conformance world in 2c.3).
 *
 * @param areas the world's areas.
 * @param rooms the world's rooms, exits referencing rooms in this same set.
 */
public record StagedGeography(List<StagedArea> areas, List<StagedRoom> rooms)
{
}
