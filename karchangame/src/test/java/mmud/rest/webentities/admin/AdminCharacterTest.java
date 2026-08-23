/*
 * Copyright (C) 2026 Aeturnis Development Labs LLC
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

import java.time.LocalDateTime;
import java.time.Month;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import org.testng.annotations.Test;

/**
 * Regression tests for issue #314: creating/editing bots and shopkeepers returned
 * {@code 400 "Malformed data."} because the admin form posts JavaScript {@code Date}
 * values in the {@code Z} (Zulu) offset form, which the default Yasson binding rejects
 * for the DTO's zoneless {@link LocalDateTime} fields.
 */
public class AdminCharacterTest
{
  /**
   * The exact shape the Angular "characters" form posts when creating a bot: a JavaScript
   * Date renders as an ISO instant with a trailing "Z". This used to throw and surface as
   * "Malformed data."
   */
  @Test
  public void fromJsonAcceptsJavascriptDateInstantFormat()
  {
    String json = """
      {"name":"Robby","god":"BOT","birth":"2026-08-15T03:12:16.149Z",
       "lastlogin":"2026-08-15T03:12:16.149Z","creation":"2026-08-15T03:12:16.149Z"}""";

    Throwable thrown = catchThrowable(() -> AdminCharacter.fromJson(json));
    assertThat(thrown).as("a JS Date (…Z) must bind, not throw Malformed data").isNull();

    AdminCharacter ac = AdminCharacter.fromJson(json);
    assertThat(ac.name).isEqualTo("Robby");
    assertThat(ac.god).isEqualTo("BOT");
    // The offset is dropped to yield a LocalDateTime.
    assertThat(ac.birth).isEqualTo(LocalDateTime.of(2026, Month.AUGUST, 15, 3, 12, 16, 149_000_000));
    assertThat(ac.lastlogin).isNotNull();
    assertThat(ac.creation).isNotNull();
  }

  /** The pre-existing zoneless form (what the server itself emits) must still bind. */
  @Test
  public void fromJsonStillAcceptsZonelessForm()
  {
    String json = "{\"name\":\"Alice\",\"god\":\"DEFAULT_USER\",\"birth\":\"2018-03-12T13:12:40\"}";

    AdminCharacter ac = AdminCharacter.fromJson(json);
    assertThat(ac.birth).isEqualTo(LocalDateTime.of(2018, Month.MARCH, 12, 13, 12, 40));
  }

  /** Null and blank timestamps must decode to null rather than throwing. */
  @Test
  public void fromJsonHandlesNullAndBlankTimestamps()
  {
    String json = "{\"name\":\"Mob1\",\"god\":\"MOB\",\"birth\":null,\"lastlogin\":\"\"}";

    Throwable thrown = catchThrowable(() -> AdminCharacter.fromJson(json));
    assertThat(thrown).isNull();

    AdminCharacter ac = AdminCharacter.fromJson(json);
    assertThat(ac.birth).isNull();
    assertThat(ac.lastlogin).isNull();
  }

  /** Serialization stays in the zoneless ISO form the client already expects. */
  @Test
  public void toJsonEmitsZonelessForm()
  {
    AdminCharacter ac = new AdminCharacter();
    ac.name = "Shopkeeper1";
    ac.birth = LocalDateTime.of(2020, Month.JANUARY, 2, 3, 4, 5);

    String json = ac.toJson();
    assertThat(json).contains("\"birth\":\"2020-01-02T03:04:05\"");
    assertThat(json).doesNotContain("Z\"");
  }
}
