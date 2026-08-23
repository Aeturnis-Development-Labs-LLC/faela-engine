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
package org.karchan.oldpages;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonObject;
import jakarta.json.JsonReader;

/**
 * The engine's <b>book reader</b> (Tier P): a registry of a long-form text in arcs and chapters, served as
 * pages under {@code /pages/}. The book itself — its title, arc labels and intros, chapter titles and prose —
 * is <b>not</b> compiled in: it is read from the deployment's <i>site presentation mount</i>
 * ({@code faela.site.path}/book/book.json + the chapter fragments it names; ADR-0003 coupling ledger #4,
 * M11 Track A2). With no mount there is no book: {@link Book#NONE}, nothing in the navigation, {@code /pages/*}
 * is simply not found. The mount is deployment-trusted content (like the template corpus), which is the only
 * reason a chapter fragment may be emitted unescaped by the page template — never point it at user input.
 */
public final class OldPages
{
  private static final Logger LOGGER = Logger.getLogger(OldPages.class.getName());

  static final String BOOK_FILE = "book.json";

  /** The currently mounted book; replaced once at startup by {@code SitePresentation}. */
  private static volatile Book current = Book.NONE;

  private OldPages()
  {
  }

  public static Book current()
  {
    return current;
  }

  /** Installs the mounted book (startup). Package-private for tests; production calls go through SitePresentation. */
  public static void install(Book book)
  {
    current = book == null ? Book.NONE : book;
  }

  /** A single chapter descriptor. Getter-shaped for the FreeMarker page templates. */
  public static final class Chapter
  {
    private final int number;
    private final String roman;
    private final String title;
    private final String arc;       // grouping key, e.g. "I" / "II" / "III"
    private final String arcLabel;
    private final String file;      // prose fragment, relative to the book directory
    private final String url;       // public URL, e.g. /pages/7.html

    Chapter(int number, String roman, String title, String arc, String arcLabel, String file, String url)
    {
      this.number = number;
      this.roman = roman;
      this.title = title;
      this.arc = arc;
      this.arcLabel = arcLabel;
      this.file = file;
      this.url = url;
    }

    public int getNumber() { return number; }
    public String getRoman() { return roman; }
    public String getTitle() { return title; }
    public String getArc() { return arc; }
    public String getArcLabel() { return arcLabel; }
    public String getFile() { return file; }
    public String getUrl() { return url; }
  }

  /** An arc: a labelled group of consecutive chapters with an optional transition intro. */
  public static final class Arc
  {
    private final String key;
    private final String label;
    private final String intro;
    private final List<Chapter> chapters;

    Arc(String key, String label, String intro, List<Chapter> chapters)
    {
      this.key = key;
      this.label = label;
      this.intro = intro;
      this.chapters = chapters;
    }

    public String getKey() { return key; }
    public String getLabel() { return label; }
    public String getIntro() { return intro; }
    public List<Chapter> getChapters() { return chapters; }
  }

  /** A mounted book: metadata plus the directory its prose lives in. {@link #NONE} when nothing is mounted. */
  public static final class Book
  {
    public static final Book NONE = new Book(null, "", "", "/pages/index.html", List.of(), List.of());

    private final Path dir;
    private final String title;
    private final String pageTitle;
    private final String indexUrl;
    private final List<Arc> arcs;
    private final List<Chapter> chapters;

    Book(Path dir, String title, String pageTitle, String indexUrl, List<Arc> arcs, List<Chapter> chapters)
    {
      this.dir = dir;
      this.title = title;
      this.pageTitle = pageTitle;
      this.indexUrl = indexUrl;
      this.arcs = arcs;
      this.chapters = chapters;
    }

    public boolean isPresent() { return !chapters.isEmpty(); }
    public String getTitle() { return title; }
    /** The browser/page title for the book's pages (the mount decides how it is branded). */
    public String getPageTitle() { return pageTitle; }
    public String getIndexUrl() { return indexUrl; }
    public List<Arc> getArcs() { return arcs; }
    public List<Chapter> getChapters() { return chapters; }

    public Optional<Chapter> byUrl(String url)
    {
      return chapters.stream().filter(c -> c.getUrl().equals(url)).findFirst();
    }

    public Chapter previous(Chapter chapter)
    {
      int i = chapters.indexOf(chapter);
      return i > 0 ? chapters.get(i - 1) : null;
    }

