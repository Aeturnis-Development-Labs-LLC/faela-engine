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

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import jakarta.json.Json;
import jakarta.json.JsonObjectBuilder;

import org.graalvm.polyglot.Context;
import org.graalvm.polyglot.PolyglotException;
import org.graalvm.polyglot.Value;
import org.graalvm.polyglot.SourceSection;

/**
 * The server-authoritative validator for deputy-authored Behaviors (Methods) — A4.4a.
 *
 * <p>It evaluates a candidate source in a context built by {@link ScriptContextFactory} with the
 * {@linkplain ScriptContextFactory#VALIDATION_HOST_ACCESS validation host-access} and <b>no bindings
 * installed</b>. This is the mechanical guarantee behind Contract #5a: loading a Behavior is pure, so
 * the same top-level {@code eval} the engine performs at runtime happens here, but with nothing
 * world-facing in scope — a top-level reference to {@code persons}/{@code rooms}/… is a
 * {@code ReferenceError} and can mutate nothing (there is no reachable host object to mutate).
 *
 * <p>After a clean eval it discovers which entry-point functions the source defines (via
 * {@code typeof <name> === 'function'}, which is agnostic to declaration vs. expression form) and
 * compares them against the set the Behavior is <i>required</i> to define (derived from its bindings by
 * {@link mmud.services.BehaviorBindings}). Syntax validity is a hard result; a missing required entry
 * point is reported but is <i>advisory</i> at save time (see {@link ValidationReport#syntaxOk()} vs
 * {@link ValidationReport#ok()}).
 */
public final class BehaviorValidator
{

  private BehaviorValidator()
  {
    // static
  }

  /**
   * Validate a candidate Behavior source against the entry points its bindings require.
   *
   * @param source   the JavaScript source to validate (may be null/blank).
   * @param required the entry-point functions the Behavior must define (empty when unbound).
   * @return a structured report: syntax result (+ line/column on failure), the entry points the source
   * defines, and which required ones are missing.
   */
  public static ValidationReport validate(String source, Set<String> required)
  {
    List<String> requiredList = List.copyOf(required);
    if (source == null || source.isBlank())
    {
      return new ValidationReport(false, "Source must not be empty.", null, null, List.of(), requiredList, requiredList);
    }
    try (Context context = ScriptContextFactory.newContext(ScriptContextFactory.VALIDATION_HOST_ACCESS))
    {
      // Pure top-level eval with no bindings: a syntax error, or a top-level reference to a world
      // binding, throws a PolyglotException here and nothing world-facing can run.
      context.eval("js", source);

      List<String> available = new ArrayList<>();
      for (String entry : ScriptContract.ENTRY_POINTS)
      {
        // Declaration-form agnostic: 'function command(){}' and 'const command = () => {}' both answer
        // true; an absent name answers false (typeof undefined) without throwing.
        Value isFunction = context.eval("js", "typeof " + entry + " === 'function'");
        if (isFunction.asBoolean())
        {
          available.add(entry);
        }
      }
      List<String> missing = new ArrayList<>();
      for (String entry : requiredList)
      {
        if (!available.contains(entry))
        {
          missing.add(entry);
        }
      }
      return new ValidationReport(true, null, null, null, available, requiredList, missing);
    } catch (PolyglotException ex)
    {
      SourceSection loc = ex.getSourceLocation();
      Integer line = loc != null && loc.isAvailable() ? loc.getStartLine() : null;
      Integer column = loc != null && loc.isAvailable() ? loc.getStartColumn() : null;
      return new ValidationReport(false, ex.getMessage(), line, column, List.of(), requiredList, requiredList);
    }
  }

  /**
   * Whether a Behavior may back a binding that requires a given entry point (Contract #4) — the gate at
   * binding-creation time. Returns {@code null} when the source is valid and defines the entry point, or
   * a short human reason it does not (invalid source, or the entry point is absent), suitable for a 400.
   *
   * @param source     the Behavior's source.
   * @param entryPoint the entry point the binding needs (e.g. {@code command} / {@code event}).
   * @return null if the Behavior supports the binding; otherwise why it does not.
   */
  public static String entryPointObjection(String source, String entryPoint)
  {
    ValidationReport report = validate(source, Set.of(entryPoint));
    if (!report.syntaxOk())
    {
      return "its source is invalid" + (report.errorLine() != null ? " (line " + report.errorLine() + ")" : "");
    }
    if (!report.availableEntryPoints().contains(entryPoint))
    {
      return "it does not define " + entryPoint + "(...)";
    }
    return null;
  }

  /**
   * The outcome of validating a Behavior source.
   *
   * <p>{@link #syntaxOk()} is the hard result the save gate enforces (invalid source cannot be
   * persisted). {@link #ok()} additionally requires every required entry point to be present — the
   * fully-green state the Studio shows, but not a save blocker on its own, so that editing a Behavior
   * still missing an entry point (e.g. a legacy one bound to both a command and an event) is never
   * blocked by an unrelated change.
   */
  public record ValidationReport(
    boolean syntaxOk,
    String errorMessage,
    Integer errorLine,
    Integer errorColumn,
    List<String> availableEntryPoints,
    List<String> requiredEntryPoints,
    List<String> missingEntryPoints)
  {
    /** True only when the source is syntactically valid <i>and</i> defines every required entry point. */
    public boolean ok()
    {
      return syntaxOk && missingEntryPoints.isEmpty();
    }

    public String toJson()
    {
      JsonObjectBuilder builder = Json.createObjectBuilder()
        .add("ok", ok())
        .add("syntaxOk", syntaxOk)
        .add("availableEntryPoints", toArray(availableEntryPoints))
        .add("requiredEntryPoints", toArray(requiredEntryPoints))
        .add("missingEntryPoints", toArray(missingEntryPoints));
      if (!syntaxOk && errorMessage != null)
      {
        JsonObjectBuilder error = Json.createObjectBuilder().add("message", errorMessage);
        if (errorLine != null)
        {
          error.add("line", errorLine);
        }
        if (errorColumn != null)
        {
          error.add("column", errorColumn);
        }
        builder.add("error", error);
      }
      return builder.build().toString();
    }

    private static jakarta.json.JsonArrayBuilder toArray(List<String> values)
    {
      jakarta.json.JsonArrayBuilder array = Json.createArrayBuilder();
      values.forEach(array::add);
      return array;
    }
  }
}
