package mmud.world;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import org.testng.annotations.Test;

/**
 * ADR-0004 2c.3: item staging is pure and validating — a slug identity, a single-word noun (the engine
 * matches the last typed word against it), word-only adjectives, and a placement room the geography declares.
 */
public class ItemStagerTest
{
  private final ItemStager stager = new ItemStager();
  private static final Set<String> ROOMS = Set.of("hall");

  private static Path worldWith(String itemsJson) throws Exception
  {
    Path root = Files.createTempDirectory("world-item-test");
    Files.writeString(Files.createDirectories(root.resolve("data")).resolve("items.json"), itemsJson);
    return root;
  }

  @Test
  public void aWellFormedItemStagesWithDefaults() throws Exception
  {
    List<StagedItem> items = stager.stage(worldWith(
      "[{\"key\":\"brass-key\",\"name\":\"key\",\"adjectives\":\"brass\",\"title\":\"a brass key\","
        + "\"description\":\"Small.\",\"room\":\"hall\"}]"), ROOMS);

    assertThat(items).hasSize(1);
    StagedItem item = items.get(0);
    assertThat(item.key()).isEqualTo("brass-key");
    assertThat(item.room()).isEqualTo("hall");
    assertThat(item.getable()).isTrue();   // defaults: a loaded item is an ordinary pick-up-able thing
    assertThat(item.dropable()).isTrue();
    assertThat(item.weight()).isEqualTo(1);
  }

  @Test
  public void aDefinitionOnlyItemHasNoPlacement() throws Exception
  {
    List<StagedItem> items = stager.stage(worldWith(
      "[{\"key\":\"idea\",\"name\":\"idea\",\"title\":\"an idea\",\"description\":\"Unplaced.\"}]"), ROOMS);
    assertThat(items.get(0).room()).isNull();
    assertThat(items.get(0).adjectives()).isEmpty(); // never null: the engine splits it unguarded
  }

  @Test
  public void aMultiWordNameIsRefused() throws Exception
  {
    Path root = worldWith("[{\"key\":\"k\",\"name\":\"brass key\",\"title\":\"t\",\"description\":\"d\"}]");
    assertThatThrownBy(() -> stager.stage(root, ROOMS))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("invalid name 'brass key'");
  }

  @Test
  public void anUnknownPlacementRoomIsRefused() throws Exception
  {
    Path root = worldWith("[{\"key\":\"k\",\"name\":\"key\",\"title\":\"t\",\"description\":\"d\",\"room\":\"vault\"}]");
    assertThatThrownBy(() -> stager.stage(root, ROOMS))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("unknown room 'vault'");
  }

  @Test
  public void aBadKeyOrDuplicateKeyIsRefused() throws Exception
  {
    Path bad = worldWith("[{\"key\":\"Brass Key\",\"name\":\"key\",\"title\":\"t\",\"description\":\"d\"}]");
    assertThatThrownBy(() -> stager.stage(bad, ROOMS))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("invalid item key");

    Path dup = worldWith("[{\"key\":\"k\",\"name\":\"key\",\"title\":\"t\",\"description\":\"d\"},"
      + "{\"key\":\"k\",\"name\":\"ring\",\"title\":\"t\",\"description\":\"d\"}]");
    assertThatThrownBy(() -> stager.stage(dup, ROOMS))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("duplicate item key 'k'");
  }

  @Test
  public void aNonBooleanFlagIsRefused() throws Exception
  {
    Path root = worldWith("[{\"key\":\"k\",\"name\":\"key\",\"title\":\"t\",\"description\":\"d\",\"getable\":\"yes\"}]");
    assertThatThrownBy(() -> stager.stage(root, ROOMS))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("'getable' is not a boolean");
  }
}
