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

import java.util.List;

import jakarta.json.Json;

/**
 * The authoritative, machine-readable contract of the deputy scripting engine: which global bindings a
 * Behavior may use and which entry-point functions it may define (with their argument shapes). This is
 * the <b>single source of truth</b> for that contract — the {@code RunScript} bindings and entry-point
 * dispatch, the Behavior-Studio validator/editor, and the required-entry-point rules all derive from
 * here rather than from a hand-maintained copy on the client. The client fetches it via
 * {@code GET /administration/methods/contract} and treats its own TypeScript as a typed <i>view</i> of
 * this response, so a change to the engine's binding/entry-point vocabulary propagates from one place.
 *
 * <p>Keep this in lock-step with {@link RunScript#run}: {@code command(person, command)} and the three
 * {@code event} variants ({@code event()}, {@code event(person)}, {@code event(room)}).
 */
public final class ScriptContract
{

  /** Bumped when the binding/entry-point vocabulary changes in a way clients must notice. */
  public static final int API_VERSION = 1;

  /** The global bindings installed for a running script (never at source-load/top level). */
  public static final List<String> BINDINGS = List.of("persons", "rooms", "items", "world");

  /** Entry function called for a command binding. */
  public static final String COMMAND_ENTRY = "command";

  /** Entry function called for a scheduled-event binding. */
  public static final String EVENT_ENTRY = "event";

  /** The single v2 entry function (ADR-0001): {@code execute(ctx)}. */
  public static final String EXECUTE_ENTRY = "execute";

  /** Every entry-point function a Behavior may define (v1 command/event + v2 execute) — the set the
   *  validator discovers against, so both ABIs' entry points are reported. */
  public static final List<String> ENTRY_POINTS = List.of(COMMAND_ENTRY, EVENT_ENTRY, EXECUTE_ENTRY);

  private ScriptContract()
  {
    // constants + serialisation only
  }

  /**
   * The contract as a JSON string:
   * <pre>{ apiVersion, bindings:[...], entryPoints:{ command:{args:["person","command"]},
   *        event:{variants:[[],["person"],["room"]]} } }</pre>
   */
  public static String toJson()
  {
    return Json.createObjectBuilder()
      // apiVersion/bindings/entryPoints describe the v1 (legacy) contract; kept at the top level for
      // backward compatibility with existing clients.
      .add("apiVersion", API_VERSION)
      .add("supportedApiVersions", Json.createArrayBuilder().add(1).add(2))
      .add("bindings", Json.createArrayBuilder(BINDINGS))
      .add("entryPoints", Json.createObjectBuilder()
        .add(COMMAND_ENTRY, Json.createObjectBuilder()
          .add("args", Json.createArrayBuilder().add("person").add("command")))
        .add(EVENT_ENTRY, Json.createObjectBuilder()
          .add("variants", Json.createArrayBuilder()
            .add(Json.createArrayBuilder())
            .add(Json.createArrayBuilder().add("person"))
            .add(Json.createArrayBuilder().add("room")))))
      // v2 (ADR-0001): one entry point, execute(ctx); no global bindings — world access via ctx.
      .add("v2", Json.createObjectBuilder()
        .add("entryPoint", EXECUTE_ENTRY)
        .add("context", Json.createArrayBuilder()
          .add("apiVersion").add("trigger").add("actor").add("subject").add("room").add("args").add("now")
          .add("persons").add("rooms").add("items").add("world"))
        .add("triggerKinds", Json.createArrayBuilder().add("COMMAND").add("SCHEDULE")))
      .build()
      .toString();
  }
}
