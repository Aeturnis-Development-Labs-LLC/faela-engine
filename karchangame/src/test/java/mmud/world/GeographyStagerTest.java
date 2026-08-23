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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;

import org.testng.annotations.Test;

/**
 * ADR-0004 §3 step 4 (2c.1): geography staging is pure and validating — a broken room graph is rejected in
 * memory before any DB write. Covers the cross-reference rules the loader relies on (areas, room ids, exits).
 */
public class GeographyStagerTest
{
  private final GeographyStager stager = new GeographyStager();

  private static Path worldWith(String areasJson, String roomsJson) throws Exception
  {
    Path root = Files.createTempDirectory("world-geo-test");
    Path data = Files.createDirectories(root.resolve("data"));
    Files.writeString(data.resolve("areas.json"), areasJson);
    Files.writeString(data.resolve("rooms.json"), roomsJson);
    return root;
  }

  private static final String TWO_ROOMS =
    "[{\"key\":\"nexus\",\"title\":\"The Nexus\",\"contents\":\"A grey room.\",\"area\":\"Karchan\","
      + "\"exits\":{\"east\":\"corridor\"}},"
      + "{\"key\":\"corridor\",\"title\":\"A Corridor\",\"contents\":\"A hallway.\",\"area\":\"Karchan\","
      + "\"exits\":{\"west\":\"nexus\"}}]";
  private static final String ONE_AREA =
    "[{\"area\":\"Karchan\",\"shortdesc\":\"Faela\",\"description\":\"The dev world.\"}]";

  @Test
  public void aWellFormedGeographyStages() throws Exception
  {
    StagedGeography geo = stager.stage(worldWith(ONE_AREA, TWO_ROOMS));

    assertThat(geo.areas()).hasSize(1);
    assertThat(geo.rooms()).hasSize(2);
    assertThat(geo.areas().get(0).owner()).isNull(); // owner optional -> null, no operator reference
    assertThat(geo.rooms().get(0).key()).isEqualTo("nexus");
    assertThat(geo.rooms().get(0).exits()).containsEntry("east", "corridor");
    assertThat(geo.rooms().get(1).exits()).containsEntry("west", "nexus");
  }

  @Test
  public void aRoomInAnUnknownAreaIsRejected() throws Exception
  {
    Path root = worldWith(ONE_AREA,
      "[{\"key\":\"nowhere\",\"title\":\"Nowhere\",\"contents\":\"x\",\"area\":\"Atlantis\",\"exits\":{}}]");

    assertThatThrownBy(() -> stager.stage(root))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("unknown area 'Atlantis'");
  }

  @Test
  public void anExitToAnUnknownRoomIsRejected() throws Exception
  {
    Path root = worldWith(ONE_AREA,
      "[{\"key\":\"nexus\",\"title\":\"Nexus\",\"contents\":\"x\",\"area\":\"Karchan\",\"exits\":{\"east\":\"void\"}}]");

    assertThatThrownBy(() -> stager.stage(root))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("unknown room 'void'");
  }

  @Test
  public void anUnknownExitDirectionIsRejected() throws Exception
  {
    Path root = worldWith(ONE_AREA,
      "[{\"key\":\"nexus\",\"title\":\"Nexus\",\"contents\":\"x\",\"area\":\"Karchan\",\"exits\":{\"sideways\":\"nexus\"}}]");

    assertThatThrownBy(() -> stager.stage(root))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("unknown exit direction 'sideways'");
  }

  @Test
  public void aDuplicateRoomKeyIsRejected() throws Exception
  {
    Path root = worldWith(ONE_AREA,
      "[{\"key\":\"nexus\",\"title\":\"A\",\"contents\":\"x\",\"area\":\"Karchan\",\"exits\":{}},"
        + "{\"key\":\"nexus\",\"title\":\"B\",\"contents\":\"y\",\"area\":\"Karchan\",\"exits\":{}}]");

    assertThatThrownBy(() -> stager.stage(root))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("duplicate room key 'nexus'");
  }

  @Test
  public void anInvalidRoomSlugIsRejected() throws Exception
  {
    Path root = worldWith(ONE_AREA,
      "[{\"key\":\"The Nexus\",\"title\":\"A\",\"contents\":\"x\",\"area\":\"Karchan\",\"exits\":{}}]");

    assertThatThrownBy(() -> stager.stage(root))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("invalid room key");
  }

  @Test
  public void aDuplicateAreaKeyIsRejected() throws Exception
  {
    Path root = worldWith(
      "[{\"area\":\"Karchan\",\"shortdesc\":\"Faela\",\"description\":\"d\"},"
        + "{\"area\":\"Karchan\",\"shortdesc\":\"Other\",\"description\":\"d\"}]",
      TWO_ROOMS);

    assertThatThrownBy(() -> stager.stage(root))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("duplicate area key 'Karchan'");
  }

  @Test
  public void aMissingRoomsFileIsRejected() throws Exception
  {
    Path root = Files.createTempDirectory("world-geo-empty");
    Files.createDirectories(root.resolve("data"));
    Files.writeString(root.resolve("data").resolve("areas.json"), ONE_AREA);

    assertThatThrownBy(() -> stager.stage(root))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("missing or unreadable");
  }
}
