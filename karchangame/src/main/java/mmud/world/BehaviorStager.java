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

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

import jakarta.json.JsonArray;
import jakarta.json.JsonObject;
import jakarta.json.JsonValue;

import mmud.scripting.BehaviorValidator;

/**
 * Stages a world's Behaviors from {@code behaviors/behaviors.json} + the script files it names (ADR-0004 §3
 * step 4, 2c.3). Pure: parses and validates, no DB access; throws {@link WorldLoadException} on any problem.
 *
 * <p>Validation is the same gate the Behavior Studio applies at save time (A4.4a, via
 * {@link BehaviorValidator}), plus the package-level checks: the {@code apiVersion} must be one the manifest
 * declares in {@code requires.behaviorApiVersions} (ADR-0004 Inv. 6 — the world said what ABIs it needs; a
 * Behavior outside that set is a packaging error), the source must be syntactically valid and define the
 * entry point for that ABI ({@code execute} for v2), every command must be a compilable whole-line regex, and
 * a room-scoped command must name a staged room.
 *
 * <p>Scope (2c.3): command-bound Behaviors only — the minimal loading the conformance world's single
 * Behavior needs. Scheduled events and other triggers are 2d+.
 */
public class BehaviorStager
{
  static final String BEHAVIORS_DIR = "behaviors";
  static final String BEHAVIORS_FILE = "behaviors.json";

  /** Behavior names: the {@code mm_methods} key; also stored in revision rows (≤52). */
  static final Pattern NAME = Pattern.compile("[A-Za-z0-9][A-Za-z0-9_-]{0,51}");

  /** Entry point per Behavior ABI (ADR-0001): v2 is {@code execute(ctx)}. v1 is not loadable from a package. */
  static final String V2_ENTRY_POINT = "execute";

  private static final int COMMAND_MAX = 255;

  /**
   * @param worldRoot          the world directory.
   * @param roomKeys           the staged room slugs (for room-scoped commands).
   * @param declaredApiVersions the manifest's {@code requires.behaviorApiVersions}; every Behavior must use one.
   */
  public List<StagedBehavior> stage(Path worldRoot, Set<String> roomKeys, Collection<Integer> declaredApiVersions)
  {
    Path dir = worldRoot.resolve(BEHAVIORS_DIR);
    JsonArray array = JsonFiles.readArray(dir.resolve(BEHAVIORS_FILE));
    List<StagedBehavior> behaviors = new ArrayList<>();
    Set<String> names = new HashSet<>();
    for (int i = 0; i < array.size(); i++)
    {
      JsonObject obj = JsonFiles.object(array, i, BEHAVIORS_FILE);
      String name = JsonFiles.requireField(obj, "name", BEHAVIORS_FILE, i);
      if (!NAME.matcher(name).matches())
      {
        throw new WorldLoadException(BEHAVIORS_FILE + " entry " + i + " has an invalid Behavior name '" + name
          + "' (letters, digits, '_' or '-', ≤52 chars).");
      }
      if (!names.add(name))
      {
        throw new WorldLoadException(BEHAVIORS_FILE + " has a duplicate Behavior name '" + name + "'.");
      }
      int apiVersion = JsonFiles.intField(obj, "apiVersion", -1, BEHAVIORS_FILE, i);
      if (apiVersion < 0)
      {
        throw new WorldLoadException(BEHAVIORS_FILE + " Behavior '" + name + "' is missing 'apiVersion'.");
      }
      if (declaredApiVersions == null || !declaredApiVersions.contains(apiVersion))
      {
        throw new WorldLoadException(BEHAVIORS_FILE + " Behavior '" + name + "' targets apiVersion " + apiVersion
          + ", which the manifest does not declare in requires.behaviorApiVersions.");
      }
      if (apiVersion != 2)
      {
        throw new WorldLoadException(BEHAVIORS_FILE + " Behavior '" + name + "' targets apiVersion " + apiVersion
          + "; a packaged world may only carry v2 (execute(ctx)) Behaviors.");
      }
      String sourceFile = JsonFiles.requireField(obj, "source", BEHAVIORS_FILE, i);
      Path sourcePath = dir.resolve(sourceFile).normalize();
      if (!sourcePath.startsWith(dir.normalize()))
      {
        throw new WorldLoadException(BEHAVIORS_FILE + " Behavior '" + name + "' source '" + sourceFile
          + "' escapes the behaviors directory.");
      }
      String source = JsonFiles.readText(sourcePath);
      BehaviorValidator.ValidationReport report = BehaviorValidator.validate(source, Set.of(V2_ENTRY_POINT));
      if (!report.syntaxOk())
      {
        throw new WorldLoadException(BEHAVIORS_FILE + " Behavior '" + name + "' (" + sourceFile
          + ") is not valid JavaScript: " + report.errorMessage()
          + (report.errorLine() != null ? " (line " + report.errorLine() + ")" : ""));
      }
      if (!report.ok())
      {
        throw new WorldLoadException(BEHAVIORS_FILE + " Behavior '" + name + "' (" + sourceFile
          + ") does not define " + V2_ENTRY_POINT + "(ctx).");
      }
      List<StagedBehavior.Command> commands = stageCommands(obj, name, roomKeys);
      behaviors.add(new StagedBehavior(name, apiVersion, source, commands));
    }
    return behaviors;
  }

  private static List<StagedBehavior.Command> stageCommands(JsonObject obj, String name, Set<String> roomKeys)
  {
    JsonValue value = obj.get("commands");
    if (value == null || value.getValueType() != JsonValue.ValueType.ARRAY || value.asJsonArray().isEmpty())
    {
      throw new WorldLoadException(BEHAVIORS_FILE + " Behavior '" + name
        + "' declares no commands (a packaged Behavior must be bound to at least one command).");
    }
    JsonArray array = value.asJsonArray();
    List<StagedBehavior.Command> commands = new ArrayList<>();
    for (int i = 0; i < array.size(); i++)
    {
      JsonObject c = JsonFiles.object(array, i, BEHAVIORS_FILE + " (" + name + ".commands)");
      String command = JsonFiles.requireField(c, "command", BEHAVIORS_FILE, i);
      if (command.length() > COMMAND_MAX)
      {
        throw new WorldLoadException(BEHAVIORS_FILE + " Behavior '" + name + "' command exceeds " + COMMAND_MAX
          + " chars.");
      }
      try
      {
        Pattern.compile(command);
      }
      catch (PatternSyntaxException e)
      {
        throw new WorldLoadException(BEHAVIORS_FILE + " Behavior '" + name + "' command '" + command
          + "' is not a valid regular expression: " + e.getDescription());
      }
      String room = JsonFiles.optionalField(c, "room", BEHAVIORS_FILE, i);
      if (room != null && !roomKeys.contains(room))
      {
        throw new WorldLoadException(BEHAVIORS_FILE + " Behavior '" + name + "' command '" + command
          + "' is scoped to unknown room '" + room + "'.");
      }
      commands.add(new StagedBehavior.Command(command, room));
    }
    return commands;
  }
}
