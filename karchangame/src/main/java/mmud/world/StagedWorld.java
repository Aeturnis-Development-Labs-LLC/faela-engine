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

/**
 * Everything the stagers produced for one world, handed to the {@link WorldContentCommitter} as a unit so
 * the whole package commits in <b>one</b> transaction (ADR-0004 §3 step 5). Content types the manifest does
 * not declare are {@code null} (vocabulary, geography) or empty (the lists) — and are then neither staged nor
 * committed: the inventory means what it says.
 *
 * @param vocabulary the emote vocabulary, or {@code null} for a package that does not manage vocabulary.
 * @param geography  areas + rooms + exits, or {@code null} for a world without {@code geography}.
 * @param characters NPCs; empty when not declared.
 * @param items      item definitions (+ placements); empty when not declared.
 * @param behaviors  Behaviors + command bindings; empty when not declared.
 * @param boards     message boards (seed-if-absent); empty when not declared.
 * @param pages      wiki pages (seed-if-absent); empty when not declared.
 */
public record StagedWorld(StagedVocabulary vocabulary, StagedGeography geography,
                          List<StagedCharacter> characters, List<StagedItem> items,
                          List<StagedBehavior> behaviors, List<StagedBoard> boards, List<StagedPage> pages)
{
  /** A world carrying (optionally) vocabulary and geography — the 2b/2c.2 shape. */
  public static StagedWorld of(StagedVocabulary vocabulary, StagedGeography geography)
  {
    return new StagedWorld(vocabulary, geography, List.of(), List.of(), List.of(), List.of(), List.of());
  }
}
