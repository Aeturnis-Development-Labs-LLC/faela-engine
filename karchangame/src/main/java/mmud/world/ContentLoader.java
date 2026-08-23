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

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import mmud.commands.CommandFactory;
import mmud.services.EmoteVocabularyService;

/**
 * Installs a located world into this persistence store (ADR-0004 §3): validate → identity/version check →
 * stage → commit → activate → resolve spawn. 2b loaded the <b>emote vocabulary</b>; 2c.2 added
 * <b>geography</b> (areas + rooms + exits) and the manifest spawn room; 2c.3 adds <b>characters</b> (NPCs),
 * <b>items</b> and minimal command-bound <b>Behaviors</b> — the content the conformance world (Inv. 8c) needs;
 * 2c.4 adds <b>boards</b> and wiki <b>pages</b> (both seed-if-absent: initial conditions, not continuing authority).
 *
 * <p>Ordering matters and mirrors Phase 1: staging is pure (no DB writes) and validates the <i>whole</i>
 * package before any decision is taken; the DB portion commits through {@link WorldContentCommitter} (one
 * transaction for every content type plus the bookkeeping row), and only <b>after commit</b> does
 * {@link #activate()} publish the runtime snapshots and the spawn resolve read the committed rows — so the
 * runtime is never derived from uncommitted content.
 *
 * <p><b>Install-vs-authoring safety.</b> The install is identity-preserving upsert, so the loader installs
 * content only when the store is empty or the manifest carries a <i>newer</i> baseline version
 * ({@link ContentVersion}: canonical numeric triplets, compared by tuple). When the recorded baseline equals
 * the manifest's, the store is left untouched (deputy authoring since the install is preserved) and only the
 * runtime is re-activated from the durable rows. The package is still fully staged on that path: a broken
 * package is refused loud rather than silently tolerated because it happens to be installed already. An
 * <b>older</b> package is refused before staging — never a silent rollback over newer content.
 *
 * <p><b>Inventory is a closed set.</b> A manifest declaring a content type this engine does not know is
 * refused (ADR-0004 Inv. 6): silently ignoring it would boot a world missing content its author declared.
 */
@ApplicationScoped
public class ContentLoader
{
  private static final Logger LOGGER = Logger.getLogger(ContentLoader.class.getName());

  /** The world contract this engine implements (ADR-0004 §2). */
  static final int SUPPORTED_WORLD_CONTRACT_VERSION = 1;

  /** The Behavior ABIs this engine can run (ADR-0001 v2). A world requiring anything else is refused. */
  static final Set<Integer> SUPPORTED_BEHAVIOR_API_VERSIONS = Set.of(2);

  /** Inventory token declaring a world carries a room graph; when present, {@code spawnRoom} is required. */
  static final String GEOGRAPHY_INVENTORY = "geography";
  static final String VOCABULARY_INVENTORY = "vocabulary";
  static final String CHARACTERS_INVENTORY = "characters";
  static final String ITEMS_INVENTORY = "items";
  static final String BEHAVIORS_INVENTORY = "behaviors";
  static final String BOARDS_INVENTORY = "boards";
  static final String PAGES_INVENTORY = "pages";

  /** Every content type this engine can install. A manifest naming anything else is refused. */
  static final Set<String> KNOWN_INVENTORY = Set.of(GEOGRAPHY_INVENTORY, VOCABULARY_INVENTORY,
    CHARACTERS_INVENTORY, ITEMS_INVENTORY, BEHAVIORS_INVENTORY, BOARDS_INVENTORY, PAGES_INVENTORY);

  @Inject
  InstalledWorldStore installedWorldStore;

  @Inject
  WorldContentCommitter committer;

  @Inject
  EmoteVocabularyService emoteVocabularyService;

  // Stagers are package-private so a test can inject stubs (skip real file I/O).
  VocabularyStager stager = new VocabularyStager();
  GeographyStager geographyStager = new GeographyStager();
  CharacterStager characterStager = new CharacterStager();
  ItemStager itemStager = new ItemStager();
  BehaviorStager behaviorStager = new BehaviorStager();
  BoardStager boardStager = new BoardStager();
  PageStager pageStager = new PageStager();

