package mmud.world;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.testng.annotations.Test;

/** ADR-0004 2c.4: page staging is pure and validating — unique titles, parents must be declared pages. */
public class PageStagerTest
{
  private final PageStager stager = new PageStager();

  private static Path worldWith(String json) throws Exception
  {
    Path root = Files.createTempDirectory("world-page-test");
    Files.writeString(Files.createDirectories(root.resolve("data")).resolve("pages.json"), json);
    return root;
  }

  @Test
  public void aWellFormedPageTreeStagesWithForwardParentReferences() throws Exception
  {
    List<StagedPage> pages = stager.stage(worldWith(
      "[{\"title\":\"People\",\"author\":\"World\",\"content\":\"<p>x</p>\",\"parent\":\"FrontPage\"},"
        + "{\"title\":\"FrontPage\",\"author\":\"World\",\"content\":\"<p>root</p>\"}]"));
    // Declared child-first; returned PARENT-FIRST so the committer can insert as-is against the parentTitle FK.
    assertThat(pages).extracting(StagedPage::title).containsExactly("FrontPage", "People");
    assertThat(pages.get(0).parent()).isNull();
    assertThat(pages.get(0).administration()).isFalse();
    assertThat(pages.get(1).parent()).isEqualTo("FrontPage");
  }

  @Test
  public void aDeepForwardChainIsOrderedParentsFirstAndStableOtherwise() throws Exception
  {
    List<StagedPage> pages = stager.stage(worldWith(
      "[{\"title\":\"Leaf\",\"author\":\"W\",\"content\":\"c\",\"parent\":\"Mid\"},"
        + "{\"title\":\"Other\",\"author\":\"W\",\"content\":\"c\"},"
        + "{\"title\":\"Mid\",\"author\":\"W\",\"content\":\"c\",\"parent\":\"Root\"},"
        + "{\"title\":\"Root\",\"author\":\"W\",\"content\":\"c\"}]"));
    assertThat(pages).extracting(StagedPage::title).containsExactly("Root", "Mid", "Leaf", "Other");
  }

  @Test
  public void aParentCycleIsRefusedAtStage() throws Exception
  {
    Path cycle = worldWith("[{\"title\":\"A\",\"author\":\"W\",\"content\":\"c\",\"parent\":\"B\"},"
      + "{\"title\":\"B\",\"author\":\"W\",\"content\":\"c\",\"parent\":\"C\"},"
      + "{\"title\":\"C\",\"author\":\"W\",\"content\":\"c\",\"parent\":\"A\"}]");
    assertThatThrownBy(() -> stager.stage(cycle))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("parent cycle");
  }

  @Test
  public void anUndeclaredOrSelfParentIsRefused() throws Exception
  {
    Path undeclared = worldWith("[{\"title\":\"A\",\"author\":\"W\",\"content\":\"c\",\"parent\":\"Nope\"}]");
    assertThatThrownBy(() -> stager.stage(undeclared))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("not a declared page");

    Path self = worldWith("[{\"title\":\"A\",\"author\":\"W\",\"content\":\"c\",\"parent\":\"A\"}]");
    assertThatThrownBy(() -> stager.stage(self))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("itself");
  }

  @Test
  public void aDuplicateTitleIsRefused() throws Exception
  {
    Path dup = worldWith("[{\"title\":\"A\",\"author\":\"W\",\"content\":\"c\"},{\"title\":\"A\",\"author\":\"W\",\"content\":\"d\"}]");
    assertThatThrownBy(() -> stager.stage(dup))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("duplicate page title 'A'");
  }
}
