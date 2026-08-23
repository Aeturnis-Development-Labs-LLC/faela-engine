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
package mmud.testing.tests;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import mmud.commands.BogusCommand;
import mmud.commands.ClearCommand;
import mmud.commands.CommandFactory;
import mmud.commands.EmotionCommand;
import mmud.commands.EmotionToCommand;
import mmud.commands.NormalCommand;
import mmud.database.entities.game.Adverb;
import mmud.database.entities.game.Emotion;
import mmud.services.EmoteVocabularyService;
import mmud.services.EmoteVocabularyService.Vocabulary;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

/**
 * ADR-0003 Phase 1: emote verbs are recognised by the command factory from the <b>runtime</b> vocabulary
 * snapshot, not the static built-in registry. Proves the static-initializer dependency on the constants is
 * gone and that dispatch is not weakened: built-ins still win, unknown verbs still fall through, and edits
 * take effect on the next snapshot swap.
 */
public class CommandFactoryEmoteTest
{
  private static NormalCommand resolve(String command)
  {
    return CommandFactory.getCommand(command).get(0);
  }

  private static Vocabulary vocab(List<Emotion> emotions)
  {
    return Vocabulary.of(emotions, List.of(new Adverb("evilly")));
  }

  @BeforeMethod
  public void setup()
  {
    EmoteVocabularyService.install(vocab(List.of(
      new Emotion("agree", "agree", "agrees", false),
      new Emotion("hug", "hug", "hugs", true))));
  }

  @Test
  public void aSeededStandaloneEmoteResolvesToEmotionCommand()
  {
    assertThat(resolve("agree")).isInstanceOf(EmotionCommand.class);
  }

  @Test
  public void aSeededTargetedEmoteResolvesToEmotionToCommand()
  {
    assertThat(resolve("hug Marvin")).isInstanceOf(EmotionToCommand.class);
  }

  @Test
  public void anUnknownVerbFallsThroughToBogus()
  {
    assertThat(resolve("xyzzy")).isInstanceOf(BogusCommand.class);
  }

  @Test
  public void aBuiltInVerbIsNeverShadowedByAnEmote()
  {
    // Even if "clear" were somehow in the vocabulary, the built-in resolves first.
    EmoteVocabularyService.install(vocab(List.of(new Emotion("clear", "clear", "clears", false))));
    assertThat(resolve("clear")).isInstanceOf(ClearCommand.class);
  }

  @Test
  public void anEmoteAddedAfterStartupBecomesResolvableAfterRefresh()
  {
    EmoteVocabularyService.install(Vocabulary.EMPTY);
    assertThat(resolve("wibble")).isInstanceOf(BogusCommand.class);
    EmoteVocabularyService.install(vocab(List.of(new Emotion("wibble", "wibble", "wibbles", false))));
    assertThat(resolve("wibble")).isInstanceOf(EmotionCommand.class);
  }

  @Test
  public void anEmoteRemovedAfterStartupStopsResolvingAfterRefresh()
  {
    assertThat(resolve("agree")).isInstanceOf(EmotionCommand.class);
    EmoteVocabularyService.install(Vocabulary.EMPTY);
    assertThat(resolve("agree")).isInstanceOf(BogusCommand.class);
  }
}
