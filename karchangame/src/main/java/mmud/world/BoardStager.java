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
import java.util.Set;

import jakarta.json.JsonArray;
import jakarta.json.JsonObject;

/**
 * Stages a world's message boards from {@code data/boards.json} (ADR-0004 §3 step 4, 2c.4). Pure: parses and
 * validates, no DB access; throws {@link WorldLoadException} on any problem. Validation: a unique non-blank
 * {@code name} (≤ 80), a non-blank {@code description}, and a {@code room} slug the staged geography declares.
 */
public class BoardStager
{
  static final String DATA_DIR = "data";
  static final String BOARDS_FILE = "boards.json";

  private static final int NAME_MAX = 80;

  public List<StagedBoard> stage(Path worldRoot, Set<String> roomKeys)
  {
    JsonArray array = JsonFiles.readArray(worldRoot.resolve(DATA_DIR).resolve(BOARDS_FILE));
    List<StagedBoard> boards = new ArrayList<>();
    Set<String> names = new HashSet<>();
    for (int i = 0; i < array.size(); i++)
    {
      JsonObject obj = JsonFiles.object(array, i, BOARDS_FILE);
      String name = JsonFiles.requireField(obj, "name", BOARDS_FILE, i);
      if (name.length() > NAME_MAX)
      {
        throw new WorldLoadException(BOARDS_FILE + " board '" + name + "' name exceeds " + NAME_MAX + " chars.");
      }
      if (!names.add(name.toLowerCase()))
      {
        throw new WorldLoadException(BOARDS_FILE + " has a duplicate board name '" + name + "'.");
      }
      String description = JsonFiles.requireField(obj, "description", BOARDS_FILE, i);
      String room = JsonFiles.requireField(obj, "room", BOARDS_FILE, i);
      if (!roomKeys.contains(room))
      {
        throw new WorldLoadException(BOARDS_FILE + " board '" + name + "' hangs in unknown room '" + room + "'.");
      }
      boards.add(new StagedBoard(name, description, room));
    }
    return boards;
  }
}
