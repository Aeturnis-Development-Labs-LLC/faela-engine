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

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonObject;
import jakarta.json.JsonReader;
import jakarta.json.JsonValue;

/**
 * Shared file/JSON plumbing for the content stagers (ADR-0004 §3 step 4). Every stager reads "a JSON array of
 * objects" and reports problems as {@link WorldLoadException}s that name the file and entry, so the helpers
 * live here rather than in each stager. Pure: no DB access.
 */
final class JsonFiles
{
  private JsonFiles()
  {
  }

  static JsonArray readArray(Path file)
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

  static String readText(Path file)
  {
    if (!Files.isReadable(file))
    {
      throw new WorldLoadException("Required world file is missing or unreadable: " + file);
    }
    try
    {
      return Files.readString(file, StandardCharsets.UTF_8);
    }
    catch (IOException e)
    {
      throw new WorldLoadException("Could not read " + file + ".", e);
    }
  }

  static JsonObject object(JsonArray array, int index, String fileName)
  {
    JsonValue value = array.get(index);
    if (value.getValueType() != JsonValue.ValueType.OBJECT)
    {
      throw new WorldLoadException(fileName + " entry " + index + " is not a JSON object.");
    }
    return value.asJsonObject();
  }

  static String requireField(JsonObject obj, String key, String fileName, int index)
  {
    String value = optionalField(obj, key, fileName, index);
    if (value == null || value.isBlank())
    {
      throw new WorldLoadException(fileName + " entry " + index + " is missing '" + key + "'.");
    }
    return value;
  }

  /** A string field that may be absent; present-but-not-a-string is an error, not silently null. */
  static String optionalField(JsonObject obj, String key, String fileName, int index)
  {
    JsonValue value = obj.get(key);
    if (value == null || value.getValueType() == JsonValue.ValueType.NULL)
    {
      return null;
    }
    if (value.getValueType() != JsonValue.ValueType.STRING)
    {
      throw new WorldLoadException(fileName + " entry " + index + " field '" + key + "' is not a string.");
    }
    return obj.getString(key);
  }

  static boolean booleanField(JsonObject obj, String key, boolean defaultValue, String fileName, int index)
  {
    JsonValue value = obj.get(key);
    if (value == null)
    {
      return defaultValue;
    }
    if (value.getValueType() == JsonValue.ValueType.TRUE)
    {
      return true;
    }
    if (value.getValueType() == JsonValue.ValueType.FALSE)
    {
      return false;
    }
    throw new WorldLoadException(fileName + " entry " + index + " field '" + key + "' is not a boolean.");
  }

  static int intField(JsonObject obj, String key, int defaultValue, String fileName, int index)
  {
    JsonValue value = obj.get(key);
    if (value == null)
    {
      return defaultValue;
    }
    if (value.getValueType() != JsonValue.ValueType.NUMBER)
    {
      throw new WorldLoadException(fileName + " entry " + index + " field '" + key + "' is not a number.");
    }
    return obj.getInt(key);
  }
}
