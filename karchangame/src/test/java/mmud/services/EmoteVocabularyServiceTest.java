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
package mmud.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.util.List;

import jakarta.enterprise.event.Observes;
import jakarta.enterprise.event.TransactionPhase;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;

import mmud.database.entities.game.Adverb;
import mmud.database.entities.game.Emotion;
import mmud.services.EmoteVocabularyService.Vocabulary;
import org.testng.annotations.Test;

/**
 * ADR-0003 Phase 1: the vocabulary cache lifecycle contract (captured before the command rewiring depends
 * on it). Reload swaps a single immutable snapshot atomically and <b>failure-safely</b>: a failed reload
 * leaves the previous known-good vocabulary intact, so bad data / a DB hiccup can never leave the
 * command-visible vocabulary empty or half-built.
 */
public class EmoteVocabularyServiceTest
{
  @SuppressWarnings("unchecked")
  private static void stub(EntityManager em, String query, Class<?> type, List<?> rows)
  {
    TypedQuery q = mock(TypedQuery.class);
    when(em.createNamedQuery(eq(query), eq(type))).thenReturn(q);
    when(q.getResultList()).thenReturn(rows);
  }

  @Test
  public void reloadSwapsTheSnapshotFromTheDatabase()
  {
    EmoteVocabularyService service = new EmoteVocabularyService();
    service.em = mock(EntityManager.class);
    stub(service.em, "Emotion.findAll", Emotion.class, List.of(new Emotion("agree", "agree", "agrees", false)));
    stub(service.em, "Adverb.findAll", Adverb.class, List.of(new Adverb("evilly")));

    service.reload();

    assertThat(EmoteVocabularyService.current().emotion("agree")).isPresent();
    assertThat(EmoteVocabularyService.current().hasAdverb("evilly")).isTrue();
  }

  @Test
  public void aFailedReloadLeavesThePreviousVocabularyIntact()
  {
    // Establish a known-good snapshot.
    EmoteVocabularyService.install(Vocabulary.of(
      List.of(new Emotion("smile", "smile", "smiles", false)), List.of(new Adverb("warmly"))));
    assertThat(EmoteVocabularyService.current().emotion("smile")).isPresent();

    // A reload whose DB read fails must NOT clear or half-build the vocabulary.
    EmoteVocabularyService service = new EmoteVocabularyService();
    service.em = mock(EntityManager.class);
    when(service.em.createNamedQuery(eq("Emotion.findAll"), eq(Emotion.class)))
      .thenThrow(new RuntimeException("DB down"));

    assertThatThrownBy(service::reload).isInstanceOf(RuntimeException.class);

    // The previous known-good vocabulary is still live.
    assertThat(EmoteVocabularyService.current().emotion("smile")).isPresent();
    assertThat(EmoteVocabularyService.current().hasAdverb("warmly")).isTrue();
  }

  @Test
  public void reloadIsPublishedOnlyAfterTransactionCommit() throws NoSuchMethodException
  {
    // The commit-boundary invariant: the runtime snapshot is republished by a CDI observer gated on
    // AFTER_SUCCESS, so a mutation that rolls back never publishes its (uncommitted) vocabulary — the
    // observer simply does not run. Verified structurally on the observer's @Observes phase.
    Method observer = EmoteVocabularyService.class.getMethod("onVocabularyChanged", EmoteVocabularyChanged.class);
    Observes observes = null;
    for (Annotation annotation : observer.getParameterAnnotations()[0])
    {
      if (annotation instanceof Observes o)
      {
        observes = o;
      }
    }
    assertThat(observes).as("onVocabularyChanged observes the change event").isNotNull();
    assertThat(observes.during())
      .as("reload is gated on commit — no snapshot derived from uncommitted state is ever published")
      .isEqualTo(TransactionPhase.AFTER_SUCCESS);
  }

  @Test
  public void currentIsSafeBeforeAnyLoad()
  {
    EmoteVocabularyService.install(Vocabulary.EMPTY);
    assertThat(EmoteVocabularyService.current()).isNotNull();
    assertThat(EmoteVocabularyService.current().emotion("agree")).isEmpty();
    assertThat(EmoteVocabularyService.current().hasAdverb("evilly")).isFalse();
  }
}
