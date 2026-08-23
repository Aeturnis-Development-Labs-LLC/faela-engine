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

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import jakarta.annotation.PostConstruct;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.event.TransactionPhase;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import mmud.database.entities.game.Adverb;
import mmud.database.entities.game.Emotion;

/**
 * The world's emote vocabulary, loaded from the database and cached (ADR-0003 Phase 1). This is the engine's
 * emote <b>mechanism</b> (R-pack); the vocabulary it serves is World content (the {@code mm_emotions} /
 * {@code mm_adverbs} rows). It replaces {@code constants.Emotions} / {@code constants.Adverbs} — the same
 * lookups, now data-driven, so a different world can supply a different vocabulary without any engine change.
 *
 * <p>The vocabulary is a small, rarely-changing set, so it is loaded once into an immutable {@link Vocabulary}
 * snapshot at startup and re-loaded on demand ({@link #reload()}) when a deputy edits it. A {@code static}
 * accessor bridges the (non-CDI) command classes to the current snapshot, mirroring the
 * {@code CommunicationService} static-accessor idiom.
 */
@Singleton
@Startup
public class EmoteVocabularyService
{
  private static final Logger LOGGER = Logger.getLogger(EmoteVocabularyService.class.getName());

  @PersistenceContext(unitName = "karchangamePU")
  EntityManager em; // package-private: the reload failure-safety test sets a mock

  /**
   * The one authoritative snapshot, swapped atomically (a single volatile reference). Resolution
   * ({@code CommandFactory}) and execution ({@code EmotionCommand}) both read it via {@link #current()}, so
   * there is no second registration structure to keep in sync — a half-rebuilt registry is not expressible.
   */
  private static volatile Vocabulary snapshot = Vocabulary.EMPTY;

  @PostConstruct
  void init()
  {
    reload();
  }

  /**
   * Republish the vocabulary <b>after</b> a deputy mutation's transaction commits (ADR-0003 Phase 1). Because
   * this observes {@code AFTER_SUCCESS}, it never runs on rollback — so the runtime snapshot is never derived
   * from uncommitted state (the invariant: runtime vocabulary reflects <i>committed</i> World state). Runs in
   * its own transaction ({@code REQUIRES_NEW}) so the reload query sees the just-committed rows. If the
   * post-commit reload itself fails, the failure-safe {@link #reload()} leaves the previous snapshot live —
   * temporarily stale but internally consistent — and we log it loudly for an operational retry.
   */
  @TransactionAttribute(TransactionAttributeType.REQUIRES_NEW)
  public void onVocabularyChanged(@Observes(during = TransactionPhase.AFTER_SUCCESS) EmoteVocabularyChanged event)
  {
    try
    {
      reload();
    }
    catch (RuntimeException e)
    {
      LOGGER.log(Level.SEVERE, "Emote vocabulary reload failed after a committed edit; the runtime keeps the "
        + "previous snapshot (stale until a successful reload). Re-save to retry.", e);
    }
  }

  /**
   * Publish the vocabulary from the database in its <b>own</b> transaction (the world-loader activate step,
   * ADR-0004 §3). {@code REQUIRES_NEW} guarantees a fresh transaction — and therefore a post-commit snapshot —
   * so it sees rows a preceding {@code REQUIRES_NEW} content commit just wrote, regardless of any ambient
   * REPEATABLE-READ transaction the caller sits in. Idempotent, so the loader can call it on both the install
   * and the skip-reinstall path without depending on {@code @Startup} ordering.
   */
  @TransactionAttribute(TransactionAttributeType.REQUIRES_NEW)
  public void reloadInNewTransaction()
  {
    reload();
  }

  /**
   * Rebuild the cached snapshot from the database and swap it in — atomically and <b>failure-safely</b>: the
   * new snapshot is built <i>completely</i> first, and only a successful build is installed (assign-last), so
   * a failed reload (e.g. bad data / a DB hiccup) leaves the previous known-good vocabulary intact. Call
   * after a deputy edits the vocabulary.
   */
  public void reload()
  {
    List<Emotion> emotions = em.createNamedQuery("Emotion.findAll", Emotion.class).getResultList();
    List<Adverb> adverbs = em.createNamedQuery("Adverb.findAll", Adverb.class).getResultList();
    Vocabulary next = Vocabulary.of(emotions, adverbs); // build complete snapshot before the swap
    install(next);                                       // atomic swap; not reached if the build above threw
  }