    public Chapter next(Chapter chapter)
    {
      int i = chapters.indexOf(chapter);
      return i >= 0 && i < chapters.size() - 1 ? chapters.get(i + 1) : null;
    }

    public String arcIntro(Chapter chapter)
    {
      return arcs.stream().filter(a -> a.getKey().equals(chapter.getArc())).findFirst().map(Arc::getIntro).orElse(null);
    }

    /**
     * The chapter's prose, read from the mount. The fragment must resolve inside the book directory (a
     * {@code file} that escapes it is refused); a missing or unreadable fragment renders empty and is logged.
     */
    public String readChapter(Chapter chapter)
    {
      if (dir == null)
      {
        return "";
      }
      Path file = dir.resolve(chapter.getFile()).normalize();
      if (!file.startsWith(dir.normalize()))
      {
        LOGGER.log(Level.SEVERE, "Book chapter file {0} escapes the book directory; refused.", chapter.getFile());
        return "";
      }
      try
      {
        return Files.readString(file, StandardCharsets.UTF_8);
      }
      catch (IOException e)
      {
        LOGGER.log(Level.SEVERE, "Failed reading book chapter " + file, e);
        return "";
      }
    }
  }

  /**
   * Load the book mounted at {@code dir} ({@code book.json} + fragments). A missing directory or file is "no
   * book" ({@link Book#NONE}) — a supported state, logged at INFO. A malformed {@code book.json} is logged at
   * SEVERE and also yields {@link Book#NONE}: a broken presentation mount must never fail the engine.
   */
  public static Book load(Path dir)
  {
    Path file = dir.resolve(BOOK_FILE);
    if (!Files.isReadable(file))
    {
      LOGGER.log(Level.INFO, "No book mounted at {0}; the site has no book pages.", dir);
      return Book.NONE;
    }
    try (InputStream in = Files.newInputStream(file); JsonReader reader = Json.createReader(in))
    {
      JsonObject root = reader.readObject();
      String title = required(root, "title");
      String pageTitle = root.getString("pageTitle", title);
      String indexUrl = root.getString("indexUrl", "/pages/index.html");
      List<Chapter> chapters = new ArrayList<>();
      List<Arc> arcs = new ArrayList<>();
      JsonArray arcArray = root.getJsonArray("arcs");
      if (arcArray == null)
      {
        throw new IllegalArgumentException("missing 'arcs'");
      }
      int number = 0;
      for (JsonObject arcObj : arcArray.getValuesAs(JsonObject.class))
      {
        String key = required(arcObj, "key");
        String label = required(arcObj, "label");
        String intro = arcObj.getString("intro", null);
        List<Chapter> arcChapters = new ArrayList<>();
        JsonArray chapterArray = arcObj.getJsonArray("chapters");
        if (chapterArray == null)
        {
          throw new IllegalArgumentException("arc '" + key + "' has no 'chapters'");
        }
        for (JsonObject ch : chapterArray.getValuesAs(JsonObject.class))
        {
          number++;
          String chapterFile = required(ch, "file");
          if (chapterFile.contains("..") || chapterFile.startsWith("/"))
          {
            throw new IllegalArgumentException("chapter file '" + chapterFile + "' must be a plain relative name");
          }
          Chapter chapter = new Chapter(number, required(ch, "roman"), required(ch, "title"), key, label,
            chapterFile, ch.getString("url", "/pages/" + number + ".html"));
          arcChapters.add(chapter);
          chapters.add(chapter);
        }
        arcs.add(new Arc(key, label, intro, Collections.unmodifiableList(arcChapters)));
      }
      if (chapters.isEmpty())
      {
        throw new IllegalArgumentException("the book declares no chapters");
      }
      LOGGER.log(Level.INFO, "Mounted book ''{0}'': {1} chapters in {2} arcs from {3}.",
        new Object[]{title, chapters.size(), arcs.size(), dir});
      return new Book(dir, title, pageTitle, indexUrl, Collections.unmodifiableList(arcs),
        Collections.unmodifiableList(chapters));
    }
    catch (Exception e)
    {
      LOGGER.log(Level.SEVERE, "The mounted book at " + file + " is unusable; the site has no book pages.", e);
      return Book.NONE;
    }
  }

  private static String required(JsonObject obj, String key)
  {
    String value = obj.getString(key, null);
    if (value == null || value.isBlank())
    {
      throw new IllegalArgumentException("missing '" + key + "'");
    }
    return value;
  }
}
