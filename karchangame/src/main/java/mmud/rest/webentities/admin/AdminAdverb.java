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
package mmud.rest.webentities.admin;

import mmud.JsonUtils;
import mmud.database.entities.game.Adverb;

/**
 * Deputy-editable adverb vocabulary (ADR-0003 Phase 1) — see {@link Adverb}. World content; a save triggers
 * an atomic {@code EmoteVocabularyService.reload()}.
 */
public class AdminAdverb
{
  public static final String GET_QUERY = "select json_object(\"name\", name) "
    + "from mm_adverbs r "
    + "order by r.name";

  public String name;

  public AdminAdverb()
  {
    // empty constructor, for creating from scratch.
  }

  public AdminAdverb(Adverb adverb)
  {
    name = adverb.getName();
  }

  public String toJson()
  {
    return JsonUtils.toJson(this);
  }

  public static AdminAdverb fromJson(String json)
  {
    return JsonUtils.fromJson(json, AdminAdverb.class);
  }
}
