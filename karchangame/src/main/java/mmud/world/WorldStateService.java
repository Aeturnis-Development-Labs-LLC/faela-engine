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
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.annotation.PostConstruct;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;

/**
 * Holds the engine's two independent lifecycle states (ADR-0004 §4): {@link EngineState} and
 * {@link WorldState}. It is the single authority the gameplay gate and the world-status endpoint read.
 *
 * <p><b>Readiness is install-authoritative (2c.2).</b> At boot the service asks the {@link WorldProvider} to
 * locate a world; if one is present it drives it through the {@link ContentLoader} (stage → commit → activate)
 * and reports {@code WorldState.READY} <b>iff</b> the loader resolved a spawn room — i.e. the world carries
 * geography and is materially playable. A world that installs other content (e.g. vocabulary) but no geography
 * yields no spawn and stays {@code NOT_LOADED}. No provider (the public engine's world-empty default) is a
 * truthful {@code NOT_LOADED} with a healthy engine (Invariant 8b). A configured-but-broken world (bad
 * manifest, incompatible requires, identity collision, invalid content, or a spawn that resolves to no room)
 * is {@code LOAD_FAILED}: gameplay is gated, the engine stays healthy (refuse-not-degrade, Inv. 6).
 *
 * <p>This replaced the 2a/2b room-count heuristic ("rooms outside the reserved engine area"): readiness now
 * means "the loader installed and activated a playable world", not "some rows happen to exist". The engine
 * bootstrap floor (db/bootstrap: the operator's reserved {@code (engine)} holding room) is simply never a
 * world and no longer needs a sentinel to be excluded from a count.
 */
@Singleton
@Startup
public class WorldStateService
{
  private static final Logger LOGGER = Logger.getLogger(WorldStateService.class.getName());

  @Inject
  WorldProvider worldProvider; // package-private for the boot-logic test

  @Inject
  Event<WorldBecameReady> worldBecameReady; // package-private for the boot-logic test

  @Inject
  ContentLoader contentLoader; // package-private for the boot-logic test

  private volatile EngineState engineState = EngineState.STARTING;
  private volatile WorldState worldState = WorldState.NOT_LOADED;
  private volatile InstalledWorld installedWorld; // null unless a world is installed
  private volatile Long spawnRoomId; // the resolved spawn room id; null unless a playable world is READY

  @PostConstruct
  void init()
  {
    try
    {
      Optional<LocatedWorld> located;
      try
      {
        located = worldProvider.locate();
        if (located.isPresent())
        {
          worldState = WorldState.LOADING; // exclusive maintenance; nobody is connected at boot
          WorldInstallation installation = contentLoader.install(located.get());
          installedWorld = installation.installed();
          spawnRoomId = installation.spawnRoomId();
        }
      }
      catch (WorldLoadException e)
      {
        // Deliberate refuse-not-degrade (ADR-0004 Inv. 6): a configured-but-broken world (bad manifest,
        // incompatible requires, identity collision, invalid content, or a spawn that names no room) is
        // REFUSED, not half-loaded — so gameplay is gated off while the engine stays healthy.
        worldState = WorldState.LOAD_FAILED;
        engineState = EngineState.READY;
        LOGGER.log(Level.SEVERE, "World load failed; engine READY, world LOAD_FAILED (gameplay gated).", e);
        return;
      }

      // Install-authoritative readiness: a resolved spawn room means the loader owns a playable world.
      boolean ready = spawnRoomId != null;
      worldState = ready ? WorldState.READY : WorldState.NOT_LOADED;
      engineState = EngineState.READY;
      LOGGER.log(Level.INFO, "Engine READY, world {0}.", worldState);
      // A world just became READY: announce it so world-layer observers reconcile (canonical Chronicle pages)
      // and relocate seeded players to the spawn room. Isolated in its own try/catch — the engine is already
      // READY, and a world-ready observer must never fail engine boot.
      if (ready)
      {
        try
        {
          worldBecameReady.fire(new WorldBecameReady("BOOT", spawnRoomId));
        }
        catch (RuntimeException e)
        {
          LOGGER.log(Level.SEVERE, "World-ready reconciliation failed; engine stays READY.", e);
        }
      }
    }
    catch (RuntimeException e)
    {
      engineState = EngineState.FAILED;
      LOGGER.log(Level.SEVERE, "Engine failed to determine world state at startup.", e);
      throw e;
    }
  }

  public EngineState engineState()
  {
    return engineState;
  }

  public WorldState worldState()
  {
    return worldState;
  }

  /** Gameplay is available only with a world loaded (ADR-0004 §3/§4, Invariant 8b). */
  public boolean isWorldReady()
  {
    return worldState == WorldState.READY;
  }

  public Optional<InstalledWorld> installedWorld()
  {
    return Optional.ofNullable(installedWorld);
  }

  /**
   * The room new characters spawn in — world policy resolved by the loader from the manifest's spawn slug
   * (2c.2), replacing the compiled {@code Room.STARTERS_ROOM}. Only meaningful when the world is READY; callers
   * on the gameplay path gate on {@link #isWorldReady()} first.
   *
   * @return the spawn room id.
   * @throws IllegalStateException if no world is READY (no spawn resolved) — a caller reached this without the
   *                               world-ready gate.
   */
  public long spawnRoomId()
  {
    Long id = spawnRoomId;
    if (id == null)
    {
      throw new IllegalStateException("No spawn room: the world is not READY.");
    }
    return id;
  }
}
