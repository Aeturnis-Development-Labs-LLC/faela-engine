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
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;

import mmud.scripting.entities.Person;
import mmud.scripting.entities.Room;
import org.graalvm.polyglot.proxy.ProxyObject;

/**
 * The v2 Behavior execution context (ADR-0001), the single argument to {@code execute(ctx)}. There are no
 * global bindings in v2 — all world access arrives through this object.
 *
 * <p>The <b>context half</b> ({@code apiVersion}, {@code trigger}, {@code actor}, {@code subject},
 * {@code room}, {@code args}, {@code now}) describes the invocation and is <b>read-only to the guest</b>
 * (ADR-0001 §13.1): {@code putMember} throws, so a Behavior cannot rewrite why/who/what/where/when it was
 * invoked mid-execution. The <b>world half</b> ({@code persons}/{@code rooms}/{@code items}/{@code world})
 * is the same set of live proxies v1 installed as globals, and remains mutable through its own methods
 * because mutating the world is the point.
 *
 * <p>{@code room} is a <b>snapshot</b> of the spatial context at construction (ADR-0001 §13.2): moving the
 * actor with {@code ctx.actor.setRoom(...)} does not change {@code ctx.room}, while
 * {@code ctx.actor.getRoom()} reflects where the actor is now. {@code now} is a <b>single</b> timestamp
 * (§13.3), not a live clock — repeated reads return the same values.
 */
public final class ExecutionContext implements ProxyObject
{
  /** The v2 trigger kinds. Open enum (ADR-0001 §8): future kinds are added without an apiVersion bump. */
  public enum TriggerKind
  {
    COMMAND, SCHEDULE
  }

  private final Map<String, Object> members;

  private ExecutionContext(Map<String, Object> members)
  {
    this.members = members;
  }

  /**
   * Build the context for a {@code COMMAND} invocation. {@code subject} is deliberately {@code null}
   * (ADR-0001 §3.3, Fix-1) — it is populated only once a command grammar parses a target.
   */
  public static ExecutionContext forCommand(Long bindingId, Person actor, Room roomSnapshot,
                                            String rawCommand, Persons persons, Rooms rooms, Items items,
                                            World world, LocalDateTime now)
  {
    return forCommandRaw(bindingId, actor, roomSnapshot, rawCommand, persons, rooms, items, world, now);
  }

  /**
   * Build a {@code COMMAND} context from world-half members supplied as plain {@code Object}s. This is the
   * shape-defining factory; {@link #forCommand} is the production-typed front door. The Studio sandbox uses
   * this directly to build the <b>identical</b> ctx shape (ADR-0001 Invariant 3 / ADR-0002 §4) holding the
   * {@code Sandbox*} doubles — the ctx is the same class and layout, differing only in the objects inside.
   */
  public static ExecutionContext forCommandRaw(Long bindingId, Object actor, Object roomSnapshot,
                                               String rawCommand, Object persons, Object rooms, Object items,
                                               Object world, LocalDateTime now)
  {
    Map<String, Object> m = base(TriggerKind.COMMAND, bindingId, persons, rooms, items, world, now);
    m.put("actor", actor);
    m.put("subject", null);
    m.put("room", roomSnapshot);
    Map<String, Object> args = new LinkedHashMap<>();
    args.put("raw", rawCommand);
    args.put("command", rawCommand);
    m.put("args", new ReadOnlyMembers(args));
    return new ExecutionContext(m);
  }

  /**
   * Build the context for a {@code SCHEDULE} invocation. {@code subject} is the focused person (or null
   * for a room-/no-focus schedule); {@code room} is the room snapshot (or null); {@code args} is empty.
   */
  public static ExecutionContext forSchedule(Long bindingId, Person subject, Room roomSnapshot,
                                             Persons persons, Rooms rooms, Items items, World world,
                                             LocalDateTime now)
  {
    return forScheduleRaw(bindingId, subject, roomSnapshot, persons, rooms, items, world, now);
  }

