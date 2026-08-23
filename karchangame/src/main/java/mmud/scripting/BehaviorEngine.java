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

import java.time.LocalDateTime;

import mmud.database.entities.game.DisplayInterface;
import mmud.database.entities.game.Method;
import mmud.database.entities.game.Room;
import mmud.database.entities.characters.Person;
import mmud.services.LogService;

/**
 * The single dispatch seam for running a deputy Behavior (ADR-0001). Every command/schedule invocation
 * flows through here; the engine builds the {@link ExecutionContext} from the trigger and focus and
 * dispatches on the Behavior's {@link Method#getApiVersion() apiVersion}:
 * <ul>
 *   <li><b>v2</b> → {@code execute(ctx)} natively (no globals; world access via {@code ctx}).</li>
 *   <li><b>v1</b> → {@link LegacyBehaviorAdapter}, which invokes the exact legacy {@link RunScript} path
 *       with the same focus — v1 behaviour is unchanged, merely routed through the seam.</li>
 * </ul>
 *
 * <p>Wrapping a single {@link RunScript} (built once with the live proxies), the engine adds no I/O of its
 * own and lets {@code PolyglotException} propagate exactly as the legacy paths did, so the callers'
 * A4.3 health recording is unaffected.
 */
public class BehaviorEngine
{
  private final RunScript runScript;
  private final Persons persons;
  private final Rooms rooms;
  private final Items items;
  private final World world;

  public BehaviorEngine(Persons persons, Rooms rooms, Items items, World world, LogService logService)
  {
    this.persons = persons;
    this.rooms = rooms;
    this.items = items;
    this.world = world;
    this.runScript = new RunScript(persons, rooms, items, world, logService);
  }

  /**
   * Run a Behavior as a command. v2 receives {@code ctx} with {@code trigger.kind = COMMAND},
   * {@code actor} the player, {@code room} a snapshot of the player's room, and {@code args.command} the
   * command text; v1 runs the legacy {@code command(person, command)}.
   */
  public DisplayInterface runCommand(Method method, Person actor, String command, Long bindingId)
  {
    if (method.getApiVersion() >= 2)
    {
      mmud.scripting.entities.Person actorWrapper = new mmud.scripting.entities.Person(actor);
      mmud.scripting.entities.Room roomSnapshot = snapshotRoom(actor.getRoom());
      ExecutionContext ctx = ExecutionContext.forCommand(bindingId, actorWrapper, roomSnapshot, command,
        persons, rooms, items, world, LocalDateTime.now());
      return runScript.runExecute(ctx, method.getSrc());
    }
    return LegacyBehaviorAdapter.command(runScript, actor, command, method.getSrc());
  }

  /**
   * Run a Behavior as a person-focused schedule. v2 receives {@code trigger.kind = SCHEDULE},
   * {@code subject} the person, {@code room} a snapshot of the person's room; v1 runs {@code event(person)}.
   * The v2 return is ignored (schedules act on the world), matching v1's discarded boolean.
   */
  public boolean runEvent(Method method, mmud.database.entities.characters.Person person, Long bindingId)
  {
    if (method.getApiVersion() >= 2)
    {
      mmud.scripting.entities.Person subject = new mmud.scripting.entities.Person(person);
      mmud.scripting.entities.Room roomSnapshot = snapshotRoom(person.getRoom());
      ExecutionContext ctx = ExecutionContext.forSchedule(bindingId, subject, roomSnapshot,
        persons, rooms, items, world, LocalDateTime.now());
      runScript.runExecute(ctx, method.getSrc());
      return true;
    }
    return LegacyBehaviorAdapter.event(runScript, person, method.getSrc());
  }

  /**
   * Run a Behavior as a room-focused schedule. v2 receives {@code subject = null} and {@code room} the
   * room snapshot; v1 runs {@code event(room)}.
   */
  public boolean runEvent(Method method, Room room, Long bindingId)
  {
    if (method.getApiVersion() >= 2)
    {
      mmud.scripting.entities.Room roomSnapshot = snapshotRoom(room);
      ExecutionContext ctx = ExecutionContext.forSchedule(bindingId, null, roomSnapshot,
        persons, rooms, items, world, LocalDateTime.now());
      runScript.runExecute(ctx, method.getSrc());
      return true;
    }
    return LegacyBehaviorAdapter.event(runScript, room, method.getSrc());
  }

  /**
   * Run a Behavior as a focus-less schedule. v2 receives {@code actor}/{@code subject}/{@code room} all
   * null; v1 runs {@code event()}.
   */
  public boolean runEvent(Method method, Long bindingId)
  {
    if (method.getApiVersion() >= 2)
    {
      ExecutionContext ctx = ExecutionContext.forSchedule(bindingId, null, null,
        persons, rooms, items, world, LocalDateTime.now());
      runScript.runExecute(ctx, method.getSrc());
      return true;
    }
    return LegacyBehaviorAdapter.event(runScript, method.getSrc());
  }

  /**
   * A snapshot wrapper of the given room entity, captured now (ADR-0001 §13.2). Independent of any actor's
   * later {@code setRoom(...)}, so {@code ctx.room} stays the invocation's room while
   * {@code ctx.actor.getRoom()} tracks the actor.
   */
  private static mmud.scripting.entities.Room snapshotRoom(Room room)
  {
    return room == null ? null : new mmud.scripting.entities.Room(room);
  }
}
