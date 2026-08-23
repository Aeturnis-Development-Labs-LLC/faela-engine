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

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A world package's {@code contentVersion} (ADR-0004 §2, world contract v1): a canonical non-negative numeric
 * triplet {@code MAJOR.MINOR.PATCH} — no {@code v} prefix, no prerelease/build suffix, no leading zeros other
 * than {@code 0} itself. Semantic-versioning <i>meaning</i> is not required (CalVer such as {@code 2026.8.0}
 * fits); what the contract needs is a total <b>numeric</b> order, compared by tuple ({@code 1.10.0 > 1.9.0}),
 * never lexically.
 *
 * <p>The order is what lets the loader tell an upgrade from a downgrade: equal → skip (authored divergence
 * preserved), newer → install, <b>older → refused</b> (M11 §6.3: never a silent rollback over newer content).
 */
public record ContentVersion(long major, long minor, long patch) implements Comparable<ContentVersion>
{
  /** Canonical grammar: each component is {@code 0} or a digit string without a leading zero. */
  static final Pattern GRAMMAR = Pattern.compile("(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)");

  /**
   * Parse a canonical version, or throw {@link WorldLoadException} naming what is wrong. {@code where} says
   * whose version it is ("the manifest", "the installed baseline") so a refusal reads as a sentence.
   */
  public static ContentVersion parse(String text, String where)
  {
    if (text == null || !GRAMMAR.matcher(text).matches())
    {
      throw new WorldLoadException("The contentVersion of " + where + " is '" + text + "', which is not a canonical "
        + "MAJOR.MINOR.PATCH numeric triplet (no 'v', no suffix, no leading zeros) — world contract v1, ADR-0004 §2.");
    }
    Matcher m = GRAMMAR.matcher(text);
    m.matches();
    try
    {
      return new ContentVersion(Long.parseLong(m.group(1)), Long.parseLong(m.group(2)), Long.parseLong(m.group(3)));
    }
    catch (NumberFormatException tooLarge)
    {
      throw new WorldLoadException("The contentVersion of " + where + " is '" + text + "', whose components do not "
        + "fit a 64-bit integer.");
    }
  }

  @Override
  public int compareTo(ContentVersion other)
  {
    int c = Long.compare(major, other.major);
    if (c == 0)
    {
      c = Long.compare(minor, other.minor);
    }
    if (c == 0)
    {
      c = Long.compare(patch, other.patch);
    }
    return c;
  }

  @Override
  public String toString()
  {
    return major + "." + minor + "." + patch;
  }
}
