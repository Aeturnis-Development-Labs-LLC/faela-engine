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

import java.text.Normalizer;
import java.util.Locale;
import java.util.function.Predicate;

/**
 * Derives a room's stable slug from its title for <b>authored</b> rooms (ADR-0004 2c.4, ledger #2b). Packaged
 * rooms bring their own slug; authored rooms get one here, <b>once, at creation</b> (or by the world-ready
 * backfill for rooms that predate slugs) — a later title edit never regenerates it.
 *
 * <p>The result always satisfies {@link GeographyStager#SLUG} and the 64-char column: lowercase ASCII words
 * joined by single hyphens, diacritics folded, everything else dropped; a title with no usable characters
 * becomes {@code room}. Uniqueness is by deterministic numeric suffix ({@code base}, {@code base-2},
 * {@code base-3}, …) against a {@code taken} predicate the caller backs with the store; the DB UNIQUE constraint
 * stays the authority under concurrency.
 */
public final class RoomSlugs
{
  /** Room slugs are ≤ 64 chars; the base is capped lower so a numeric suffix always fits. */
  static final int BASE_MAX = 58;
  static final String FALLBACK = "room";

  private RoomSlugs()
  {
  }

  /** The slug a title yields before uniqueness is considered. */
  public static String fromTitle(String title)
  {
    if (title == null)
    {
      return FALLBACK;
    }
    String folded = Normalizer.normalize(title, Normalizer.Form.NFKD)
      .replaceAll("\\p{M}+", "")            // strip combining marks left by decomposition (é -> e)
      .toLowerCase(Locale.ROOT)
      .replaceAll("[^a-z0-9]+", "-")        // every run of anything else becomes one hyphen
      .replaceAll("^-+|-+$", "");           // no leading/trailing hyphen
    if (folded.isEmpty())
    {
      return FALLBACK;
    }
    if (folded.length() > BASE_MAX)
    {
      folded = folded.substring(0, BASE_MAX).replaceAll("-+$", "");
    }
    return folded.isEmpty() ? FALLBACK : folded;
  }

  /**
   * The first free slug for a title: the base itself, else {@code base-2}, {@code base-3}, … Deterministic for a
   * given {@code taken} set, which is what makes the world-ready backfill reproducible.
   */
  public static String unique(String title, Predicate<String> taken)
  {
    String base = fromTitle(title);
    if (!taken.test(base))
    {
      return base;
    }
    for (int n = 2; ; n++)
    {
      String candidate = base + "-" + n;
      if (!taken.test(candidate))
      {
        return candidate;
      }
    }
  }
}
