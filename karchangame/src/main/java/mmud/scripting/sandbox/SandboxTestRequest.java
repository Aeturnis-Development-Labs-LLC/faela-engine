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

import java.io.StringReader;

import jakarta.json.Json;
import jakarta.json.JsonObject;
import jakarta.json.JsonReader;

import mmud.scripting.ExecutionContext.TriggerKind;

/**
 * The body of {@code POST /administration/methods/{name}/test} (ADR-0002 §7): the editor-buffer source plus
 * the trigger/focus/command/time that select which production invocation to simulate. The source is
 * <b>ephemeral</b> — executed as-is, never persisted (Invariant 8).
 *
 * <p>{@link #validationError()} enforces the <b>server-side trigger/focus matrix</b> (Invariant 11): only
 * combinations the live engine can actually produce are accepted; everything else is a 400, so the sandbox
 * cannot simulate an impossible context and quietly undermine the "same contract as production" claim.
 *
 * <pre>
 *   COMMAND  + PERSON  + command   → actor = person; room = actor's room
 *   SCHEDULE + PERSON  (no command) → subject = person; room = person's room
 *   SCHEDULE + ROOM    (no command) → room = room
 *   SCHEDULE + NONE    (no command) → no focus
 * </pre>
 *
 * @param source      the editor-buffer JavaScript under test (required).
 * @param triggerKind {@code COMMAND} or {@code SCHEDULE} (case-sensitive).
 * @param focusType   {@code PERSON}, {@code ROOM}, or {@code NONE}.
 * @param focusId     the person name or room id the focus refers to (as text).
 * @param command     the command string (COMMAND only; forbidden for SCHEDULE).
 * @param now         the deputy-chosen ISO timestamp, or {@code null} to use the server clock.
 */
public record SandboxTestRequest(
  String source,
  String triggerKind,
  String focusType,
  String focusId,
  String command,
  String now)
{
  /** The three focus kinds a test may target. */
  public enum FocusType
  {
    PERSON, ROOM, NONE
  }

  /** Parse the request body. Missing/null fields become {@code null} (then rejected by validation). */
  public static SandboxTestRequest fromJson(String json)
  {
    try (JsonReader reader = Json.createReader(new StringReader(json)))
    {
      JsonObject o = reader.readObject();
      return new SandboxTestRequest(
        string(o, "source"), string(o, "triggerKind"), string(o, "focusType"),
        string(o, "focusId"), string(o, "command"), string(o, "now"));
    }
  }

  private static String string(JsonObject o, String key)
  {
    return o.containsKey(key) && !o.isNull(key) ? o.getString(key) : null;
  }

  /**
   * @return a human-readable reason the request is not a valid production invocation, or {@code null} if it
   * is well-formed and the server may proceed to build the context.
   */
  public String validationError()
  {
    if (isBlank(source))
    {
      return "source is required.";
    }
    TriggerKind trigger = parseTrigger();
    if (trigger == null)
    {
      return "triggerKind must be COMMAND or SCHEDULE.";
    }
    FocusType focus = parseFocus();
    if (focus == null)
    {
      return "focusType must be PERSON, ROOM, or NONE.";
    }
    return switch (trigger)
    {
      case COMMAND -> commandError(focus);
      case SCHEDULE -> scheduleError(focus);
    };
  }

  private String commandError(FocusType focus)
  {
    if (focus != FocusType.PERSON)
    {
      return "a COMMAND test must have focusType PERSON (the acting person).";
    }
    if (isBlank(focusId))
    {
      return "a COMMAND test requires focusId (the acting person).";
    }
    if (isBlank(command))
    {
      return "a COMMAND test requires a command string.";
    }
    return null;
  }

  private String scheduleError(FocusType focus)
  {
    if (!isBlank(command))
    {
      return "a SCHEDULE test does not take a command.";
    }
    if ((focus == FocusType.PERSON || focus == FocusType.ROOM) && isBlank(focusId))
    {
      return "a SCHEDULE test with focus " + focus + " requires focusId.";
    }
    return null;
  }

  /** The parsed trigger kind, or {@code null} if {@link #triggerKind} is not a valid value. */
  public TriggerKind parseTrigger()
  {
    return switch (triggerKind == null ? "" : triggerKind)
    {
      case "COMMAND" -> TriggerKind.COMMAND;
      case "SCHEDULE" -> TriggerKind.SCHEDULE;
      default -> null;
    };
  }

  /** The parsed focus type, or {@code null} if {@link #focusType} is not a valid value. */
  public FocusType parseFocus()
  {
    return switch (focusType == null ? "" : focusType)
    {
      case "PERSON" -> FocusType.PERSON;
      case "ROOM" -> FocusType.ROOM;
      case "NONE" -> FocusType.NONE;
      default -> null;
    };
  }

  private static boolean isBlank(String s)
  {
    return s == null || s.isBlank();
  }
}
