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
 * Fired the moment the engine's {@link WorldState} becomes {@code READY} — i.e. a world is present and
 * gameplay may proceed. It is the single "a world is now active" signal (ADR-0004): in 2a the trigger is
 * {@code BOOT} (world content detected at startup); in 2b+ the {@code ContentLoader} fires the same event as
 * the final <i>activate</i> step of stage→commit→activate.
 *
 * <p>This is a <b>Tier-P lifecycle announcement</b>: the platform owns and fires it, and world-layer
 * observers react to it (the dependency arrow points inward — observers depend on this event, never the
 * reverse). It lets world invariants that must hold whenever a world is loaded — e.g. every character/guild
 * having its canonical Chronicle page, or seeded players sitting in the spawn room — be reconciled at
 * activation without the lifecycle service knowing anything about them.
 *
 * <p><b>The event carries the resolved {@code spawnRoomId}</b> (2c.2). It is always meaningful: the event
 * fires only when {@code WorldState} reaches {@code READY}, which is now install-authoritative — it requires
 * the loader to have resolved a spawn room. Carrying it lets an observer act on the spawn <i>without</i>
 * calling back into the still-initializing {@code @Singleton} {@link WorldStateService} (a synchronous EJB
 * loopback during Singleton startup deadlocks), keeping observers self-contained.
 *
 * @param trigger     why the world became ready ({@code "BOOT"} at startup; {@code "ACTIVATION"} from a later
 *                    re-activation).
 * @param spawnRoomId the room new characters spawn in, resolved by the loader from the world manifest.
 */
public record WorldBecameReady(String trigger, long spawnRoomId)
{
}
