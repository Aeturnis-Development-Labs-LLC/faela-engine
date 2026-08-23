package mmud.world;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.testng.annotations.Test;

/** ADR-0004 §2 (world contract v1): the contentVersion grammar is canonical and the order is numeric. */
public class ContentVersionTest
{
  @Test
  public void canonicalTripletsParseAndOrderNumerically()
  {
    assertThat(ContentVersion.parse("1.10.0", "the manifest")).isGreaterThan(ContentVersion.parse("1.9.0", "x"));
    assertThat(ContentVersion.parse("2026.8.0", "x")).isGreaterThan(ContentVersion.parse("2026.7.12", "x"));
    assertThat(ContentVersion.parse("0.0.0", "x")).isLessThan(ContentVersion.parse("0.0.1", "x"));
    assertThat(ContentVersion.parse("1.2.0", "x")).isEqualByComparingTo(ContentVersion.parse("1.2.0", "x"));
    assertThat(ContentVersion.parse("1.2.3", "x").toString()).isEqualTo("1.2.3");
  }

  @Test
  public void nonCanonicalVersionsAreRefused()
  {
    for (String bad : new String[]{"v1.2.0", "1.2", "1.2.0-rc.1", "1.02.0", "01.2.0", "1.2.0.4", " 1.2.0", "", "latest"})
    {
      assertThatThrownBy(() -> ContentVersion.parse(bad, "the manifest"))
        .as(bad)
        .isInstanceOf(WorldLoadException.class)
        .hasMessageContaining("'" + bad + "'")
        .hasMessageContaining("not a canonical");
    }
    assertThatThrownBy(() -> ContentVersion.parse(null, "the installed baseline"))
      .isInstanceOf(WorldLoadException.class).hasMessageContaining("the installed baseline");
  }
}
