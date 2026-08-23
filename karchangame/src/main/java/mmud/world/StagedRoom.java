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

import java.util.Map;

/**
 * A world room, staged and validated from {@code data/rooms.json} (ADR-0004 §3 step 4).
 *
 * <p><b>Identity is a stable slug ({@code key}), not a database id.</b> The numeric {@code mm_rooms.id} is an
 * incidental, loader-managed detail; the world author, the exit graph, the spawn declaration, and downstream
 * consumers (e.g. an asset/art pipeline keying visuals to rooms) all reference a room by its slug, which
 * survives id reassignment. 2c.2 persists the slug on the room and maps it to an assigned numeric id.
 *
 * @param key      the stable world-level room slug (unique within the world).
 * @param title    the room's short title.
 * @param contents the room description / body.
 * @param area     the {@link StagedArea#area()} this room belongs to.
 * @param exits    direction (north/south/east/west/up/down) → destination room slug.
 * @param owner    optional authoring attribution, or {@code null} (world content need not name the operator).
 */
public record StagedRoom(String key, String title, String contents, String area, Map<String, String> exits,
                         String owner)
{
}
