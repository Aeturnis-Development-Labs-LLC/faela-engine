package mmud.world;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.testng.annotations.Test;

/**
 * ADR-0003/0004 Invariant 8c, the static half: the engine-owned conformance world ({@code conformance-world/}
 * at the repository root) locates and stages through the real provider and stagers, carries exactly the
 * declared minimum (2 rooms / 1 bidirectional exit / 1 NPC / 1 item / 1 emote / 1 Behavior), and contains
 * <b>no Faela material</b> (Inv. 9). The dynamic half — boot it and play it — is {@code tools/conformance/
 * verify.sh} against {@code compose.conformance.yaml}. Together they keep the fixture from drifting without
 * a red build.
 */
public class ConformanceWorldTest
{
  /** Surefire runs with the module directory as the working directory. */
  private static final Path ROOT = Path.of("..", "conformance-world").toAbsolutePath().normalize();

  /** Names that would mean Faela's world leaked into the engine's test vector. */
  private static final List<String> FAELA_MATERIAL = List.of(
    "faela", "karchan", "hotblack", "marvin", "slartibartfast", "nexus", "karn");

  private static LocatedWorld locate()
  {
    FilesystemWorldProvider provider = new FilesystemWorldProvider();
    provider.worldPath = Optional.of(ROOT.toString());
    return provider.locate().orElseThrow();
  }

  @Test
  public void theManifestDeclaresEveryContentTypeAndTheSpawn()
  {
    WorldManifest manifest = locate().manifest();

    assertThat(manifest.worldId()).isEqualTo("conformance");
    // The 2c.3 minimum, pinned: boards and pages (2c.4) are deliberately NOT declared — the conformance world is
    // a test vector, not a showcase, and boards/pages never gate playability (2c.4 review).
    assertThat(manifest.inventory()).containsExactlyInAnyOrder("geography", "vocabulary", "characters", "items",
      "behaviors");
    assertThat(ContentLoader.KNOWN_INVENTORY).containsAll(manifest.inventory());
    assertThat(manifest.requires().behaviorApiVersions()).containsExactly(2);
    assertThat(manifest.spawnRoom()).isEqualTo("hall");
  }

  @Test
  public void itStagesToExactlyTheDeclaredMinimum()
  {
    LocatedWorld located = locate();
    Path root = located.root();

    StagedGeography geo = new GeographyStager().stage(root);
    Set<String> rooms = geo.rooms().stream().map(StagedRoom::key).collect(Collectors.toSet());
    assertThat(geo.areas()).hasSize(1);
    assertThat(rooms).containsExactlyInAnyOrder("hall", "annex");
    assertThat(exits(geo, "hall")).containsExactly(java.util.Map.entry("north", "annex"));
    assertThat(exits(geo, "annex")).containsExactly(java.util.Map.entry("south", "hall"));

    List<StagedCharacter> characters = new CharacterStager().stage(root, rooms);
    assertThat(characters).hasSize(1);
    assertThat(characters.get(0).room()).isEqualTo("annex");

    List<StagedItem> items = new ItemStager().stage(root, rooms);
    assertThat(items).hasSize(1);
    assertThat(items.get(0).room()).isEqualTo("hall");
    assertThat(items.get(0).getable()).isTrue();
    assertThat(items.get(0).dropable()).isTrue();

    StagedVocabulary vocabulary = new VocabularyStager().stage(root);
    assertThat(vocabulary.emotions()).hasSize(1);
    assertThat(vocabulary.emotions().get(0).name()).isEqualTo("wave");
    assertThat(vocabulary.adverbs()).hasSize(1);

    List<StagedBehavior> behaviors = new BehaviorStager().stage(root, rooms,
      located.manifest().requires().behaviorApiVersions());
    assertThat(behaviors).hasSize(1);
    assertThat(behaviors.get(0).apiVersion()).isEqualTo(2);
    assertThat(behaviors.get(0).commands()).extracting(StagedBehavior.Command::command).containsExactly("pull lever");
  }

  @Test
  public void itContainsNoFaelaMaterial() throws IOException
  {
    // Content files only: the README may legitimately say "no Faela material" in so many words.
    try (Stream<Path> files = Files.walk(ROOT))
    {
      List<Path> content = files.filter(Files::isRegularFile)
        .filter(p -> !p.getFileName().toString().equalsIgnoreCase("README.md"))
        .toList();
      assertThat(content).isNotEmpty();
      for (Path file : content)
      {
        String text = Files.readString(file, StandardCharsets.UTF_8).toLowerCase(Locale.ROOT);
        for (String word : FAELA_MATERIAL)
        {
          assertThat(text).as("%s must not mention '%s'", ROOT.relativize(file), word).doesNotContain(word);
        }
      }
    }
  }

  private static java.util.Map<String, String> exits(StagedGeography geo, String key)
  {
    return geo.rooms().stream().filter(r -> r.key().equals(key)).findFirst().orElseThrow().exits();
  }
}
