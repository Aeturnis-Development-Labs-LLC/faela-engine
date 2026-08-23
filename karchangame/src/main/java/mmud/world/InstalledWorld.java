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
 * What is actually installed in this persistence store (ADR-0004 §2). {@code baseContentVersion} is the
 * packaged manifest version that was installed; {@code localRevision}/{@code dirty} track authored divergence
 * since — a deputy edit bumps these (in the same transaction as the edit, ADR-0004 Inv. 8), it never rewrites
 * {@code worldId} or the baseline. Analogous to a git tag + working-tree edits.
 *
 * <p>A store is bound to <b>one</b> {@code worldId} (ADR-0004 Inv. 7): installing a different world into a
 * non-empty store is refused without an explicit reset.
 *
 * @param worldId            the installed world's identity.
 * @param baseContentVersion the manifest baseline version that was installed.
 * @param localRevision      count of authored mutations since install (0 when pristine).
 * @param dirty              whether any authored divergence exists.
 */
public record InstalledWorld(
  String worldId,
  String baseContentVersion,
  long localRevision,
  boolean dirty)
{
  // The 2a/2b InstalledWorld.seeded() placeholder was retired in 2c.2: readiness is now install-authoritative,
  // so a READY world always carries the loader's real record — there is no "bridged world with no loader
  // record" path left to fall back for.
}
