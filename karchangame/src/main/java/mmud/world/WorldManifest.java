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

import java.util.List;
import java.util.Map;

/**
 * A world's identity and requirements (ADR-0004 §2). The compatibility surface is deliberately <b>its own</b>
 * — {@code worldContractVersion} (this ADR's engine↔world interface) + the Behavior {@code apiVersion}s the
 * world's scripts need + required rule-packs — so the Behavior ABI never doubles as the whole engine/world
 * interface version (ADR-0004 blocker 1). {@code contentVersion} is the packaged <b>baseline</b>; runtime
 * authoring diverges from it as tracked in {@link InstalledWorld}, it does not rewrite it.
 *
 * @param worldId        stable identity, e.g. {@code "faela"}.
 * @param contentVersion the packaged baseline version installed.
 * @param requires       what the world needs of the engine.
 * @param inventory      which content types this world carries (e.g. {@code ["geography","vocabulary",...]}).
 * @param spawnRoom      the room <b>slug</b> new characters spawn in — a world policy (2c.2), replacing the
 *                       compiled {@code Room.STARTERS_ROOM}. Required when {@code inventory} carries
 *                       {@code "geography"}; {@code null} for a world that ships no geography.
 */
public record WorldManifest(
  String worldId,
  String contentVersion,
  Requires requires,
  List<String> inventory,
  String spawnRoom)
{
  /**
   * The engine capabilities a world depends on.
   *
   * @param worldContractVersion the engine↔world loader-interface version this world targets (ADR-0004).
   * @param behaviorApiVersions  the Behavior ABIs the world's scripts require (ADR-0001), e.g. {@code [2]}.
   * @param rulePacks            required R-packs and minimum versions, e.g. {@code {"guilds":">=1"}}.
   */
  public record Requires(
    int worldContractVersion,
    List<Integer> behaviorApiVersions,
    Map<String, String> rulePacks)
  {
  }
}
