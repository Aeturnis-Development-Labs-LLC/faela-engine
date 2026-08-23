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

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One entry in a sandbox test-run's ordered side-effect journal (ADR-0002 §5): the record of an effect the
 * Behavior <i>would</i> have caused against the live world. A {@code SideEffect} is both the journal entry
 * the deputy sees and the instruction {@link SandboxWorld#applyEffect(SideEffect)} uses to mutate the
 * overlay — the single choke-point that keeps state and journal in lock-step (Invariant 5).
 *
 * <p>Effects are constructed only through the typed factory methods below, never by hand-building the
 * {@code detail} map, so a mutator cannot mis-key its payload. A {@code SideEffect} records an effect that
 * production semantics <b>permit</b> — a rejected operation (e.g. an over-budget transfer) produces no
 * effect at all (Invariant 10), so the mere existence of an entry means "this happened".
 *
 * @param kind   which mutating operation (closed set, {@link SideEffectKind}).
 * @param target the entity the effect concerns (its state, or the message recipient).
 * @param detail kind-specific payload, insertion-ordered for stable JSON.
 */
public record SideEffect(SideEffectKind kind, EntityRef target, Map<String, Object> detail)
{
  public SideEffect
  {
    // Defensive copy + immutability: the journal must never be mutated after the fact. NB: a null detail
    // value is legitimate (SET_ROOM_EXIT with a null destination = "remove the exit"), and Map.copyOf
    // rejects null values, so use an unmodifiable LinkedHashMap that preserves order and permits nulls.
    detail = Collections.unmodifiableMap(new LinkedHashMap<>(detail));
  }

  private static Map<String, Object> map(Object... kv)
  {
    Map<String, Object> m = new LinkedHashMap<>();
    for (int i = 0; i < kv.length; i += 2)
    {
      m.put((String) kv[i], kv[i + 1]);
    }
    return m;
  }

  // ---- messaging (journal-only; no overlay mutation) ----

  public static SideEffect messageRoom(EntityRef room, String message)
  {
    return new SideEffect(SideEffectKind.MESSAGE_ROOM, room, map("message", message));
  }

  public static SideEffect messageRoomExcl(EntityRef room, String excludedName, String message)
  {
    return new SideEffect(SideEffectKind.MESSAGE_ROOM_EXCL, room,
      map("excluded", excludedName, "message", message));
  }

  public static SideEffect messagePerson(EntityRef recipient, String message)
  {
    return new SideEffect(SideEffectKind.MESSAGE_PERSON, recipient, map("message", message));
  }

  public static SideEffect messageSelf(EntityRef self, String message)
  {
    return new SideEffect(SideEffectKind.MESSAGE_SELF, self, map("message", message));
  }

  // ---- attributes ----

  public static SideEffect setAttribute(EntityRef target, String name, String value)
  {
    return new SideEffect(SideEffectKind.SET_ATTRIBUTE, target, map("name", name, "value", value));
  }

  public static SideEffect removeAttribute(EntityRef target, String name)
  {
    return new SideEffect(SideEffectKind.REMOVE_ATTRIBUTE, target, map("name", name));
  }

  // ---- movement ----

  public static SideEffect move(EntityRef person, long toRoomId)
  {
    return new SideEffect(SideEffectKind.MOVE, person, map("destination", toRoomId));
  }

  // ---- money ----

  public static SideEffect transferMoney(EntityRef from, EntityRef to, int amount)
  {
    return new SideEffect(SideEffectKind.TRANSFER_MONEY, from, map("to", to.key(), "amount", amount));
  }

  // ---- inventory ----

  public static SideEffect createItem(int itemId, long itemdef)
  {
    return new SideEffect(SideEffectKind.CREATE_ITEM, EntityRef.item(itemId), map("itemdef", itemdef));
  }

  public static SideEffect addItem(EntityRef container, int itemId)
  {
    return new SideEffect(SideEffectKind.ADD_ITEM, container, map("item", itemId));
  }

  public static SideEffect removeItem(EntityRef container, int itemId)
  {
    return new SideEffect(SideEffectKind.REMOVE_ITEM, container, map("item", itemId));
  }

  // ---- room topology ----

  public static SideEffect setRoomExit(EntityRef room, String direction, Long destination)
  {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("direction", direction);
    m.put("destination", destination); // null means "remove the exit"
    return new SideEffect(SideEffectKind.SET_ROOM_EXIT, room, m);
  }

  public static SideEffect setRoomDescription(EntityRef room, String description)
  {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("description", description);
    return new SideEffect(SideEffectKind.SET_ROOM_DESCRIPTION, room, m);
  }

  public static SideEffect setRoomPicture(EntityRef room, String picture)
  {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("picture", picture);
    return new SideEffect(SideEffectKind.SET_ROOM_PICTURE, room, m);
  }

  /** A short human/display label for the target, e.g. {@code "Marvin"} or {@code "room 42"}. */
  public String targetLabel()
  {
    return switch (target.type())
    {
      case PERSON -> target.key();
      case ROOM -> "room " + target.key();
      case ITEM -> "item " + target.key();
    };
  }
}