  /**
   * Install a snapshot as the current vocabulary (the atomic swap). Called by {@link #reload()} on load and
   * by tests to set a fixture. This is the single mutation point for the command-visible vocabulary.
   */
  public static void install(Vocabulary vocabulary)
  {
    snapshot = vocabulary;
  }

  /**
   * The current vocabulary for a non-CDI caller (a command / the factory). Returns {@link Vocabulary#EMPTY}
   * before the singleton has loaded, so callers never NPE and dispatch is never destabilised.
   */
  public static Vocabulary current()
  {
    return snapshot;
  }

  /** The current snapshot (instance accessor for CDI callers, e.g. admin screens). */
  public Vocabulary vocabulary()
  {
    return snapshot;
  }

  // ---- instance API (mirrors the old constants) ----

  public Set<String> getEmotions()
  {
    return snapshot.emotionNames();
  }

  public Set<String> getTargetEmotions()
  {
    return snapshot.targetEmotionNames();
  }

  public Optional<Emotion> returnEmotion(String name)
  {
    return snapshot.emotion(name);
  }

  public Optional<Emotion> returnEmotionTo(String name)
  {
    return snapshot.targetEmotion(name);
  }

  public boolean existsAdverb(String adverb)
  {
    return snapshot.hasAdverb(adverb);
  }

  public List<String> getAdverbs()
  {
    return snapshot.adverbs();
  }

  /**
   * An immutable snapshot of the emote vocabulary. The build ({@link #of}) is pure — a plain function of the
   * loaded rows — so it is unit-testable without a container.
   */
  public static final class Vocabulary
  {
    public static final Vocabulary EMPTY = new Vocabulary(Map.of(), Map.of(), Set.of(), List.of());

    private final Map<String, Emotion> untargeted;   // name -> emotion (standalone)
    private final Map<String, Emotion> targeted;     // name -> emotion (requires a target)
    private final Set<String> adverbSet;             // lower-cased, for existence checks
    private final List<String> adverbList;           // as ordered

    private Vocabulary(Map<String, Emotion> untargeted, Map<String, Emotion> targeted,
                       Set<String> adverbSet, List<String> adverbList)
    {
      this.untargeted = untargeted;
      this.targeted = targeted;
      this.adverbSet = adverbSet;
      this.adverbList = adverbList;
    }

    public static Vocabulary of(List<Emotion> emotions, List<Adverb> adverbs)
    {
      Map<String, Emotion> untargeted = new TreeMap<>();
      Map<String, Emotion> targeted = new TreeMap<>();
      for (Emotion emotion : emotions)
      {
        (emotion.isTargeted() ? targeted : untargeted).put(emotion.getName().toLowerCase(Locale.ROOT), emotion);
      }
      Set<String> adverbSet = new TreeSet<>();
      List<String> adverbList = adverbs.stream().map(Adverb::getName).toList();
      adverbs.forEach(a -> adverbSet.add(a.getName().toLowerCase(Locale.ROOT)));
      return new Vocabulary(Map.copyOf(untargeted), Map.copyOf(targeted),
        Set.copyOf(adverbSet), List.copyOf(adverbList));
    }

    public Set<String> emotionNames()
    {
      return untargeted.values().stream().map(Emotion::getName)
        .collect(Collectors.toCollection(TreeSet::new));
    }

    public Set<String> targetEmotionNames()
    {
      return targeted.values().stream().map(Emotion::getName)
        .collect(Collectors.toCollection(TreeSet::new));
    }

    public Optional<Emotion> emotion(String name)
    {
      return name == null ? Optional.empty() : Optional.ofNullable(untargeted.get(name.toLowerCase(Locale.ROOT)));
    }

    public Optional<Emotion> targetEmotion(String name)
    {
      return name == null ? Optional.empty() : Optional.ofNullable(targeted.get(name.toLowerCase(Locale.ROOT)));
    }

    public boolean hasAdverb(String adverb)
    {
      return adverb != null && adverbSet.contains(adverb.toLowerCase(Locale.ROOT));
    }

    public List<String> adverbs()
    {
      return adverbList;
    }
  }
}
