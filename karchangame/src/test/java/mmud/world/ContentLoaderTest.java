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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import mmud.services.EmoteVocabularyService;

import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

/**
 * ADR-0004 §3 / Inv. 6+7: the loader's decision logic — refuse incompatible worlds, bind one worldId per
 * store, and (the data-loss guard) SKIP the wholesale content replace when the recorded baseline already
 * matches the manifest, so a re-boot never clobbers deputy-authored divergence. 2c.2 adds geography: a world
 * that declares it stages + commits a room graph and resolves its spawn slug to a room id (non-null spawn ⇒
 * playable), and a spawn that names no room is refused.
 */
public class ContentLoaderTest
{
  private ContentLoader loader;
  private InstalledWorldStore store;
  private WorldContentCommitter committer;
  private EmoteVocabularyService emotes;

  private static final StagedVocabulary STAGED = new StagedVocabulary(
    List.of(new StagedVocabulary.Emotion("smile", "smile", "smiles", false)), List.of("happily"));

  private static final StagedGeography GEO = new StagedGeography(
    List.of(new StagedArea("Karchan", "Faela", "The dev world.", null)),
    List.of(new StagedRoom("nexus", "The Nexus", "Grey.", "Karchan", Map.of(), null)));

  private static WorldManifest manifest(String worldId, String version)
  {
    return new WorldManifest(worldId, version,
      new WorldManifest.Requires(1, List.of(), Map.of()), List.of("vocabulary"), null);
  }

  private static WorldManifest geoManifest(String worldId, String version, String spawn)
  {
    return new WorldManifest(worldId, version,
      new WorldManifest.Requires(1, List.of(), Map.of()), List.of("geography", "vocabulary"), spawn);
  }

  private static LocatedWorld located(String worldId, String version)
  {
    return new LocatedWorld(manifest(worldId, version), Path.of("unused-because-stager-is-stubbed"));
  }

  private static LocatedWorld locatedGeo(String worldId, String version, String spawn)
  {
    return new LocatedWorld(geoManifest(worldId, version, spawn), Path.of("unused-because-stager-is-stubbed"));
  }

  @BeforeMethod
  public void setUp()
  {
    loader = new ContentLoader();
    store = mock(InstalledWorldStore.class);
    committer = mock(WorldContentCommitter.class);
    emotes = mock(EmoteVocabularyService.class);
    loader.installedWorldStore = store;
    loader.committer = committer;
    loader.emoteVocabularyService = emotes;
    loader.stager = new VocabularyStager() // stub: skip real file I/O
    {
      @Override
      public StagedVocabulary stage(Path worldRoot)
      {
        return STAGED;
      }
    };
    loader.geographyStager = new GeographyStager() // stub: skip real file I/O
    {
      @Override
      public StagedGeography stage(Path worldRoot)
      {
        return GEO;
      }
    };
  }

  @Test
  public void anEmptyStoreInstallsTheBaseline()
  {
    when(store.current()).thenReturn(Optional.empty());

    WorldInstallation result = loader.install(located("faela-dev", "1.0.0"));

    verify(committer).commit(argThat(w -> w.vocabulary() == STAGED && w.geography() == null), eq("faela-dev"),
      eq("1.0.0")); // no geography inventory
    verify(emotes).reloadInNewTransaction(); // activate
    assertThat(result.installed().worldId()).isEqualTo("faela-dev");
    assertThat(result.installed().baseContentVersion()).isEqualTo("1.0.0");
    assertThat(result.installed().dirty()).isFalse();
    assertThat(result.spawnRoomId()).isNull(); // vocabulary-only world is not playable
  }

  @Test
  public void aRebootAtTheSameBaselineSkipsTheReplace()
  {
    // The flomp-clobber guard: baseline already installed -> do NOT replace content (would delete authored
    // emotes). The runtime snapshot is already published by EmoteVocabularyService's own startup load.
    when(store.current()).thenReturn(Optional.of(new InstalledWorld("faela-dev", "1.0.0", 3, true)));

    WorldInstallation result = loader.install(located("faela-dev", "1.0.0"));

    verify(committer, never()).commit(any(), anyString(), anyString());
    verify(emotes).reloadInNewTransaction(); // still activates (self-sufficient, not @Startup-order-dependent)
    assertThat(result.installed().dirty()).isTrue(); // authored divergence preserved
  }

