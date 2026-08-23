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
 * A staged Behavior (ADR-0004 2c.3): a script ({@code mm_methods}) plus the command bindings
 * ({@code mm_commands}) that trigger it. Validated (syntax, entry point, API version, regex, room refs) but
 * not yet committed.
 *
 * <p>Identity is the {@code name} (the {@code mm_methods} natural key); a command binding is identified by
 * {@code (behavior, command, room)}. This is the <i>minimal</i> Behavior loading 2c needs for the conformance
 * world's single command Behavior — scheduled events, room/NPC-bound triggers and the full Behavior corpus
 * are 2d+ (ADR-0004 §6).
 *
 * @param name       the Behavior name.
 * @param apiVersion the Behavior ABI it targets (ADR-0001); must be one the manifest declares in
 *                   {@code requires.behaviorApiVersions}.
 * @param source     the JavaScript source.
 * @param commands   the command bindings (at least one — an unbound Behavior cannot be exercised).
 */
public record StagedBehavior(String name, int apiVersion, String source, List<Command> commands)
{
  /**
   * A command binding.
   *
   * @param command the whole-line regular expression the typed command must match (the engine dispatches
   *                with {@code String.matches}).
   * @param room    the slug of the room the command is confined to, or {@code null} for a global command.
   */
  public record Command(String command, String room)
  {
  }
}
