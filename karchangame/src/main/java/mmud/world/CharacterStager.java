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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import jakarta.json.JsonArray;
import jakarta.json.JsonObject;

/**
 * Stages a world's non-player characters from {@code data/characters.json} (ADR-0004 §3 step 4, 2c.3). Pure:
 * parses and validates, no DB access; throws {@link WorldLoadException} on any problem.
 *
 * <p>Validation: a unique letters-only name (the engine's {@code NAME_REGEXP}, 3–20 chars), a {@code kind}
 * from the closed set {@code bot} / {@code mob} (mapped to the {@code mm_usertable.god} discriminator — a
 * package can never declare a player or an operator), a {@code sex} from the engine's closed {@code Sex}
 * set, a {@code race}, and a {@code room} slug that the staged geography declares.
 */
public class CharacterStager
{
  static final String DATA_DIR = "data";
  static final String CHARACTERS_FILE = "characters.json";

  /** The NPC kinds a package may declare, mapped to {@code mm_usertable.god}. */
  static final Map<String, Integer> KINDS = Map.of("bot", 2, "mob", 3);

  /** The engine's closed set of sexes ({@code mmud.database.enums.Sex.createFromString}). */
  static final Set<String> SEXES = Set.of("male", "female", "other");

  /** {@code RegularExpressions.NAME_REGEXP} plus the entity's 3–20 size bound. */
  static final Pattern NAME = Pattern.compile("[a-zA-Z]{3,20}");

  private static final int TITLE_MAX = 254;
  private static final int RACE_MAX = 50;
  private static final int DESCRIPTOR_MAX = 20;

  public List<StagedCharacter> stage(Path worldRoot, Set<String> roomKeys)
  {
    Path file = worldRoot.resolve(DATA_DIR).resolve(CHARACTERS_FILE);
    JsonArray array = JsonFiles.readArray(file);
    List<StagedCharacter> characters = new ArrayList<>();
    Set<String> names = new HashSet<>();
    for (int i = 0; i < array.size(); i++)
    {
      JsonObject obj = JsonFiles.object(array, i, CHARACTERS_FILE);
      String name = JsonFiles.requireField(obj, "name", CHARACTERS_FILE, i);
      if (!NAME.matcher(name).matches())
      {
        throw new WorldLoadException(CHARACTERS_FILE + " entry " + i + " has an invalid name '" + name
          + "' (expected 3–20 letters).");
      }
      if (!names.add(name.toLowerCase()))
      {
        throw new WorldLoadException(CHARACTERS_FILE + " has a duplicate character name '" + name + "'.");
      }
      String kind = JsonFiles.requireField(obj, "kind", CHARACTERS_FILE, i);
      Integer god = KINDS.get(kind);
      if (god == null)
      {
        throw new WorldLoadException(CHARACTERS_FILE + " character '" + name + "' has an unknown kind '" + kind
          + "' (expected one of " + KINDS.keySet() + ").");
      }
      String room = JsonFiles.requireField(obj, "room", CHARACTERS_FILE, i);
      if (!roomKeys.contains(room))
      {
        throw new WorldLoadException(CHARACTERS_FILE + " character '" + name + "' stands in unknown room '"
          + room + "'.");
      }
      String race = JsonFiles.requireField(obj, "race", CHARACTERS_FILE, i);
      bound(race, RACE_MAX, "race", name);
      String sex = JsonFiles.requireField(obj, "sex", CHARACTERS_FILE, i);
      if (!SEXES.contains(sex))
      {
        throw new WorldLoadException(CHARACTERS_FILE + " character '" + name + "' has an unknown sex '" + sex
          + "' (expected one of " + SEXES + ").");
      }
      String title = JsonFiles.optionalField(obj, "title", CHARACTERS_FILE, i);
      bound(title, TITLE_MAX, "title", name);
      String age = JsonFiles.optionalField(obj, "age", CHARACTERS_FILE, i);
      bound(age, DESCRIPTOR_MAX, "age", name);
      String height = JsonFiles.optionalField(obj, "height", CHARACTERS_FILE, i);
      bound(height, DESCRIPTOR_MAX, "height", name);
      characters.add(new StagedCharacter(name, god, room, title, race, sex, age, height));
    }
    return characters;
  }

  private static void bound(String value, int max, String field, String name)
  {
    if (value != null && value.length() > max)
    {
      throw new WorldLoadException(CHARACTERS_FILE + " character '" + name + "' " + field + " exceeds " + max
        + " chars.");
    }
  }
}
