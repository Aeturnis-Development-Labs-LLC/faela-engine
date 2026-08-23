package org.karchan.oldpages;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;

import org.testng.annotations.Test;

/**
 * M11 Track A2: the book reader is generic — the book comes from the mount, and "no mount" or "broken mount"
 * is "no book", never a failure. Chapter files must stay inside the book directory.
 */
public class OldPagesTest
{
  private static final String BOOK =
    "{\"title\":\"A Test Book\",\"pageTitle\":\"A Test Book — Somewhere\",\"arcs\":["
      + "{\"key\":\"I\",\"label\":\"Arc I — First\",\"chapters\":["
      + "{\"roman\":\"I\",\"title\":\"One\",\"file\":\"01.html\"},{\"roman\":\"II\",\"title\":\"Two\",\"file\":\"02.html\"}]},"
      + "{\"key\":\"II\",\"label\":\"Arc II — Second\",\"intro\":\"And then.\",\"chapters\":["
      + "{\"roman\":\"III\",\"title\":\"Three\",\"file\":\"03.html\"}]}]}";

  private static Path bookDir(String json) throws Exception
  {
    Path dir = Files.createTempDirectory("book-test");
    Files.writeString(dir.resolve("book.json"), json);
    Files.writeString(dir.resolve("01.html"), "<p>one</p>");
    Files.writeString(dir.resolve("03.html"), "<p>three</p>");
    return dir;
  }

  @Test
  public void aMountedBookLoadsArcsChaptersAndProse() throws Exception
  {
    OldPages.Book book = OldPages.load(bookDir(BOOK));

    assertThat(book.isPresent()).isTrue();
    assertThat(book.getTitle()).isEqualTo("A Test Book");
    assertThat(book.getPageTitle()).isEqualTo("A Test Book — Somewhere");
    assertThat(book.getChapters()).extracting(OldPages.Chapter::getNumber).containsExactly(1, 2, 3);
    assertThat(book.getChapters().get(2).getUrl()).isEqualTo("/pages/3.html");
    assertThat(book.getArcs()).hasSize(2);
    assertThat(book.getArcs().get(1).getIntro()).isEqualTo("And then.");

    OldPages.Chapter two = book.byUrl("/pages/2.html").orElseThrow();
    assertThat(book.previous(two).getTitle()).isEqualTo("One");
    assertThat(book.next(two).getTitle()).isEqualTo("Three");
    assertThat(book.previous(book.getChapters().get(0))).isNull();
    assertThat(book.next(book.getChapters().get(2))).isNull();
    assertThat(book.arcIntro(book.getChapters().get(2))).isEqualTo("And then.");
    assertThat(book.readChapter(book.getChapters().get(0))).isEqualTo("<p>one</p>");
    assertThat(book.readChapter(two)).isEmpty(); // missing fragment renders empty, never fails
  }

  @Test
  public void noMountMeansNoBook() throws Exception
  {
    Path empty = Files.createTempDirectory("book-none");
    OldPages.Book book = OldPages.load(empty);
    assertThat(book.isPresent()).isFalse();
    assertThat(book).isSameAs(OldPages.Book.NONE);
    assertThat(book.byUrl("/pages/1.html")).isEmpty();
  }

  @Test
  public void aBrokenOrEscapingBookIsRefusedIntoNoBook() throws Exception
  {
    assertThat(OldPages.load(bookDir("{\"title\":\"x\"}")).isPresent()).isFalse();           // no arcs
    assertThat(OldPages.load(bookDir("not json")).isPresent()).isFalse();                      // malformed
    String escaping = BOOK.replace("\"file\":\"01.html\"", "\"file\":\"../../etc/passwd\"");
    assertThat(OldPages.load(bookDir(escaping)).isPresent()).isFalse();                         // path escape
  }
}
