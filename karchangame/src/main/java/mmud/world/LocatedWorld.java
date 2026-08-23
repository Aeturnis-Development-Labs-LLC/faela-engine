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

import java.nio.file.Path;

/**
 * A world the {@link WorldProvider} has located (ADR-0004 §3, step 1): its {@link WorldManifest} plus the
 * content {@code root} the {@code ContentLoader} reads staged content from. Keeping the root here (rather than
 * having the loader re-resolve config) lets a future non-filesystem provider (a packaged artifact extracted to
 * a temp dir) satisfy the same contract.
 *
 * @param manifest the parsed {@code world.json}.
 * @param root     the world content directory (contains {@code vocabulary/}, later {@code data/}, …).
 */
public record LocatedWorld(WorldManifest manifest, Path root)
{
}
