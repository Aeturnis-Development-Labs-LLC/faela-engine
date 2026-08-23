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
import java.util.regex.Pattern;

import jakarta.json.JsonArray;
import jakarta.json.JsonObject;

/**
 * Stages a world's items from {@code data/items.json} (ADR-0004 §3 step 4, 2c.3): one entry = one item
 * definition, optionally placed once in a room. Pure: parses and validates, no DB access; throws
 * {@link WorldLoadException} on any problem.
 *
 * <p>Validation: a unique slug {@code key} (the definition identity, persisted as {@code mm_items.slug}),
 * a single-word {@code name} (the engine matches the <i>last typed word</i> against it), adjectives that are
 * plain words (each typed prefix word must be one of them), non-blank {@code title}/{@code description}, a
 * non-negative {@code weight}, and — when placed — a {@code room} slug the staged geography declares.
 */
public class ItemStager
{
  static final String DATA_DIR = "data";
  static final String ITEMS_FILE = "items.json";

  /** A single lowercase word: the noun the player types, so it must not contain spaces or punctuation. */
  static final Pattern WORD = Pattern.compile("[a-z]+");

  /** Adjectives: lowercase words separated by single spaces or commas (the engine splits on both). */
  static final Pattern ADJECTIVES = Pattern.compile("(?:[a-z]+(?:[ ,][a-z]+)*)?");

  private static final int KEY_MAX = 64;
  private static final int NAME_MAX = 255;
  private static final int ADJECTIVES_MAX = 255;
  private static final int TITLE_MAX = 255;

  public List<StagedItem> stage(Path worldRoot, Set<String> roomKeys)
  {
    Path file = worldRoot.resolve(DATA_DIR).resolve(ITEMS_FILE);
    JsonArray array = JsonFiles.readArray(file);
    List<StagedItem> items = new ArrayList<>();
    Set<String> keys = new HashSet<>();
    for (int i = 0; i < array.size(); i++)
    {
      JsonObject obj = JsonFiles.object(array, i, ITEMS_FILE);
      String key = JsonFiles.requireField(obj, "key", ITEMS_FILE, i);
      if (key.length() > KEY_MAX || !GeographyStager.SLUG.matcher(key).matches())
      {
        throw new WorldLoadException(ITEMS_FILE + " entry " + i + " has an invalid item key '" + key
          + "' (expected a lowercase kebab-case slug, ≤" + KEY_MAX + " chars).");
      }
      if (!keys.add(key))
      {
        throw new WorldLoadException(ITEMS_FILE + " has a duplicate item key '" + key + "'.");
      }
      String name = JsonFiles.requireField(obj, "name", ITEMS_FILE, i);
      if (name.length() > NAME_MAX || !WORD.matcher(name).matches())
      {
        throw new WorldLoadException(ITEMS_FILE + " item '" + key + "' has an invalid name '" + name
          + "' (expected a single lowercase word — the noun the player types).");
      }
      String adjectives = JsonFiles.optionalField(obj, "adjectives", ITEMS_FILE, i);
      adjectives = adjectives == null ? "" : adjectives.trim();
      if (adjectives.length() > ADJECTIVES_MAX || !ADJECTIVES.matcher(adjectives).matches())
      {
        throw new WorldLoadException(ITEMS_FILE + " item '" + key + "' has invalid adjectives '" + adjectives
          + "' (expected lowercase words separated by spaces or commas).");
      }
      String title = JsonFiles.requireField(obj, "title", ITEMS_FILE, i);
      if (title.length() > TITLE_MAX)
      {
        throw new WorldLoadException(ITEMS_FILE + " item '" + key + "' title exceeds " + TITLE_MAX + " chars.");
      }
      String description = JsonFiles.requireField(obj, "description", ITEMS_FILE, i);
      String room = JsonFiles.optionalField(obj, "room", ITEMS_FILE, i);
      if (room != null && !roomKeys.contains(room))
      {
        throw new WorldLoadException(ITEMS_FILE + " item '" + key + "' is placed in unknown room '" + room + "'.");
      }
      boolean getable = JsonFiles.booleanField(obj, "getable", true, ITEMS_FILE, i);
      boolean dropable = JsonFiles.booleanField(obj, "dropable", true, ITEMS_FILE, i);
      int weight = JsonFiles.intField(obj, "weight", 1, ITEMS_FILE, i);
      if (weight < 0)
      {
        throw new WorldLoadException(ITEMS_FILE + " item '" + key + "' has a negative weight.");
      }
      items.add(new StagedItem(key, name, adjectives, title, description, room, getable, dropable, weight));
    }
    return items;
  }
}
