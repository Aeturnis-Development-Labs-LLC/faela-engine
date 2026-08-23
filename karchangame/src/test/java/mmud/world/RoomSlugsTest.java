package mmud.world;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;

import org.testng.annotations.Test;

/** ADR-0004 2c.4: authored-room slugs are derived deterministically and always satisfy the slug contract. */
public class RoomSlugsTest
{
  @Test
  public void titlesFoldToContractSlugs()
  {
    assertThat(RoomSlugs.fromTitle("The Glass Orchard")).isEqualTo("the-glass-orchard");
    assertThat(RoomSlugs.fromTitle("  Café — Über-Street 7!  ")).isEqualTo("cafe-uber-street-7");
    assertThat(RoomSlugs.fromTitle("***")).isEqualTo("room");
    assertThat(RoomSlugs.fromTitle(null)).isEqualTo("room");
    String longTitle = "a".repeat(200);
    assertThat(RoomSlugs.fromTitle(longTitle)).hasSize(RoomSlugs.BASE_MAX);
    for (String t : new String[]{"The Glass Orchard", "Café — Über-Street 7!", "***", longTitle})
    {
      assertThat(GeographyStager.SLUG.matcher(RoomSlugs.fromTitle(t)).matches()).as(t).isTrue();
    }
  }

  @Test
  public void uniquenessUsesDeterministicNumericSuffixes()
  {
    Set<String> taken = Set.of("hall", "hall-2");
    assertThat(RoomSlugs.unique("Hall", taken::contains)).isEqualTo("hall-3");
    assertThat(RoomSlugs.unique("Annex", taken::contains)).isEqualTo("annex");
    // A suffixed slug still fits the column even at the base cap.
    String atCap = RoomSlugs.unique("a".repeat(200), s -> s.length() == RoomSlugs.BASE_MAX);
    assertThat(atCap).hasSize(RoomSlugs.BASE_MAX + 2).matches(GeographyStager.SLUG.pattern());
  }
}
