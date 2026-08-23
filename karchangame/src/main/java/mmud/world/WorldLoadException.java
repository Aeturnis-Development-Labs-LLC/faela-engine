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
 * A world could not be located, validated, or installed (ADR-0004 §3). Thrown by the provider/loader when a
 * world is <b>configured but broken</b> — a missing/malformed manifest, an incompatible {@code requires}, a
 * worldId that collides with the store's binding, or invalid staged content. It is distinct from "no world
 * configured" (which is {@code Optional.empty()} and healthy): a {@code WorldLoadException} drives
 * {@code WorldState.LOAD_FAILED}, never a silent world-empty.
 */
public class WorldLoadException extends RuntimeException
{
  public WorldLoadException(String message)
  {
    super(message);
  }

  public WorldLoadException(String message, Throwable cause)
  {
    super(message, cause);
  }
}
