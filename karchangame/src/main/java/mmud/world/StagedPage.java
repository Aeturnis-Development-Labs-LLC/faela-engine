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

/**
 * A staged wiki page (ADR-0004 2c.4): the <i>initial conditions</i> of a page in the world's record — hub pages
 * such as the front page and the indexes the engine's canonical per-character/guild pages hang under. Identity
 * is the {@code title}. Pages are <b>seed-if-absent, never overwritten</b>: players and deputies author and edit
 * pages in-world (with history), so a later baseline may introduce a page but an existing live page always wins
 * (ADR-0004 Inv. 8 — authoring is local divergence — applied where the <i>players</i> are the authors).
 *
 * @param title          the page title ({@code wikipages.title}, ≤ 200); the engine renders the page titled
 *                       {@code FrontPage} as the wiki root by convention.
 * @param author         the recorded author label ({@code wikipages.name}, ≤ 100) — a display name, not an account.
 * @param content        the page markup (rendered then OWASP-sanitized by the engine, like any authored page).
 * @param parent         the parent page title, or {@code null} for a root page; must be a staged title.
 * @param administration whether the page is an administration page (hidden from the public wiki).
 */
public record StagedPage(String title, String author, String content, String parent, boolean administration)
{
}
