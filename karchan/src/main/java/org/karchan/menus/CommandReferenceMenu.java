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
package org.karchan.menus;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import mmud.constants.Colours;

import java.util.List;
import java.util.Map;

public class CommandReferenceMenu extends Menu
{

  CommandReferenceMenu(String name, String url)
  {
    super(name, url);
  }

  @Override
  public void setDatamodel(EntityManager entityManager, Map<String, Object> root, Map<String, String[]>
    parameters)
  {
    TypedQuery<String> query = entityManager.createNamedQuery("Help.findAll", String.class);
    List<String> list = query.getResultList();
    root.put("help", list);
    // ADR-0003 Phase 1: the emote vocabulary is World content in the DB, not Java constants. Native queries
    // (PU-agnostic) so this website war needs no dependency on the game's EmoteVocabularyService.
    root.put("adverbs", entityManager.createNativeQuery("SELECT name FROM mm_adverbs ORDER BY name").getResultList());
    root.put("emotions", entityManager.createNativeQuery("SELECT name FROM mm_emotions WHERE targeted = 0 ORDER BY name").getResultList());
    root.put("targetEmotions", entityManager.createNativeQuery("SELECT name FROM mm_emotions WHERE targeted = 1 ORDER BY name").getResultList());
    root.put("colours", Colours.getColours());
  }
}
