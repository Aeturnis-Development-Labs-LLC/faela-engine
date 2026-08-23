/*
 * Copyright (C) 2026 Faela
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
package mmud.database;

import org.owasp.html.PolicyFactory;
import org.owasp.html.Sanitizers;

/**
 * Shared OWASP allow-list for user-authored HTML that is rendered back to browsers — wiki pages
 * (player-authored) and blog posts (deputy-authored). Keeps the formatting, links, images and
 * tables such content legitimately uses; strips scripts, event handlers, {@code javascript:} URLs,
 * inline styles and any unknown tag.
 * <p>
 * Applied as defence-in-depth on every path that emits this HTML unescaped (the FreeMarker
 * templates mark those values {@code ?no_esc}), so "unescaped" always means "sanitized-then-emitted"
 * (Milestone 3, Tasks 6-7).
 */
public final class HtmlSanitizer
{

  private static final PolicyFactory POLICY = Sanitizers.FORMATTING
    .and(Sanitizers.BLOCKS)
    .and(Sanitizers.LINKS)
    .and(Sanitizers.IMAGES)
    .and(Sanitizers.TABLES);

  private HtmlSanitizer()
  {
  }

  public static String sanitize(String html)
  {
    return html == null ? null : POLICY.sanitize(html);
  }
}