  @Test
  public void aNewBaselineVersionReinstalls()
  {
    when(store.current()).thenReturn(Optional.of(new InstalledWorld("faela-dev", "1.0.0", 0, false)));

    loader.install(located("faela-dev", "2.0.0"));

    verify(committer).commit(argThat(w -> w.vocabulary() == STAGED && w.geography() == null), eq("faela-dev"),
      eq("2.0.0"));
  }

  @Test
  public void aWorldWithGeographyStagesCommitsAndResolvesSpawn()
  {
    when(store.current()).thenReturn(Optional.empty());
    when(committer.resolveSpawnRoomId("nexus")).thenReturn(7L);

    WorldInstallation result = loader.install(locatedGeo("faela-dev", "1.1.0", "nexus"));

    verify(committer).commit(argThat(w -> w.vocabulary() == STAGED && w.geography() == GEO), eq("faela-dev"),
      eq("1.1.0")); // geography committed alongside vocabulary
    assertThat(result.spawnRoomId()).isEqualTo(7L); // resolved -> playable
  }

  @Test
  public void aRebootWithGeographyStillResolvesSpawnOnTheSkipPath()
  {
    // Skip path (same baseline) must STILL resolve the spawn from the durable rows, uniformly with install.
    when(store.current()).thenReturn(Optional.of(new InstalledWorld("faela-dev", "1.1.0", 0, false)));
    when(committer.resolveSpawnRoomId("nexus")).thenReturn(1L);

    WorldInstallation result = loader.install(locatedGeo("faela-dev", "1.1.0", "nexus"));

    verify(committer, never()).commit(any(), anyString(), anyString());
    assertThat(result.spawnRoomId()).isEqualTo(1L);
  }

  @Test
  public void aSpawnRoomNotAmongTheRoomsIsRefused()
  {
    when(store.current()).thenReturn(Optional.empty());

    assertThatThrownBy(() -> loader.install(locatedGeo("faela-dev", "1.1.0", "atlantis")))
      .isInstanceOf(WorldLoadException.class)
      .hasMessageContaining("spawnRoom 'atlantis'");
    verify(committer, never()).commit(any(), anyString(), anyString());
  }

  @Test
  public void geographyInventoryWithoutASpawnRoomIsRefused()
  {
    when(store.current()).thenReturn(Optional.empty());

    assertThatThrownBy(() -> loader.install(locatedGeo("faela-dev", "1.1.0", null)))
      .isInstanceOf(WorldLoadException.class)
      .hasMessageContaining("no spawnRoom");
    verify(committer, never()).commit(any(), anyString(), anyString());
  }

  @Test
  public void aDifferentWorldIdIntoABoundStoreIsRefused()
  {
    when(store.current()).thenReturn(Optional.of(new InstalledWorld("faela-dev", "1.0.0", 0, false)));

    assertThatThrownBy(() -> loader.install(located("someone-elses-world", "1.0.0")))
      .isInstanceOf(WorldLoadException.class)
      .hasMessageContaining("bound to world 'faela-dev'");
    verify(committer, never()).commit(any(), anyString(), anyString());
  }

  @Test
  public void identityRefusalPrecedesStaging()
  {
    // ADR-0004 Â§3 order: compatibility â identity â stage. A store bound to another world is refused before the
    // foreign world's room graph is even parsed â staging is pure, so this is about not doing pointless work
    // and reporting the real reason (the binding), not a content error in somebody else's world.
    when(store.current()).thenReturn(Optional.of(new InstalledWorld("faela-dev", "1.0.0", 0, false)));
    loader.geographyStager = new GeographyStager()
    {
      @Override
      public StagedGeography stage(Path worldRoot)
      {
        throw new AssertionError("geography must not be staged for a world the store refuses on identity");
      }
    };

    assertThatThrownBy(() -> loader.install(locatedGeo("someone-elses-world", "1.0.0", "nexus")))
      .isInstanceOf(WorldLoadException.class)
      .hasMessageContaining("bound to world 'faela-dev'");
    verify(committer, never()).commit(any(), anyString(), anyString());
  }

  @Test
  public void anIncompatibleWorldContractVersionIsRefused()
  {
    WorldManifest incompatible = new WorldManifest("faela-dev", "1.0.0",
      new WorldManifest.Requires(999, List.of(), Map.of()), List.of("vocabulary"), null);

    assertThatThrownBy(() -> loader.install(new LocatedWorld(incompatible, Path.of("x"))))
      .isInstanceOf(WorldLoadException.class)
      .hasMessageContaining("worldContractVersion");
    verify(committer, never()).commit(any(), anyString(), anyString());
  }

