package mmud.world;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import org.testng.annotations.Test;

/** ADR-0004 2c.4: board staging is pure and validating — unique name, description, a declared room. */
public class BoardStagerTest
{
  private final BoardStager stager = new BoardStager();

  private static Path worldWith(String json) throws Exception
  {
    Path root = Files.createTempDirectory("world-board-test");
    Files.writeString(Files.createDirectories(root.resolve("data")).resolve("boards.json"), json);
    return root;
  }

  @Test
  public void aWellFormedBoardStages() throws Exception
  {
    List<StagedBoard> boards = stager.stage(worldWith(
      "[{\"name\":\"logonmessage\",\"description\":\"News.\",\"room\":\"nexus\"}]"), Set.of("nexus"));
    assertThat(boards).hasSize(1);
    assertThat(boards.get(0).room()).isEqualTo("nexus");
  }

  @Test
  public void anUnknownRoomOrDuplicateNameIsRefused() throws Exception
  {
    Path room = worldWith("[{\"name\":\"b\",\"description\":\"d\",\"room\":\"void\"}]");
    assertThatThrownBy(() -> stager.stage(room, Set.of("nexus")))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("unknown room 'void'");

    Path dup = worldWith("[{\"name\":\"B\",\"description\":\"d\",\"room\":\"nexus\"},"
      + "{\"name\":\"b\",\"description\":\"d\",\"room\":\"nexus\"}]");
    assertThatThrownBy(() -> stager.stage(dup, Set.of("nexus")))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("duplicate board name");
  }
}
