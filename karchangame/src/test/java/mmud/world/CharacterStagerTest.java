package mmud.world;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import org.testng.annotations.Test;

/**
 * ADR-0004 2c.3: NPC staging is pure and validating — a package may only declare bot/mob kinds (never a
 * player or an operator), in a room the geography declares, with the engine's closed sex set.
 */
public class CharacterStagerTest
{
  private final CharacterStager stager = new CharacterStager();
  private static final Set<String> ROOMS = Set.of("hall", "annex");

  private static Path worldWith(String charactersJson) throws Exception
  {
    Path root = Files.createTempDirectory("world-char-test");
    Files.writeString(Files.createDirectories(root.resolve("data")).resolve("characters.json"), charactersJson);
    return root;
  }

  @Test
  public void aWellFormedCharacterStages() throws Exception
  {
    List<StagedCharacter> chars = stager.stage(worldWith(
      "[{\"name\":\"Custodian\",\"kind\":\"bot\",\"room\":\"annex\",\"race\":\"human\",\"sex\":\"other\","
        + "\"title\":\"the custodian\",\"age\":\"old\"}]"), ROOMS);

    assertThat(chars).hasSize(1);
    StagedCharacter c = chars.get(0);
    assertThat(c.name()).isEqualTo("Custodian");
    assertThat(c.god()).isEqualTo(2); // bot
    assertThat(c.room()).isEqualTo("annex");
    assertThat(c.height()).isNull(); // optional descriptors stay null, never invented
  }

  @Test
  public void aPlayerOrOperatorKindIsRefused() throws Exception
  {
    Path root = worldWith("[{\"name\":\"Sneaky\",\"kind\":\"player\",\"room\":\"hall\",\"race\":\"human\",\"sex\":\"male\"}]");
    assertThatThrownBy(() -> stager.stage(root, ROOMS))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("unknown kind 'player'");
  }

  @Test
  public void anUnknownRoomIsRefused() throws Exception
  {
    Path root = worldWith("[{\"name\":\"Lost\",\"kind\":\"mob\",\"room\":\"void\",\"race\":\"human\",\"sex\":\"female\"}]");
    assertThatThrownBy(() -> stager.stage(root, ROOMS))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("unknown room 'void'");
  }

  @Test
  public void anUnknownSexIsRefused() throws Exception
  {
    Path root = worldWith("[{\"name\":\"Odd\",\"kind\":\"bot\",\"room\":\"hall\",\"race\":\"human\",\"sex\":\"yes\"}]");
    assertThatThrownBy(() -> stager.stage(root, ROOMS))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("unknown sex 'yes'");
  }

  @Test
  public void anInvalidOrDuplicateNameIsRefused() throws Exception
  {
    Path bad = worldWith("[{\"name\":\"R2-D2\",\"kind\":\"bot\",\"room\":\"hall\",\"race\":\"droid\",\"sex\":\"other\"}]");
    assertThatThrownBy(() -> stager.stage(bad, ROOMS))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("invalid name 'R2-D2'");

    Path dup = worldWith("[{\"name\":\"Twin\",\"kind\":\"bot\",\"room\":\"hall\",\"race\":\"human\",\"sex\":\"other\"},"
      + "{\"name\":\"twin\",\"kind\":\"mob\",\"room\":\"hall\",\"race\":\"human\",\"sex\":\"other\"}]");
    assertThatThrownBy(() -> stager.stage(dup, ROOMS))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("duplicate character name");
  }

  @Test
  public void aMissingFileIsRefused() throws Exception
  {
    Path root = Files.createTempDirectory("world-char-missing");
    assertThatThrownBy(() -> stager.stage(root, ROOMS))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("missing or unreadable");
  }
}
