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

import mmud.scripting.sandbox.SandboxItem;
import mmud.scripting.sandbox.SandboxItems;
import mmud.scripting.sandbox.SandboxPerson;
import mmud.scripting.sandbox.SandboxPersons;
import mmud.scripting.sandbox.SandboxRoom;
import mmud.scripting.sandbox.SandboxRooms;
import mmud.scripting.sandbox.SandboxWorldProxy;
import org.testng.annotations.Test;

/**
 * A4.4b structural-parity gate (ADR-0002 §6.1): each {@code Sandbox*} double presents exactly the
 * JS-visible surface of its production counterpart — same method names, parameter shapes, and (after
 * folding the {@code Sandbox} type-name prefix) return shapes. Any drift — a missing double method, an
 * extra one, a wrong parameter or return type — fails the build, because it would let a Studio test-run
 * behave unlike production. Parity is all-or-nothing per class (ADR-0002 §8): the whole surface must match.
 */
public class SandboxParityTest
{
  @Test
  public void sandboxPersonMatchesProductionPerson()
  {
    assertThat(ScriptApiSurface.parity(SandboxPerson.class))
      .isEqualTo(ScriptApiSurface.parity(mmud.scripting.entities.Person.class));
  }

  @Test
  public void sandboxRoomMatchesProductionRoom()
  {
    assertThat(ScriptApiSurface.parity(SandboxRoom.class))
      .isEqualTo(ScriptApiSurface.parity(mmud.scripting.entities.Room.class));
  }

  @Test
  public void sandboxItemMatchesProductionItem()
  {
    assertThat(ScriptApiSurface.parity(SandboxItem.class))
      .isEqualTo(ScriptApiSurface.parity(mmud.scripting.entities.Item.class));
  }

  @Test
  public void sandboxPersonsProxyMatchesProduction()
  {
    assertThat(ScriptApiSurface.parity(SandboxPersons.class))
      .isEqualTo(ScriptApiSurface.parity(mmud.scripting.Persons.class));
  }

  @Test
  public void sandboxRoomsProxyMatchesProduction()
  {
    assertThat(ScriptApiSurface.parity(SandboxRooms.class))
      .isEqualTo(ScriptApiSurface.parity(mmud.scripting.Rooms.class));
  }

  @Test
  public void sandboxItemsProxyMatchesProduction()
  {
    assertThat(ScriptApiSurface.parity(SandboxItems.class))
      .isEqualTo(ScriptApiSurface.parity(mmud.scripting.Items.class));
  }

  @Test
  public void sandboxWorldProxyMatchesProductionWorld()
  {
    assertThat(ScriptApiSurface.parity(SandboxWorldProxy.class))
      .isEqualTo(ScriptApiSurface.parity(mmud.scripting.World.class));
  }
}
