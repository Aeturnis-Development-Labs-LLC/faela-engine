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
 * The outcome of a {@link ContentLoader#install} call (ADR-0004 §3, Phase 2c.2): the persistence-bookkeeping
 * {@link InstalledWorld} plus the resolved <b>spawn room id</b>.
 *
 * <p>{@code spawnRoomId} is the crux of install-authoritative readiness (Invariant 8, 2c.2): it is non-null
 * <b>iff</b> the world carries geography and its declared spawn slug resolved to a committed room — i.e. iff
 * the world is materially playable. A world that ships no {@code geography} inventory installs its other
 * content (e.g. vocabulary) but yields {@code spawnRoomId == null}, so {@link WorldStateService} keeps it
 * {@code NOT_LOADED} rather than opening gameplay over a world nobody can stand in.
 *
 * @param installed   what is recorded as installed in this store.
 * @param spawnRoomId the numeric id of the spawn room, or {@code null} when the world has no playable geography.
 */
public record WorldInstallation(InstalledWorld installed, Long spawnRoomId)
{
}
