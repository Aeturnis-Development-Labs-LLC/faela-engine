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
import java.util.List;
import java.util.Locale;
import java.util.Set;

import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonObject;
import jakarta.json.JsonReader;
import jakarta.json.JsonString;
import jakarta.json.JsonValue;

/**
 * Stages and validates a world's emote vocabulary from {@code vocabulary/emotions.json} +
 * {@code vocabulary/adverbs.json} (ADR-0004 §3 step 4). Pure and side-effect-free: it reads and validates,
 * producing a {@link StagedVocabulary}, and never writes to the database — so a malformed world is rejected
 * before the commit step, never half-installed. Any structural problem throws {@link WorldLoadException}.
 */
public class VocabularyStager
{
  static final String VOCABULARY_DIR = "vocabulary";
  static final String EMOTIONS_FILE = "emotions.json";
  static final String ADVERBS_FILE = "adverbs.json";

  /**
   * Read + validate the vocabulary under {@code worldRoot/vocabulary/}. Both files are required (a world that
   * declares the {@code vocabulary} inventory must carry them). Validation: non-blank names/phrases, a
   * {@code targeted} boolean, and no duplicate emotion or adverb names (case-insensitive) — a duplicate would
   * make the runtime lookup order-dependent.
   */
  public StagedVocabulary stage(Path worldRoot)
  {
    Path dir = worldRoot.resolve(VOCABULARY_DIR);
    List<StagedVocabulary.Emotion> emotions = stageEmotions(dir.resolve(EMOTIONS_FILE));
    List<String> adverbs = stageAdverbs(dir.resolve(ADVERBS_FILE));
    return new StagedVocabulary(emotions, adverbs);
  }

  private static List<StagedVocabulary.Emotion> stageEmotions(Path file)
  {
    JsonArray array = readArray(file);
    List<StagedVocabulary.Emotion> emotions = new ArrayList<>();
    Set<String> seen = new HashSet<>();
    for (int i = 0; i < array.size(); i++)
    {
      JsonValue value = array.get(i);
      if (value.getValueType() != JsonValue.ValueType.OBJECT)
      {
        throw new WorldLoadException(EMOTIONS_FILE + " entry " + i + " is not a JSON object.");
      }
      JsonObject obj = value.asJsonObject();
      String name = requireField(obj, "name", EMOTIONS_FILE, i);
      String thirdPerson = requireField(obj, "thirdPersonPhrase", EMOTIONS_FILE, i);
      String firstPerson = obj.getString("firstPersonPhrase", null);
      if (firstPerson == null || firstPerson.isBlank())
      {
        firstPerson = name; // default: the rendered first-person phrase equals the typed verb
      }
      if (!obj.containsKey("targeted") || (obj.get("targeted").getValueType() != JsonValue.ValueType.TRUE
          && obj.get("targeted").getValueType() != JsonValue.ValueType.FALSE))
      {
        throw new WorldLoadException(EMOTIONS_FILE + " entry " + i + " ('" + name
          + "') is missing a boolean 'targeted'.");
      }
      boolean targeted = obj.getBoolean("targeted");
      if (!seen.add(name.toLowerCase(Locale.ROOT)))
      {
        throw new WorldLoadException(EMOTIONS_FILE + " has a duplicate emotion name '" + name + "'.");
      }
      emotions.add(new StagedVocabulary.Emotion(name, firstPerson, thirdPerson, targeted));
    }
    if (emotions.isEmpty())
    {
      throw new WorldLoadException(EMOTIONS_FILE + " (" + file + ") declares no emotions.");
    }
    return emotions;
  }

  private static List<String> stageAdverbs(Path file)
  {
    JsonArray array = readArray(file);
    List<String> adverbs = new ArrayList<>();
    Set<String> seen = new HashSet<>();
    for (int i = 0; i < array.size(); i++)
    {
      JsonValue value = array.get(i);
      if (value.getValueType() != JsonValue.ValueType.STRING)
      {
        throw new WorldLoadException(ADVERBS_FILE + " entry " + i + " is not a string.");
      }
      String adverb = ((JsonString) value).getString();
      if (adverb.isBlank())
      {
        throw new WorldLoadException(ADVERBS_FILE + " entry " + i + " is blank.");
      }
      if (!seen.add(adverb.toLowerCase(Locale.ROOT)))
      {
        throw new WorldLoadException(ADVERBS_FILE + " has a duplicate adverb '" + adverb + "'.");
      }
      adverbs.add(adverb);
    }
    return adverbs;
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
