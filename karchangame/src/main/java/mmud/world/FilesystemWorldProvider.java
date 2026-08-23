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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonObject;
import jakarta.json.JsonReader;
import jakarta.json.JsonString;
import jakarta.json.JsonValue;

import org.eclipse.microprofile.config.inject.ConfigProperty;

/**
 * The default {@link WorldProvider}: locates a world on the local filesystem when {@code faela.world.path}
 * (env {@code FAELA_WORLD_PATH}) points at a {@code world/} directory, else locates <b>nothing</b> (ADR-0004
 * §3). No configured path is the world-empty default — the public engine ships without one, so
 * {@code WorldState} starts {@code NOT_LOADED}. A path that is set but whose {@code world.json} is
 * missing/malformed is a <i>broken</i> world, not an absent one: it throws {@link WorldLoadException} so the
 * engine reports {@code LOAD_FAILED} rather than masquerading as world-empty.
 *
 * <p>The world tree is Tier-W content mounted at runtime, off the engine build path (ADR-0004 Inv. 10).
 */
@ApplicationScoped
public class FilesystemWorldProvider implements WorldProvider
{
  static final String MANIFEST_FILE = "world.json";

  @Inject
  @ConfigProperty(name = "faela.world.path")
  Optional<String> worldPath; // package-private for the provider test

  @Override
  public Optional<LocatedWorld> locate()
  {
    if (worldPath.isEmpty() || worldPath.get().isBlank())
    {
      return Optional.empty();
    }
    Path root = Path.of(worldPath.get().trim());
    Path manifestFile = root.resolve(MANIFEST_FILE);
    if (!Files.isReadable(manifestFile))
    {
      throw new WorldLoadException("faela.world.path is set to '" + root + "' but no readable "
        + MANIFEST_FILE + " was found there.");
    }
    WorldManifest manifest = parseManifest(manifestFile);
    return Optional.of(new LocatedWorld(manifest, root));
  }

  private static WorldManifest parseManifest(Path manifestFile)
  {
    try (InputStream in = Files.newInputStream(manifestFile);
         JsonReader reader = Json.createReader(in))
    {
      JsonObject root = reader.readObject();
      String worldId = requireString(root, "worldId", manifestFile);
      String contentVersion = requireString(root, "contentVersion", manifestFile);

      JsonObject requiresObj = root.getJsonObject("requires");
      if (requiresObj == null)
      {
        throw new WorldLoadException(MANIFEST_FILE + " (" + manifestFile + ") is missing 'requires'.");
      }
      int worldContractVersion = requiresObj.getInt("worldContractVersion", -1);
      if (worldContractVersion < 0)
      {
        throw new WorldLoadException(MANIFEST_FILE + " (" + manifestFile
          + ") requires.worldContractVersion is missing or negative.");
      }
      List<Integer> behaviorApiVersions = intList(requiresObj.getJsonArray("behaviorApiVersions"));
      Map<String, String> rulePacks = stringMap(requiresObj.getJsonObject("rulePacks"));
      List<String> inventory = stringList(root.getJsonArray("inventory"));
      // Optional at parse time; the loader requires it iff the inventory declares "geography" (2c.2).
      String spawnRoom = root.getString("spawnRoom", null);

      return new WorldManifest(worldId, contentVersion,
        new WorldManifest.Requires(worldContractVersion, behaviorApiVersions, rulePacks), inventory, spawnRoom);
    }
    catch (WorldLoadException e)
    {
      throw e;
    }
    catch (Exception e)
    {
      throw new WorldLoadException("Could not read " + MANIFEST_FILE + " (" + manifestFile + ").", e);
    }
  }

  private static String requireString(JsonObject obj, String key, Path file)
  {
    String value = obj.getString(key, null);
    if (value == null || value.isBlank())
    {
      throw new WorldLoadException(MANIFEST_FILE + " (" + file + ") is missing '" + key + "'.");
    }
    return value;
  }

  private static List<Integer> intList(JsonArray array)
  {
    List<Integer> result = new ArrayList<>();
    if (array != null)
    {
      for (JsonValue v : array)
      {
        result.add(((jakarta.json.JsonNumber) v).intValue());
      }
    }
    return result;
  }

  private static List<String> stringList(JsonArray array)
  {
    List<String> result = new ArrayList<>();
    if (array != null)
    {
      for (JsonValue v : array)
      {
        result.add(((JsonString) v).getString());
      }
    }
    return result;
  }

  private static Map<String, String> stringMap(JsonObject obj)
  {
    Map<String, String> result = new LinkedHashMap<>();
    if (obj != null)
    {
      for (Map.Entry<String, JsonValue> e : obj.entrySet())
      {
        result.put(e.getKey(), ((JsonString) e.getValue()).getString());
      }
    }
    return result;
  }
}
