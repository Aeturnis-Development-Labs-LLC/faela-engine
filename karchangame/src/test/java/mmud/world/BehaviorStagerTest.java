package mmud.world;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import org.testng.annotations.Test;

/**
 * ADR-0004 2c.3: Behavior staging applies the Studio's save gate (syntax + entry point, via
 * {@code BehaviorValidator}) plus the package-level checks — ABI declared by the manifest, v2 only,
 * compilable whole-line command regexes, room-scoped commands naming a staged room, no path escape.
 */
public class BehaviorStagerTest
{
  private final BehaviorStager stager = new BehaviorStager();
  private static final Set<String> ROOMS = Set.of("hall");
  private static final List<Integer> V2 = List.of(2);

  private static final String GOOD_SOURCE =
    "function execute(ctx) { return { title: 'A lever', body: ctx.actor.getName() + ' pulls it.' }; }";

  private static Path worldWith(String behaviorsJson, String sourceName, String source) throws Exception
  {
    Path root = Files.createTempDirectory("world-behavior-test");
    Path dir = Files.createDirectories(root.resolve("behaviors"));
    Files.writeString(dir.resolve("behaviors.json"), behaviorsJson);
    if (sourceName != null)
    {
      Files.writeString(dir.resolve(sourceName), source);
    }
    return root;
  }

  private static String index(String name, int api, String source, String commandsJson)
  {
    return "[{\"name\":\"" + name + "\",\"apiVersion\":" + api + ",\"source\":\"" + source + "\",\"commands\":"
      + commandsJson + "}]";
  }

  @Test
  public void aWellFormedBehaviorStages() throws Exception
  {
    Path root = worldWith(index("pull-lever", 2, "pull-lever.js", "[{\"command\":\"pull lever\"},"
      + "{\"command\":\"yank( the)? lever\",\"room\":\"hall\"}]"), "pull-lever.js", GOOD_SOURCE);

    List<StagedBehavior> behaviors = stager.stage(root, ROOMS, V2);

    assertThat(behaviors).hasSize(1);
    StagedBehavior b = behaviors.get(0);
    assertThat(b.name()).isEqualTo("pull-lever");
    assertThat(b.apiVersion()).isEqualTo(2);
    assertThat(b.source()).isEqualTo(GOOD_SOURCE);
    assertThat(b.commands()).hasSize(2);
    assertThat(b.commands().get(0).room()).isNull(); // global
    assertThat(b.commands().get(1).room()).isEqualTo("hall");
  }

  @Test
  public void anAbiTheManifestDoesNotDeclareIsRefused() throws Exception
  {
    Path root = worldWith(index("x", 2, "x.js", "[{\"command\":\"x\"}]"), "x.js", GOOD_SOURCE);
    assertThatThrownBy(() -> stager.stage(root, ROOMS, List.of()))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("does not declare in requires.behaviorApiVersions");
  }

  @Test
  public void aLegacyV1BehaviorIsRefusedFromAPackage() throws Exception
  {
    Path root = worldWith(index("x", 1, "x.js", "[{\"command\":\"x\"}]"), "x.js",
      "function command(person, command) { return null; }");
    assertThatThrownBy(() -> stager.stage(root, ROOMS, List.of(1, 2)))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("may only carry v2");
  }

  @Test
  public void invalidJavaScriptIsRefused() throws Exception
  {
    Path root = worldWith(index("x", 2, "x.js", "[{\"command\":\"x\"}]"), "x.js", "function execute(ctx) { return { ; }");
    assertThatThrownBy(() -> stager.stage(root, ROOMS, V2))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("not valid JavaScript");
  }

  @Test
  public void aSourceWithoutTheV2EntryPointIsRefused() throws Exception
  {
    Path root = worldWith(index("x", 2, "x.js", "[{\"command\":\"x\"}]"), "x.js", "function run(ctx) { return null; }");
    assertThatThrownBy(() -> stager.stage(root, ROOMS, V2))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("does not define execute(ctx)");
  }

  @Test
  public void anUnboundBehaviorIsRefused() throws Exception
  {
    Path root = worldWith(index("x", 2, "x.js", "[]"), "x.js", GOOD_SOURCE);
    assertThatThrownBy(() -> stager.stage(root, ROOMS, V2))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("declares no commands");
  }

  @Test
  public void aBrokenCommandRegexOrUnknownRoomIsRefused() throws Exception
  {
    Path regex = worldWith(index("x", 2, "x.js", "[{\"command\":\"pull (lever\"}]"), "x.js", GOOD_SOURCE);
    assertThatThrownBy(() -> stager.stage(regex, ROOMS, V2))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("not a valid regular expression");

    Path room = worldWith(index("x", 2, "x.js", "[{\"command\":\"x\",\"room\":\"attic\"}]"), "x.js", GOOD_SOURCE);
    assertThatThrownBy(() -> stager.stage(room, ROOMS, V2))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("unknown room 'attic'");
  }

  @Test
  public void aSourcePathEscapingTheBehaviorsDirectoryIsRefused() throws Exception
  {
    Path root = worldWith(index("x", 2, "../world.json", "[{\"command\":\"x\"}]"), null, null);
    assertThatThrownBy(() -> stager.stage(root, ROOMS, V2))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("escapes the behaviors directory");
  }

  @Test
  public void aMissingSourceFileIsRefused() throws Exception
  {
    Path root = worldWith(index("x", 2, "gone.js", "[{\"command\":\"x\"}]"), null, null);
    assertThatThrownBy(() -> stager.stage(root, ROOMS, V2))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("missing or unreadable");
  }
}
