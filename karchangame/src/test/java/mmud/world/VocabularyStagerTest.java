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

import java.nio.file.Files;
import java.nio.file.Path;

import org.testng.annotations.Test;

/**
 * ADR-0004 §3 step 4: staging is pure and validating — a malformed world is rejected in memory, before any
 * database write. Covers the shape/validation rules the loader relies on.
 */
public class VocabularyStagerTest
{
  private final VocabularyStager stager = new VocabularyStager();

  private static Path worldWith(String emotionsJson, String adverbsJson) throws Exception
  {
    Path root = Files.createTempDirectory("world-stager-test");
    Path vocab = Files.createDirectories(root.resolve("vocabulary"));
    Files.writeString(vocab.resolve("emotions.json"), emotionsJson);
    Files.writeString(vocab.resolve("adverbs.json"), adverbsJson);
    return root;
  }

  @Test
  public void aWellFormedVocabularyStages() throws Exception
  {
    Path root = worldWith(
      "[{\"name\":\"smile\",\"thirdPersonPhrase\":\"smiles\",\"targeted\":false},"
        + "{\"name\":\"curtsey\",\"firstPersonPhrase\":\"drop a curtsey\","
        + "\"thirdPersonPhrase\":\"drops a curtsey\",\"targeted\":false},"
        + "{\"name\":\"hug\",\"thirdPersonPhrase\":\"hugs\",\"targeted\":true}]",
      "[\"happily\",\"sadly\"]");

    StagedVocabulary staged = stager.stage(root);

    assertThat(staged.emotions()).hasSize(3);
    assertThat(staged.adverbs()).containsExactly("happily", "sadly");
    // firstPersonPhrase defaults to name when omitted, and is honoured when present.
    assertThat(staged.emotions().get(0).firstPersonPhrase()).isEqualTo("smile");
    assertThat(staged.emotions().get(1).firstPersonPhrase()).isEqualTo("drop a curtsey");
    assertThat(staged.emotions().get(2).targeted()).isTrue();
  }

  @Test
  public void aDuplicateEmotionNameIsRejected() throws Exception
  {
    Path root = worldWith(
      "[{\"name\":\"smile\",\"thirdPersonPhrase\":\"smiles\",\"targeted\":false},"
        + "{\"name\":\"SMILE\",\"thirdPersonPhrase\":\"smiles\",\"targeted\":false}]",
      "[\"happily\"]");

    assertThatThrownBy(() -> stager.stage(root))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("duplicate emotion");
  }

  @Test
  public void aMissingThirdPersonPhraseIsRejected() throws Exception
  {
    Path root = worldWith("[{\"name\":\"smile\",\"targeted\":false}]", "[\"happily\"]");

    assertThatThrownBy(() -> stager.stage(root))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("thirdPersonPhrase");
  }

  @Test
  public void aMissingTargetedFlagIsRejected() throws Exception
  {
    Path root = worldWith("[{\"name\":\"smile\",\"thirdPersonPhrase\":\"smiles\"}]", "[\"happily\"]");

    assertThatThrownBy(() -> stager.stage(root))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("targeted");
  }

  @Test
  public void anEmptyEmotionListIsRejected() throws Exception
  {
    Path root = worldWith("[]", "[\"happily\"]");

    assertThatThrownBy(() -> stager.stage(root))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("no emotions");
  }

  @Test
  public void aMissingFileIsRejected() throws Exception
  {
    Path root = Files.createTempDirectory("world-stager-empty"); // no vocabulary/ dir

    assertThatThrownBy(() -> stager.stage(root))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("missing or unreadable");
  }
}
