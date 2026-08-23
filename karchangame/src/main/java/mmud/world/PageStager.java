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
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import jakarta.json.JsonArray;
import jakarta.json.JsonObject;

/**
 * Stages a world's wiki pages from {@code data/pages.json} (ADR-0004 §3 step 4, 2c.4). Pure: parses and
 * validates, no DB access; throws {@link WorldLoadException} on any problem. Validation: unique non-blank
 * {@code title} (≤ 200), non-blank {@code author} (≤ 100) and {@code content}, and a {@code parent} that is
 * either absent or another staged title. <b>Forward references are allowed</b> (a child may be declared before
 * its parent) and <b>parent cycles are refused</b>; the returned list is in <b>parent-before-child order</b>, so
 * the committer can insert it as-is against the {@code wikipages.parentTitle → title} foreign key (2c.4 review).
 */
public class PageStager
{
  static final String DATA_DIR = "data";
  static final String PAGES_FILE = "pages.json";

  private static final int TITLE_MAX = 200;
  private static final int AUTHOR_MAX = 100;

  public List<StagedPage> stage(Path worldRoot)
  {
    JsonArray array = JsonFiles.readArray(worldRoot.resolve(DATA_DIR).resolve(PAGES_FILE));
    Set<String> titles = new HashSet<>();
    for (int i = 0; i < array.size(); i++)
    {
      String title = JsonFiles.requireField(JsonFiles.object(array, i, PAGES_FILE), "title", PAGES_FILE, i);
      if (title.length() > TITLE_MAX)
      {
        throw new WorldLoadException(PAGES_FILE + " page '" + title + "' title exceeds " + TITLE_MAX + " chars.");
      }
      if (!titles.add(title))
      {
        throw new WorldLoadException(PAGES_FILE + " has a duplicate page title '" + title + "'.");
      }
    }
    List<StagedPage> pages = new ArrayList<>();
    for (int i = 0; i < array.size(); i++)
    {
      JsonObject obj = array.get(i).asJsonObject();
      String title = obj.getString("title");
      String author = JsonFiles.requireField(obj, "author", PAGES_FILE, i);
      if (author.length() > AUTHOR_MAX)
      {
        throw new WorldLoadException(PAGES_FILE + " page '" + title + "' author exceeds " + AUTHOR_MAX + " chars.");
      }
      String content = JsonFiles.requireField(obj, "content", PAGES_FILE, i);
      String parent = JsonFiles.optionalField(obj, "parent", PAGES_FILE, i);
      if (parent != null && (parent.equals(title) || !titles.contains(parent)))
      {
        throw new WorldLoadException(PAGES_FILE + " page '" + title + "' has parent '" + parent
          + "', which is " + (parent.equals(title) ? "itself" : "not a declared page") + ".");
      }
      boolean administration = JsonFiles.booleanField(obj, "administration", false, PAGES_FILE, i);
      pages.add(new StagedPage(title, author, content, parent, administration));
    }
    return parentsFirst(pages);
  }

  /**
   * Order pages so every parent precedes its children (stable: declaration order otherwise), refusing any cycle.
   * Every parent is a declared page (validated above), so walking up always terminates in a root or a cycle.
   */
  static List<StagedPage> parentsFirst(List<StagedPage> pages)
  {
    Map<String, StagedPage> byTitle = new LinkedHashMap<>();
    pages.forEach(p -> byTitle.put(p.title(), p));
    Set<String> emitted = new LinkedHashSet<>();
    for (StagedPage page : pages)
    {
      // The chain from this page up to its root (child first); meeting a title twice on the way is a cycle.
      List<StagedPage> chain = new ArrayList<>();
      Set<String> onPath = new HashSet<>();
      for (StagedPage p = page; p != null && !emitted.contains(p.title());
           p = p.parent() == null ? null : byTitle.get(p.parent()))
      {
        if (!onPath.add(p.title()))
        {
          throw new WorldLoadException(PAGES_FILE + " has a parent cycle through page '" + p.title()
            + "'; a page tree must be installable parents-first.");
        }
        chain.add(p);
      }
      for (int i = chain.size() - 1; i >= 0; i--)
      {
        emitted.add(chain.get(i).title());
      }
    }
    List<StagedPage> ordered = new ArrayList<>();
    emitted.forEach(t -> ordered.add(byTitle.get(t)));
    return ordered;
  }
}
