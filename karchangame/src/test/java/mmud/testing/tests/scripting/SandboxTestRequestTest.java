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
package mmud.testing.tests.scripting;

import static org.assertj.core.api.Assertions.assertThat;

import mmud.scripting.sandbox.SandboxTestRequest;
import org.testng.annotations.Test;

/**
 * A4.4b trigger/focus matrix gate (ADR-0002 §7, Invariant 11): the server accepts exactly the trigger/focus
 * combinations the live engine can produce, and rejects the rest with a 400-worthy message.
 */
public class SandboxTestRequestTest
{
  private static SandboxTestRequest req(String trigger, String focus, String focusId, String command)
  {
    return new SandboxTestRequest("function execute(ctx){}", trigger, focus, focusId, command, null);
  }

  // ---- the four valid rows ----

  @Test
  public void commandWithPersonFocusAndCommandIsValid()
  {
    assertThat(req("COMMAND", "PERSON", "Marvin", "ring bell").validationError()).isNull();
  }

  @Test
  public void schedulePersonFocusNoCommandIsValid()
  {
    assertThat(req("SCHEDULE", "PERSON", "Marvin", null).validationError()).isNull();
  }

  @Test
  public void scheduleRoomFocusNoCommandIsValid()
  {
    assertThat(req("SCHEDULE", "ROOM", "42", null).validationError()).isNull();
  }

  @Test
  public void scheduleNoneFocusNoCommandIsValid()
  {
    assertThat(req("SCHEDULE", "NONE", null, null).validationError()).isNull();
  }

  // ---- the rejected combinations ----

  @Test
  public void commandWithoutCommandStringIsRejected()
  {
    assertThat(req("COMMAND", "PERSON", "Marvin", "  ").validationError()).contains("command string");
  }

  @Test
  public void commandWithRoomFocusIsRejected()
  {
    assertThat(req("COMMAND", "ROOM", "42", "ring bell").validationError()).contains("focusType PERSON");
  }

  @Test
  public void commandWithNoneFocusIsRejected()
  {
    assertThat(req("COMMAND", "NONE", null, "ring bell").validationError()).contains("focusType PERSON");
  }

  @Test
  public void commandWithoutFocusIdIsRejected()
  {
    assertThat(req("COMMAND", "PERSON", null, "ring bell").validationError()).contains("focusId");
  }

  @Test
  public void scheduleWithCommandIsRejected()
  {
    assertThat(req("SCHEDULE", "PERSON", "Marvin", "ring bell").validationError())
      .contains("does not take a command");
  }

  @Test
  public void schedulePersonWithoutFocusIdIsRejected()
  {
    assertThat(req("SCHEDULE", "PERSON", null, null).validationError()).contains("focusId");
  }

  @Test
  public void scheduleRoomWithoutFocusIdIsRejected()
  {
    assertThat(req("SCHEDULE", "ROOM", "  ", null).validationError()).contains("focusId");
  }

  // ---- malformed enums and missing source ----

  @Test
  public void unknownTriggerKindIsRejected()
  {
    assertThat(req("TICK", "NONE", null, null).validationError()).contains("triggerKind");
  }

  @Test
  public void unknownFocusTypeIsRejected()
  {
    assertThat(req("SCHEDULE", "PLANET", null, null).validationError()).contains("focusType");
  }

  @Test
  public void blankSourceIsRejected()
  {
    assertThat(new SandboxTestRequest("  ", "SCHEDULE", "NONE", null, null, null).validationError())
      .contains("source");
  }
}
