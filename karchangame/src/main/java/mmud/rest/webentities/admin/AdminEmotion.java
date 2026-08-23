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
import mmud.database.entities.game.Emotion;

/**
 * Deputy-editable emote vocabulary (ADR-0003 Phase 1) — see {@link Emotion}. World content, authored through
 * the normal admin surface; a save triggers an atomic {@code EmoteVocabularyService.reload()}.
 */
public class AdminEmotion
{
  public static final String GET_QUERY = "select json_object("
    + "\"name\", name, "
    + "\"firstPersonPhrase\", first_person_phrase, "
    + "\"thirdPersonPhrase\", third_person_phrase, "
    + "\"targeted\", if(targeted, cast(true as json), cast(false as json))) "
    + "from mm_emotions r "
    + "order by r.name";

  public String name;
  public String firstPersonPhrase;
  public String thirdPersonPhrase;
  public boolean targeted;

  public AdminEmotion()
  {
    // empty constructor, for creating from scratch.
  }

  public AdminEmotion(Emotion emotion)
  {
    name = emotion.getName();
    firstPersonPhrase = emotion.getFirstPersonPhrase();
    thirdPersonPhrase = emotion.getThirdPersonPhrase();
    targeted = emotion.isTargeted();
  }

  public String toJson()
  {
    return JsonUtils.toJson(this);
  }

  public static AdminEmotion fromJson(String json)
  {
    return JsonUtils.fromJson(json, AdminEmotion.class);
  }
}
