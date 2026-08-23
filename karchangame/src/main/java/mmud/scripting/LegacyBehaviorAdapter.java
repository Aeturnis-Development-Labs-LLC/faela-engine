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
package mmud.scripting;

import mmud.database.entities.characters.Person;
import mmud.database.entities.game.DisplayInterface;
import mmud.database.entities.game.Room;

/**
 * Runs a v1 Behavior (ADR-0001) by invoking the <b>exact</b> legacy {@link RunScript} code path with the
 * same focus the engine would place in {@code ctx}. v1 execution is therefore byte-for-byte today's
 * behaviour — same arguments, same globals, same return interpretation, same errors, same resource limits
 * — merely routed through the {@link BehaviorEngine} seam. The v2.0 differential tests assert exactly this
 * equivalence (a legacy Behavior via {@code RunScript} directly == via engine+adapter).
 *
 * <p>The {@code SCHEDULE} precedence (ADR-0001 §4) is decided by the {@link BehaviorEngine}, which knows
 * the focus; this adapter is only the thin call-through to the matching {@code RunScript} overload.
 */
final class LegacyBehaviorAdapter
{
  private LegacyBehaviorAdapter()
  {
    // static call-through
  }

  /** v1 command: {@code command(person, command)}. */
  static DisplayInterface command(RunScript runScript, Person actor, String command, String source)
  {
    return runScript.run(actor, command, source);
  }

  /** v1 person-focus schedule: {@code event(person)}. */
  static boolean event(RunScript runScript, Person subject, String source)
  {
    return runScript.run(subject, source);
  }

  /** v1 room-focus schedule: {@code event(room)}. */
  static boolean event(RunScript runScript, Room room, String source)
  {
    return runScript.run(room, source);
  }

  /** v1 no-focus schedule: {@code event()}. */
  static boolean event(RunScript runScript, String source)
  {
    return runScript.run(source);
  }
}
