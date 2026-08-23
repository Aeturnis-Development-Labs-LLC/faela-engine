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

import java.util.List;

/**
 * The emote vocabulary a world declares, <b>staged and validated</b> out-of-band (ADR-0004 §3, step 4) — a
 * pure in-memory value produced from {@code vocabulary/emotions.json} + {@code vocabulary/adverbs.json} before
 * any database write. The {@code ContentLoader} commits it to {@code mm_emotions}/{@code mm_adverbs}; it never
 * itself touches persistence, so a malformed world is rejected at staging, not half-written.
 *
 * @param emotions the gestures (command identity {@code name} distinct from the rendered phrases).
 * @param adverbs  the adverbs, in declared order.
 */
public record StagedVocabulary(List<Emotion> emotions, List<String> adverbs)
{
  /**
   * One staged gesture. {@code firstPersonPhrase} may equal {@code name} (the common case) or differ (e.g.
   * {@code curtsey} → "drop a curtsey"); {@code targeted} means it requires a target ("hug Karn").
   */
  public record Emotion(String name, String firstPersonPhrase, String thirdPersonPhrase, boolean targeted)
  {
  }
}