  /**
   * Run the full load contract for the located world. Returns a {@link WorldInstallation}: the bookkeeping
   * record plus the resolved spawn-room id (non-null iff the world is playable — see {@link WorldInstallation}).
   * Throws {@link WorldLoadException} if the world is incompatible, collides with the store's identity, or has
   * invalid content — leaving persistence untouched when the failure is at validate/identity/stage.
   */
  public WorldInstallation install(LocatedWorld located)
  {
    WorldManifest manifest = located.manifest();
    validateCompatibility(manifest);
    // The manifest's contentVersion must be canonical (ADR-0004 §2) — refused here, before staging, like any
    // other compatibility defect.
    ContentVersion manifestVersion = ContentVersion.parse(manifest.contentVersion(), "the manifest");
    Set<String> inventory = validateInventory(manifest);

    Optional<InstalledWorld> existing = installedWorldStore.current();
    if (existing.isPresent() && !existing.get().worldId().equals(manifest.worldId()))
    {
      throw new WorldLoadException("This store is bound to world '" + existing.get().worldId()
        + "'; refusing to load a different world '" + manifest.worldId()
        + "' (ADR-0004 Inv. 7). An explicit reset is required to rebind.");
    }

    // Version order (ADR-0004 §2; M11 §6.3): compare the manifest against the installed baseline NUMERICALLY.
    // Older → refused before staging, writes or activation — a mounted package may never roll a store back over
    // newer content (the backup/restore axis). Malformed durable state fails closed rather than being guessed at.
    int versus = 0;
    if (existing.isPresent())
    {
      ContentVersion installedVersion = ContentVersion.parse(existing.get().baseContentVersion(),
        "the installed baseline of world '" + existing.get().worldId() + "'");
      versus = manifestVersion.compareTo(installedVersion);
      if (versus < 0)
      {
        throw new WorldLoadException("World '" + manifest.worldId() + "' package is baseline " + manifestVersion
          + ", but this store already has the newer baseline " + installedVersion + " installed; refusing the "
          + "downgrade (a restore must mount the package version it was taken with).");
      }
    }

    // Stage the whole package (pure, no DB writes) AFTER the identity and version checks (ADR-0004 §3 order): a
    // store bound to another world, or a downgrade, is refused outright, without first parsing the package.
    // Staging validates every content type and every cross-reference before anything is committed or skipped —
    // on the equal-baseline path too, so a broken package is never hidden by the skip.
    StagedWorld staged = stage(located, manifest, inventory);
    boolean hasGeography = staged.geography() != null;

    boolean baselineAlreadyInstalled = existing.isPresent() && versus == 0;

    if (baselineAlreadyInstalled)
    {
      // The baseline is already installed; do NOT replace content (that would clobber authored divergence).
      // Still ACTIVATE: publish the runtime snapshots from the durable rows, so the skip path is
      // self-sufficient rather than depending on @Startup ordering.
      LOGGER.log(Level.INFO, "World ''{0}'' baseline {1} already installed; keeping authored state.",
        new Object[]{manifest.worldId(), manifest.contentVersion()});
      activate();
      return new WorldInstallation(existing.get(), resolveSpawn(manifest, hasGeography));
    }

    // Empty store or a NEWER baseline version: commit (own transaction) → activate.
    committer.commit(staged, manifest.worldId(), manifest.contentVersion());
    activate();
    LOGGER.log(Level.INFO,
      "Installed world ''{0}'' baseline {1}: {2} emotions, {3} adverbs, {4} rooms, {5} characters, {6} items, "
        + "{7} behaviors, {8} boards, {9} pages.",
      new Object[]{manifest.worldId(), manifest.contentVersion(),
        staged.vocabulary() == null ? 0 : staged.vocabulary().emotions().size(),
        staged.vocabulary() == null ? 0 : staged.vocabulary().adverbs().size(),
        hasGeography ? staged.geography().rooms().size() : 0,
        staged.characters().size(), staged.items().size(), staged.behaviors().size(), staged.boards().size(),
        staged.pages().size()});
    // Construct the record from what was just installed (a read-back here would hit the REPEATABLE-READ
    // pre-commit snapshot); a fresh install has no divergence yet.
    return new WorldInstallation(new InstalledWorld(manifest.worldId(), manifest.contentVersion(), 0, false),
      resolveSpawn(manifest, hasGeography));
  }

