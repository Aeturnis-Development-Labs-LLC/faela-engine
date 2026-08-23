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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import jakarta.enterprise.event.Event;

import org.testng.annotations.Test;

/**
 * ADR-0004 2c.2: engine and world lifecycle are independent, and {@code WorldState} is now
 * <b>install-authoritative</b> — READY iff the {@link ContentLoader} installed a playable world (it resolved a
 * spawn room). A world that installs content but no geography (no spawn) stays NOT_LOADED; no world at all is a
 * truthful NOT_LOADED with a healthy engine (Invariant 8b); a broken world is LOAD_FAILED, engine still READY.
 */
public class WorldStateServiceTest
{
  private static final LocatedWorld A_WORLD = new LocatedWorld(
    new WorldManifest("faela-dev", "1.1.0", new WorldManifest.Requires(1, List.of(), Map.of()),
      List.of("geography", "vocabulary"), "nexus"),
    Path.of("unused"));

  @SuppressWarnings("unchecked")
  private static WorldStateService serviceWith(WorldProvider provider, ContentLoader loader)
  {
    WorldStateService service = new WorldStateService();
    service.worldProvider = provider;
    service.contentLoader = loader;
    service.worldBecameReady = mock(Event.class);
    return service;
  }

  @Test
  public void aPlayableWorldBootsReadyWithTheEngineHealthy()
  {
    ContentLoader loader = mock(ContentLoader.class);
    when(loader.install(any())).thenReturn(
      new WorldInstallation(new InstalledWorld("faela-dev", "1.1.0", 0, false), 5L));
    WorldStateService service = serviceWith(() -> Optional.of(A_WORLD), loader);

    service.init();

    assertThat(service.engineState()).isEqualTo(EngineState.READY);
    assertThat(service.worldState()).isEqualTo(WorldState.READY);
    assertThat(service.isWorldReady()).isTrue();
    assertThat(service.installedWorld()).isPresent();
    assertThat(service.spawnRoomId()).isEqualTo(5L); // spawn resolved -> gameplay path can spawn characters
    // Reaching READY announces it (carrying the resolved spawn) so world-ready observers (Chronicle pages,
    // player relocation) run without calling back into the still-initializing Singleton.
    verify(service.worldBecameReady).fire(new WorldBecameReady("BOOT", 5L));
  }

  @Test
  public void noWorldBootsNotLoadedButTheEngineIsStillReady()
  {
    // The world-empty profile: no provider -> truthful NOT_LOADED, engine healthy, gameplay unavailable (8b).
    ContentLoader loader = mock(ContentLoader.class);
    WorldStateService service = serviceWith(Optional::empty, loader);

    service.init();

    assertThat(service.engineState()).isEqualTo(EngineState.READY);
    assertThat(service.worldState()).isEqualTo(WorldState.NOT_LOADED);
    assertThat(service.isWorldReady()).isFalse();
    assertThat(service.installedWorld()).isEmpty();
    verify(loader, never()).install(any()); // no world located -> the loader is never engaged
    verify(service.worldBecameReady, never()).fire(any());
  }

  @Test
  public void aWorldWithoutGeographyStaysNotLoaded()
  {
    // The loader installed content (e.g. vocabulary) but resolved no spawn -> not a playable world.
    ContentLoader loader = mock(ContentLoader.class);
    when(loader.install(any())).thenReturn(
      new WorldInstallation(new InstalledWorld("faela-dev", "1.1.0", 0, false), null));
    WorldStateService service = serviceWith(() -> Optional.of(A_WORLD), loader);

    service.init();

    assertThat(service.engineState()).isEqualTo(EngineState.READY);
    assertThat(service.worldState()).isEqualTo(WorldState.NOT_LOADED);
    assertThat(service.installedWorld()).isPresent(); // content is recorded as installed...
    verify(service.worldBecameReady, never()).fire(any()); // ...but nothing became READY
  }

  @Test
  public void aBrokenWorldIsLoadFailedButTheEngineStaysReady()
  {
    // Refuse-not-degrade (Inv. 6): a WorldLoadException (bad manifest, invalid content, unresolved spawn) gates
    // gameplay off without failing the engine.
    ContentLoader loader = mock(ContentLoader.class);
    when(loader.install(any())).thenThrow(new WorldLoadException("spawnRoom 'nexus' resolves to no room"));
    WorldStateService service = serviceWith(() -> Optional.of(A_WORLD), loader);

    service.init();

    assertThat(service.engineState()).isEqualTo(EngineState.READY);
    assertThat(service.worldState()).isEqualTo(WorldState.LOAD_FAILED);
    assertThat(service.isWorldReady()).isFalse();
    verify(service.worldBecameReady, never()).fire(any());
  }
}
