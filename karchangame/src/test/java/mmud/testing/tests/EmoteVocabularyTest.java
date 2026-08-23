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

import mmud.database.entities.game.Adverb;
import mmud.database.entities.game.Emotion;
import mmud.services.EmoteVocabularyService.Vocabulary;
import org.testng.annotations.Test;

/**
 * ADR-0003 Phase 1: the emote-vocabulary snapshot behaves exactly as the old {@code constants.Emotions} /
 * {@code constants.Adverbs} did, now built from data. The build is pure, so this needs no container.
 */
public class EmoteVocabularyTest
{
  private static Vocabulary sample()
  {
    return Vocabulary.of(
      List.of(new Emotion("agree", "agree", "agrees", false),
        new Emotion("bow", "bow", "bows", false),
        new Emotion("hug", "hug", "hugs", true),
        new Emotion("greet", "greet", "greets", true)),
      List.of(new Adverb("evilly"), new Adverb("warmly")));
  }

  @Test
  public void untargetedAndTargetedEmotionsAreSeparated()
  {
    Vocabulary v = sample();
    assertThat(v.emotionNames()).containsExactly("agree", "bow");
    assertThat(v.targetEmotionNames()).containsExactly("greet", "hug");
  }

  @Test
  public void emotionLookupIsCaseInsensitiveAndTierAware()
  {
    Vocabulary v = sample();
    assertThat(v.emotion("AGREE")).get().extracting(Emotion::getThirdPersonPhrase).isEqualTo("agrees");
    assertThat(v.targetEmotion("Hug")).get().extracting(Emotion::getThirdPersonPhrase).isEqualTo("hugs");
    // a targeted emotion is not found via the untargeted lookup, and vice versa
    assertThat(v.emotion("hug")).isEmpty();
    assertThat(v.targetEmotion("agree")).isEmpty();
    assertThat(v.emotion("nope")).isEmpty();
    assertThat(v.emotion(null)).isEmpty();
  }

  @Test
  public void adverbExistenceIsCaseInsensitive()
  {
    Vocabulary v = sample();
    assertThat(v.hasAdverb("evilly")).isTrue();
    assertThat(v.hasAdverb("WARMLY")).isTrue();
    assertThat(v.hasAdverb("politely")).isFalse();
    assertThat(v.hasAdverb(null)).isFalse();
    assertThat(v.adverbs()).containsExactly("evilly", "warmly");
  }

  @Test
  public void foldedGesturesReproduceTheirRenderedPhrases()
  {
    // Parity oracle from the live baseline (Slice 3): bow -> "You bow.", curtsey -> "You drop a curtsey.",
    // eyebrow -> "You raise an eyebrow." Command identity (name) is distinct from the rendered phrase.
    Vocabulary v = Vocabulary.of(List.of(
      new Emotion("bow", "bow", "bows", false),
      new Emotion("curtsey", "drop a curtsey", "drops a curtsey", false),
      new Emotion("eyebrow", "raise an eyebrow", "raises an eyebrow", false)),
      List.of());
    assertThat(v.emotion("bow")).get().satisfies(e -> {
      assertThat(e.getFirstPersonPhrase()).isEqualTo("bow");
      assertThat(e.getThirdPersonPhrase()).isEqualTo("bows");
    });
    assertThat(v.emotion("curtsey")).get().satisfies(e -> {
      assertThat(e.getFirstPersonPhrase()).isEqualTo("drop a curtsey");
      assertThat(e.getThirdPersonPhrase()).isEqualTo("drops a curtsey");
    });
    assertThat(v.emotion("eyebrow")).get().satisfies(e -> {
      assertThat(e.getFirstPersonPhrase()).isEqualTo("raise an eyebrow");
      assertThat(e.getThirdPersonPhrase()).isEqualTo("raises an eyebrow");
    });
  }

  @Test
  public void theEmptyVocabularyIsSafe()
  {
    assertThat(Vocabulary.EMPTY.emotionNames()).isEmpty();
    assertThat(Vocabulary.EMPTY.hasAdverb("evilly")).isFalse();
    assertThat(Vocabulary.EMPTY.emotion("agree")).isEmpty();
  }
}