  @Test
  public void anUnsupportedBehaviorApiIsRefused()
  {
    WorldManifest needsApi9 = new WorldManifest("faela-dev", "1.0.0",
      new WorldManifest.Requires(1, List.of(9), Map.of()), List.of("behaviors"), null);

    assertThatThrownBy(() -> loader.install(new LocatedWorld(needsApi9, Path.of("x"))))
      .isInstanceOf(WorldLoadException.class)
      .hasMessageContaining("Behavior apiVersion");
  }

  @Test
  public void anUnknownInventoryTypeIsRefused()
  {
    when(store.current()).thenReturn(Optional.empty());
    WorldManifest manifest = new WorldManifest("faela-dev", "1.0.0",
      new WorldManifest.Requires(1, List.of(), Map.of()), List.of("vocabulary", "weather"), null);

    assertThatThrownBy(() -> loader.install(new LocatedWorld(manifest, Path.of("unused"))))
      .isInstanceOf(WorldLoadException.class)
      .hasMessageContaining("inventory 'weather'");
    verify(committer, never()).commit(any(), anyString(), anyString());
  }

  @Test
  public void roomBoundContentWithoutGeographyIsRefused()
  {
    when(store.current()).thenReturn(Optional.empty());
    WorldManifest manifest = new WorldManifest("faela-dev", "1.0.0",
      new WorldManifest.Requires(1, List.of(), Map.of()), List.of("vocabulary", "characters"), null);

    assertThatThrownBy(() -> loader.install(new LocatedWorld(manifest, Path.of("unused"))))
      .isInstanceOf(WorldLoadException.class)
      .hasMessageContaining("'characters' inventory")
      .hasMessageContaining("no 'geography'");
    verify(committer, never()).commit(any(), anyString(), anyString());
  }

  @Test
  public void aFullPackageCommitsEveryContentTypeTogether()
  {
    when(store.current()).thenReturn(Optional.empty());
    when(committer.resolveSpawnRoomId("nexus")).thenReturn(1L);
    StagedCharacter npc = new StagedCharacter("Custodian", 2, "nexus", null, "human", "other", null, null);
    StagedItem item = new StagedItem("brass-key", "key", "brass", "a key", "d", "nexus", true, true, 1);
    StagedBehavior behavior = new StagedBehavior("pull-lever", 2, "function execute(ctx) {}",
      List.of(new StagedBehavior.Command("pull lever", null)));
    loader.characterStager = new CharacterStager()
    {
      @Override
      public List<StagedCharacter> stage(Path worldRoot, java.util.Set<String> roomKeys)
      {
        assertThat(roomKeys).containsExactly("nexus"); // stagers see the staged geography's slugs
        return List.of(npc);
      }
    };
    loader.itemStager = new ItemStager()
    {
      @Override
      public List<StagedItem> stage(Path worldRoot, java.util.Set<String> roomKeys)
      {
        return List.of(item);
      }
    };
    loader.behaviorStager = new BehaviorStager()
    {
      @Override
      public List<StagedBehavior> stage(Path worldRoot, java.util.Set<String> roomKeys,
                                        java.util.Collection<Integer> declaredApiVersions)
      {
        assertThat(declaredApiVersions).containsExactly(2); // the manifest's requires flow to the stager
        return List.of(behavior);
      }
    };
    WorldManifest manifest = new WorldManifest("faela-dev", "1.2.0",
      new WorldManifest.Requires(1, List.of(2), Map.of()),
      List.of("geography", "vocabulary", "characters", "items", "behaviors"), "nexus");

    WorldInstallation result = loader.install(new LocatedWorld(manifest, Path.of("unused")));

    verify(committer).commit(argThat(w -> w.vocabulary() == STAGED && w.geography() == GEO
      && w.characters().equals(List.of(npc)) && w.items().equals(List.of(item))
      && w.behaviors().equals(List.of(behavior))), eq("faela-dev"), eq("1.2.0"));
    assertThat(result.spawnRoomId()).isEqualTo(1L);
  }

  @Test
  public void aPackageWithoutVocabularyInventoryDoesNotTouchVocabulary()
  {
    // Inventory symmetry (2c.3 review): no "vocabulary" token -> nothing staged or committed for it.
    when(store.current()).thenReturn(Optional.empty());
    when(committer.resolveSpawnRoomId("nexus")).thenReturn(1L);
    loader.stager = new VocabularyStager()
    {
      @Override
      public StagedVocabulary stage(Path worldRoot)
      {
        throw new AssertionError("vocabulary must not be staged for a package that does not declare it");
      }
    };
    WorldManifest manifest = new WorldManifest("faela-dev", "1.3.0",
      new WorldManifest.Requires(1, List.of(), Map.of()), List.of("geography"), "nexus");

    loader.install(new LocatedWorld(manifest, Path.of("unused")));

    verify(committer).commit(argThat(w -> w.vocabulary() == null && w.geography() == GEO), eq("faela-dev"),
      eq("1.3.0"));
  }

