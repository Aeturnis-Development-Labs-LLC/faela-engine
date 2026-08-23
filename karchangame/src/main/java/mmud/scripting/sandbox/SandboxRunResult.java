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
package mmud.scripting.sandbox;

import java.util.List;

/**
 * The outcome of one sandbox test-run (ADR-0002 §7): whether it completed, the display it returned (if any),
 * the ordered side-effect journal it <i>would</i> have caused, and — if it failed — a guest error with an
 * optional source location. This is the shape the {@code POST .../{name}/test} endpoint serialises.
 *
 * @param ok          {@code true} if {@code execute(ctx)} ran to completion; {@code false} if it threw.
 * @param display     the returned display, or {@code null} (a schedule, or a falsy return).
 * @param sideEffects the ordered journal (may be non-empty even on failure — effects before the throw).
 * @param error       the guest error, or {@code null} when {@code ok}.
 */
public record SandboxRunResult(boolean ok, Display display, List<SideEffect> sideEffects, Error error)
{
  public record Display(String title, String image, String body)
  {
  }

  public record Error(String message, Integer line, Integer column)
  {
  }
}
