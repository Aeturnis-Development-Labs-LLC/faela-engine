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
 * A world area, staged and validated from {@code data/areas.json} (ADR-0004 §3 step 4). {@code area} is the
 * internal key rooms reference; {@code shortdesc} is the visible name. {@code owner} is optional — world
 * content need not name the engine operator (nullable {@code mm_area.owner}), keeping the world tree free of
 * any operator identity.
 *
 * @param area        the area key (PK, ≤49 chars), referenced by {@link StagedRoom#area()}.
 * @param shortdesc   the visible short name.
 * @param description the area description.
 * @param owner       optional authoring attribution (an engine admin name), or {@code null}.
 */
public record StagedArea(String area, String shortdesc, String description, String owner)
{
}