  private void stagersMustNotRun()
  {
    loader.stager = new VocabularyStager()
    {
      @Override
      public StagedVocabulary stage(Path worldRoot)
      {
        throw new AssertionError("nothing may be staged for a package refused on version");
      }
    };
    loader.geographyStager = new GeographyStager()
    {
      @Override
      public StagedGeography stage(Path worldRoot)
      {
        throw new AssertionError("nothing may be staged for a package refused on version");
      }
    };
  }

  @Test
  public void anOlderBaselineIsRefusedBeforeStagingOrWrites()
  {
    // M11 §6.3 / ADR-0004 §2: a mounted package older than the installed baseline is a downgrade -> LOAD_FAILED,
    // with no stager, committer or activation side effects (a restore must mount the version it was taken with).
    when(store.current()).thenReturn(Optional.of(new InstalledWorld("faela-dev", "1.2.0", 0, false)));
    stagersMustNotRun();

    assertThatThrownBy(() -> loader.install(locatedGeo("faela-dev", "1.1.0", "nexus")))
      .isInstanceOf(WorldLoadException.class)
      .hasMessageContaining("baseline 1.1.0")
      .hasMessageContaining("newer baseline 1.2.0")
      .hasMessageContaining("refusing the downgrade");
    verify(committer, never()).commit(any(), anyString(), anyString());
    verify(emotes, never()).reloadInNewTransaction();
  }

  @Test
  public void versionsCompareNumericallyNotLexically()
  {
    // 1.10.0 is NEWER than 1.9.0 (lexically it would sort lower): it installs ...
    when(store.current()).thenReturn(Optional.of(new InstalledWorld("faela-dev", "1.9.0", 0, false)));
    when(committer.resolveSpawnRoomId("nexus")).thenReturn(1L);
    loader.install(locatedGeo("faela-dev", "1.10.0", "nexus"));
    verify(committer).commit(any(), eq("faela-dev"), eq("1.10.0"));

    // ... and 1.9.0 over an installed 1.10.0 is a refused downgrade.
    when(store.current()).thenReturn(Optional.of(new InstalledWorld("faela-dev", "1.10.0", 0, false)));
    assertThatThrownBy(() -> loader.install(locatedGeo("faela-dev", "1.9.0", "nexus")))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("refusing the downgrade");
  }

  @Test
  public void aNonCanonicalManifestVersionIsACompatibilityRefusal()
  {
    when(store.current()).thenReturn(Optional.empty());
    stagersMustNotRun();
    for (String bad : new String[]{"v1.2.0", "1.2.0-rc.1", "1.02.0", "1.2"})
    {
      assertThatThrownBy(() -> loader.install(located("faela-dev", bad)))
        .as(bad)
        .isInstanceOf(WorldLoadException.class)
        .hasMessageContaining("not a canonical");
    }
    verify(committer, never()).commit(any(), anyString(), anyString());
  }

  @Test
  public void aMalformedInstalledBaselineFailsClosed()
  {
    // Durable state the loader cannot order is not guessed at: refused, before staging.
    when(store.current()).thenReturn(Optional.of(new InstalledWorld("faela-dev", "garbage", 0, false)));
    stagersMustNotRun();
    assertThatThrownBy(() -> loader.install(located("faela-dev", "1.2.0")))
      .isInstanceOf(WorldLoadException.class)
      .hasMessageContaining("the installed baseline of world 'faela-dev'");
    verify(committer, never()).commit(any(), anyString(), anyString());
  }

  @Test
  public void anEqualBaselineStillStagesTheWholePackage()
  {
    // The skip path must never hide a broken package (2c.3): staging runs, and its refusal propagates.
    when(store.current()).thenReturn(Optional.of(new InstalledWorld("faela-dev", "1.2.0", 0, false)));
    loader.geographyStager = new GeographyStager()
    {
      @Override
      public StagedGeography stage(Path worldRoot)
      {
        throw new WorldLoadException("rooms.json is broken");
      }
    };
    assertThatThrownBy(() -> loader.install(locatedGeo("faela-dev", "1.2.0", "nexus")))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("rooms.json is broken");
    verify(committer, never()).commit(any(), anyString(), anyString());
  }
}