  /** Stage every declared content type; geography first, because the others reference rooms by slug. */
  private StagedWorld stage(LocatedWorld located, WorldManifest manifest, Set<String> inventory)
  {
    StagedGeography geography = null;
    Set<String> roomKeys = Set.of();
    if (inventory.contains(GEOGRAPHY_INVENTORY))
    {
      if (manifest.spawnRoom() == null || manifest.spawnRoom().isBlank())
      {
        throw new WorldLoadException("World '" + manifest.worldId() + "' declares '" + GEOGRAPHY_INVENTORY
          + "' inventory but no spawnRoom.");
      }
      geography = geographyStager.stage(located.root());
      roomKeys = geography.rooms().stream().map(StagedRoom::key).collect(Collectors.toSet());
      if (!roomKeys.contains(manifest.spawnRoom()))
      {
        throw new WorldLoadException("World '" + manifest.worldId() + "' declares spawnRoom '"
          + manifest.spawnRoom() + "', which is not among its rooms.");
      }
    }
    List<StagedCharacter> characters = List.of();
    if (inventory.contains(CHARACTERS_INVENTORY))
    {
      requireGeography(manifest, CHARACTERS_INVENTORY, geography);
      characters = characterStager.stage(located.root(), roomKeys);
    }
    List<StagedItem> items = List.of();
    if (inventory.contains(ITEMS_INVENTORY))
    {
      requireGeography(manifest, ITEMS_INVENTORY, geography);
      items = itemStager.stage(located.root(), roomKeys);
    }
    List<StagedBehavior> behaviors = List.of();
    if (inventory.contains(BEHAVIORS_INVENTORY))
    {
      behaviors = behaviorStager.stage(located.root(), roomKeys, manifest.requires().behaviorApiVersions());
    }
    List<StagedBoard> boards = List.of();
    if (inventory.contains(BOARDS_INVENTORY))
    {
      requireGeography(manifest, BOARDS_INVENTORY, geography);
      boards = boardStager.stage(located.root(), roomKeys);
    }
    List<StagedPage> pages = List.of();
    if (inventory.contains(PAGES_INVENTORY))
    {
      pages = pageStager.stage(located.root());
    }
    // Inventory means what it says: a package that does not declare vocabulary does not manage it — nothing is
    // staged or committed for it, and whatever vocabulary the store holds is left untouched.
    StagedVocabulary vocabulary = inventory.contains(VOCABULARY_INVENTORY) ? stager.stage(located.root()) : null;
    return new StagedWorld(vocabulary, geography, characters, items, behaviors, boards, pages);
  }

  private static void requireGeography(WorldManifest manifest, String type, StagedGeography geography)
  {
    if (geography == null)
    {
      throw new WorldLoadException("World '" + manifest.worldId() + "' declares '" + type + "' inventory, which "
        + "places content in rooms, but no '" + GEOGRAPHY_INVENTORY + "'.");
    }
  }

  /**
   * Resolve the manifest's spawn slug to a committed room id, or {@code null} when the world ships no geography.
   * Runs uniformly on the fresh-install and skip paths, in its own transaction (see
   * {@link WorldContentCommitter#resolveSpawnRoomId}), so it never reads a pre-commit snapshot.
   */
  private Long resolveSpawn(WorldManifest manifest, boolean hasGeography)
  {
    return hasGeography ? committer.resolveSpawnRoomId(manifest.spawnRoom()) : null;
  }

  /**
   * Publish the runtime snapshots from the committed rows — the ADR-0004 §3 activate step. The emote
   * vocabulary reloads in its own transaction ({@code reloadInNewTransaction}) so it sees the just-committed
   * content regardless of any ambient REPEATABLE-READ snapshot. The user-command registry
   * ({@link CommandFactory}) is a lazily-filled static cache: clearing it makes the next command re-read the
   * committed {@code mm_commands} rows, so loaded Behaviors dispatch without a redeploy.
   */
  private void activate()
  {
    emoteVocabularyService.reloadInNewTransaction();
    CommandFactory.clearUserCommandStructure();
  }

  private static Set<String> validateInventory(WorldManifest manifest)
  {
    List<String> declared = manifest.inventory() == null ? List.of() : manifest.inventory();
    for (String type : declared)
    {
      if (!KNOWN_INVENTORY.contains(type))
      {
        throw new WorldLoadException("World '" + manifest.worldId() + "' declares inventory '" + type
          + "', which this engine cannot install (known: " + KNOWN_INVENTORY + ").");
      }
    }
    return Set.copyOf(declared);
  }

  private static void validateCompatibility(WorldManifest manifest)
  {
    WorldManifest.Requires requires = manifest.requires();
    if (requires.worldContractVersion() != SUPPORTED_WORLD_CONTRACT_VERSION)
    {
      throw new WorldLoadException("World '" + manifest.worldId() + "' requires worldContractVersion "
        + requires.worldContractVersion() + "; this engine implements " + SUPPORTED_WORLD_CONTRACT_VERSION + ".");
    }
    List<Integer> behaviorApis = requires.behaviorApiVersions();
    if (behaviorApis != null)
    {
      for (Integer api : behaviorApis)
      {
        if (!SUPPORTED_BEHAVIOR_API_VERSIONS.contains(api))
        {
          throw new WorldLoadException("World '" + manifest.worldId() + "' requires Behavior apiVersion "
            + api + "; this engine supports " + SUPPORTED_BEHAVIOR_API_VERSIONS + ".");
        }
      }
    }
    if (requires.rulePacks() != null && !requires.rulePacks().isEmpty())
    {
      throw new WorldLoadException("World '" + manifest.worldId() + "' requires rule-packs "
        + requires.rulePacks().keySet() + "; this engine registers none yet.");
    }
  }
}
