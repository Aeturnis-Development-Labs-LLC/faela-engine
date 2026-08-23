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

import java.util.Optional;

/**
 * Locates the world a deployment should load (ADR-0004 §3, step 1). The engine ships with <b>no</b> provider
 * result by default (world-empty); a deployment supplies one (a directory, packaged artifact, or config
 * pointer). Returning empty is normal and healthy — it means {@code WorldState.NOT_LOADED}.
 *
 * <p>2b: {@link #locate()} now returns the manifest <b>and</b> the content root ({@link LocatedWorld}) the
 * {@code ContentLoader} reads staged content from.
 */
public interface WorldProvider
{
  /** The world to install (manifest + content root), or empty when none is configured (world-empty). */
  Optional<LocatedWorld> locate();
}