  /**
   * Build a {@code SCHEDULE} context from world-half members supplied as plain {@code Object}s (the
   * shape-defining factory behind {@link #forSchedule}; used by the sandbox with {@code Sandbox*} doubles).
   */
  public static ExecutionContext forScheduleRaw(Long bindingId, Object subject, Object roomSnapshot,
                                                Object persons, Object rooms, Object items, Object world,
                                                LocalDateTime now)
  {
    Map<String, Object> m = base(TriggerKind.SCHEDULE, bindingId, persons, rooms, items, world, now);
    m.put("actor", null);
    m.put("subject", subject);
    m.put("room", roomSnapshot);
    m.put("args", new ReadOnlyMembers(new LinkedHashMap<>()));
    return new ExecutionContext(m);
  }

  private static Map<String, Object> base(TriggerKind kind, Long bindingId, Object persons, Object rooms,
                                          Object items, Object world, LocalDateTime now)
  {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("apiVersion", 2);
    Map<String, Object> trigger = new LinkedHashMap<>();
    trigger.put("kind", kind.name());
    trigger.put("bindingId", bindingId);
    m.put("trigger", new ReadOnlyMembers(trigger));
    m.put("now", new ReadOnlyMembers(nowMembers(now)));
    // World half — the same live proxies v1 exposed as globals.
    m.put("persons", persons);
    m.put("rooms", rooms);
    m.put("items", items);
    m.put("world", world);
    return m;
  }

  /**
   * A single execution timestamp with the same calendar conventions as the {@code Event} schedule matcher
   * ({@code month} 0–11, {@code dayOfWeek} 1–7 with Sunday=1), so schedule logic and "now" speak the same
   * language.
   */
  private static Map<String, Object> nowMembers(LocalDateTime now)
  {
    Map<String, Object> n = new LinkedHashMap<>();
    n.put("iso", now.toString());
    n.put("epochMillis", now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli());
    n.put("year", now.getYear());
    n.put("month", now.getMonthValue() - 1);          // java.time is 1–12; Calendar/Event convention is 0–11
    n.put("dayOfMonth", now.getDayOfMonth());
    // java.time DayOfWeek: MONDAY=1..SUNDAY=7; Calendar/Event convention: SUNDAY=1..SATURDAY=7.
    n.put("dayOfWeek", (now.getDayOfWeek().getValue() % 7) + 1);
    n.put("hour", now.getHour());
    n.put("minute", now.getMinute());
    return n;
  }

  // ---- ProxyObject (read-only) ----

  @Override
  public Object getMember(String key)
  {
    return members.get(key);
  }

  @Override
  public Object getMemberKeys()
  {
    return members.keySet().toArray(new String[0]);
  }

  @Override
  public boolean hasMember(String key)
  {
    return members.containsKey(key);
  }

  @Override
  public void putMember(String key, org.graalvm.polyglot.Value value)
  {
    throw new UnsupportedOperationException("The execution context is read-only; a Behavior may not rewrite '" + key + "'.");
  }

  @Override
  public boolean removeMember(String key)
  {
    throw new UnsupportedOperationException("The execution context is read-only.");
  }

  /** A read-only {@link ProxyObject} view over a fixed map — used for the nested trigger/args/now. */
  private static final class ReadOnlyMembers implements ProxyObject
  {
    private final Map<String, Object> map;

    private ReadOnlyMembers(Map<String, Object> map)
    {
      this.map = map;
    }

    @Override
    public Object getMember(String key)
    {
      return map.get(key);
    }

    @Override
    public Object getMemberKeys()
    {
      return map.keySet().toArray(new String[0]);
    }

    @Override
    public boolean hasMember(String key)
    {
      return map.containsKey(key);
    }

    @Override
    public void putMember(String key, org.graalvm.polyglot.Value value)
    {
      throw new UnsupportedOperationException("This context member is read-only; a Behavior may not rewrite '" + key + "'.");
    }

    @Override
    public boolean removeMember(String key)
    {
      throw new UnsupportedOperationException("This context member is read-only.");
    }
  }
}
