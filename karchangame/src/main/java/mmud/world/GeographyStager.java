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

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import java.util.regex.Pattern;

import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonObject;
import jakarta.json.JsonReader;
import jakarta.json.JsonValue;

/**
 * Stages and validates a world's geography — {@code data/areas.json} + {@code data/rooms.json} (ADR-0004 §3
 * step 4). Pure and side-effect-free (reads + validates, never writes), so a broken room graph is rejected
 * before the commit step. Validation makes the graph internally consistent: unique area keys and room ids,
 * every room's area declared, every exit a known direction pointing at a known room. Any problem throws
 * {@link WorldLoadException}.
 */
public class GeographyStager
{
  static final String DATA_DIR = "data";
  static final String AREAS_FILE = "areas.json";
  static final String ROOMS_FILE = "rooms.json";

  /** The six canonical exit directions (the {@code mm_rooms} exit columns). */
  static final Set<String> DIRECTIONS = Set.of("north", "south", "east", "west", "up", "down");

  /** A room slug: lowercase kebab-case, a stable world-level identity independent of the DB id. */
  static final Pattern SLUG = Pattern.compile("[a-z0-9]+(?:-[a-z0-9]+)*");

  private static final int AREA_KEY_MAX = 49;
  private static final int ROOM_KEY_MAX = 64;
  private static final int ROOM_TITLE_MAX = 120;

  public StagedGeography stage(Path worldRoot)
  {
    Path dir = worldRoot.resolve(DATA_DIR);
    List<StagedArea> areas = stageAreas(dir.resolve(AREAS_FILE));
    Set<String> areaKeys = new HashSet<>();
    areas.forEach(a -> areaKeys.add(a.area()));
    List<StagedRoom> rooms = stageRooms(dir.resolve(ROOMS_FILE), areaKeys);
    return new StagedGeography(areas, rooms);
  }

  private static List<StagedArea> stageAreas(Path file)
  {
    JsonArray array = readArray(file);
    List<StagedArea> areas = new ArrayList<>();
    Set<String> seen = new HashSet<>();
    for (int i = 0; i < array.size(); i++)
    {
      JsonObject obj = object(array, i, AREAS_FILE);
      String area = requireField(obj, "area", AREAS_FILE, i);
      if (area.length() > AREA_KEY_MAX)
      {
        throw new WorldLoadException(AREAS_FILE + " area '" + area + "' exceeds " + AREA_KEY_MAX + " chars.");
      }
      String shortdesc = requireField(obj, "shortdesc", AREAS_FILE, i);
      String description = requireField(obj, "description", AREAS_FILE, i);
      if (!seen.add(area))
      {
        throw new WorldLoadException(AREAS_FILE + " has a duplicate area key '" + area + "'.");
      }
      areas.add(new StagedArea(area, shortdesc, description, obj.getString("owner", null)));
    }
    if (areas.isEmpty())
    {
      throw new WorldLoadException(AREAS_FILE + " (" + file + ") declares no areas.");
    }
    return areas;
  }

  private static List<StagedRoom> stageRooms(Path file, Set<String> areaKeys)
  {
    JsonArray array = readArray(file);
    List<StagedRoom> rooms = new ArrayList<>();
    Set<String> keys = new HashSet<>();
    // Two-pass: collect slugs first so exits can be validated against the full room set (forward refs ok).
    for (int i = 0; i < array.size(); i++)
    {
      JsonObject obj = object(array, i, ROOMS_FILE);
      String key = requireField(obj, "key", ROOMS_FILE, i);
      if (key.length() > ROOM_KEY_MAX || !SLUG.matcher(key).matches())
      {
        throw new WorldLoadException(ROOMS_FILE + " entry " + i + " has an invalid room key '" + key
          + "' (expected a lowercase kebab-case slug, ≤" + ROOM_KEY_MAX + " chars).");
      }
      if (!keys.add(key))
      {
        throw new WorldLoadException(ROOMS_FILE + " has a duplicate room key '" + key + "'.");
      }
    }
    for (int i = 0; i < array.size(); i++)
    {
      JsonObject obj = array.get(i).asJsonObject();
      String key = obj.getString("key");
      String title = requireField(obj, "title", ROOMS_FILE, i);
      if (title.length() > ROOM_TITLE_MAX)
      {
        throw new WorldLoadException(ROOMS_FILE + " room '" + key + "' title exceeds " + ROOM_TITLE_MAX + " chars.");
      }
      String contents = requireField(obj, "contents", ROOMS_FILE, i);
      String area = requireField(obj, "area", ROOMS_FILE, i);
      if (!areaKeys.contains(area))
      {
        throw new WorldLoadException(ROOMS_FILE + " room '" + key + "' references unknown area '" + area + "'.");
      }
      Map<String, String> exits = stageExits(obj.getJsonObject("exits"), key, keys);
      rooms.add(new StagedRoom(key, title, contents, area, exits, obj.getString("owner", null)));
    }
    if (rooms.isEmpty())
    {
      throw new WorldLoadException(ROOMS_FILE + " (" + file + ") declares no rooms.");
    }
    return rooms;
  }

  private static Map<String, String> stageExits(JsonObject exitsObj, String roomKey, Set<String> roomKeys)
  {
    Map<String, String> exits = new LinkedHashMap<>();
    if (exitsObj == null)
    {
      return exits;
    }
    for (Map.Entry<String, JsonValue> e : exitsObj.entrySet())
    {
      String direction = e.getKey();
      if (!DIRECTIONS.contains(direction))
      {
        throw new WorldLoadException("Room '" + roomKey + "' has an unknown exit direction '" + direction
          + "' (expected one of " + DIRECTIONS + ").");
      }
      if (e.getValue().getValueType() != JsonValue.ValueType.STRING)
      {
        throw new WorldLoadException("Room '" + roomKey + "' exit '" + direction + "' is not a room-slug string.");
      }
      String target = ((jakarta.json.JsonString) e.getValue()).getString();
      if (!roomKeys.contains(target))
      {
        throw new WorldLoadException("Room '" + roomKey + "' exit '" + direction + "' points at unknown room '"
          + target + "'.");
      }
      exits.put(direction, target);
    }
    return exits;
  }

  private static JsonObject object(JsonArray array, int index, String fileName)
  {
    JsonValue value = array.get(index);
    if (value.getValueType() != JsonValue.ValueType.OBJECT)
    {
      throw new WorldLoadException(fileName + " entry " + index + " is not a JSON object.");
    }
    return value.asJsonObject();
  }

  private static String requireField(JsonObject obj, String key, String fileName, int index)
  {
    String value = obj.getString(key, null);
    if (value == null || value.isBlank())
    {
      throw new WorldLoadException(fileName + " entry " + index + " is missing '" + key + "'.");
    }
    return value;
  }

  private static JsonArray readArray(Path file)
  {
    if (!Files.isReadable(file))
    {
      throw new WorldLoadException("Required world file is missing or unreadable: " + file);
    }
    try (InputStream in = Files.newInputStream(file);
         JsonReader reader = Json.createReader(in))
    {
      return reader.readArray();
    }
    catch (WorldLoadException e)
    {
      throw e;
    }
    catch (Exception e)
    {
      throw new WorldLoadException("Could not parse " + file + " as a JSON array.", e);
    }
  }
}
