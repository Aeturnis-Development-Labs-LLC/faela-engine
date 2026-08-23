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
 * Whether a world is present and playable (ADR-0004 §4) — the second, independent dimension alongside
 * {@link EngineState}. {@code NOT_LOADED} with {@code EngineState.READY} is a healthy state: gameplay is
 * unavailable, admin/health/load facilities are up (Invariant 8b).
 */
public enum WorldState
{
  /** No world present. Gameplay unavailable; admin/health/load available. */
  NOT_LOADED,
  /** A world is being installed — an exclusive maintenance operation; gameplay unavailable (ADR-0004 §3). */
  LOADING,
  /** A world is loaded and playable. */
  READY,
  /** A world install failed; surfaced via health, retry possible. No world active. */
  LOAD_FAILED
}
