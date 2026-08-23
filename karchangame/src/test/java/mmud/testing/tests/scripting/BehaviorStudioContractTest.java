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

import java.util.Set;

import mmud.scripting.ScriptContract;
import mmud.scripting.entities.Item;
import mmud.scripting.entities.Person;
import mmud.scripting.entities.Room;
import org.testng.annotations.Test;

/**
 * A4.0 foundation guards for Behavior Studio: the engine contract stays the single source of truth, and
 * the production scripting API surface is fixed as the baseline the sandbox must later match.
 */
public class BehaviorStudioContractTest
{

  @Test
  public void contractExposesTheBindingsAndEntryPoints()
  {
    String json = ScriptContract.toJson();
    assertThat(json).contains("\"apiVersion\":1");
    assertThat(json).contains("persons").contains("rooms").contains("items").contains("world");
    assertThat(json).contains(ScriptContract.COMMAND_ENTRY).contains(ScriptContract.EVENT_ENTRY);
    // The engine names its own bindings; keep the list in step with RunScript.
    assertThat(ScriptContract.BINDINGS).containsExactly("persons", "rooms", "items", "world");
    // ADR-0001: the contract advertises both versions and the v2 execute(ctx) entry point.
    assertThat(json).contains("supportedApiVersions").contains(ScriptContract.EXECUTE_ENTRY)
      .contains("\"v2\"").contains("COMMAND").contains("SCHEDULE");
    assertThat(ScriptContract.ENTRY_POINTS).contains(ScriptContract.EXECUTE_ENTRY);
  }

  @Test
  public void productionScriptingSurfaceIsANonEmptyBaseline()
  {
    // Sanity baseline for the sandbox parity gate: the JS-visible surface the Sandbox* doubles must
    // eventually match, method-for-method. Assert on names (robust to overload/param shape) here.
    assertThat(ScriptApiSurface.names(Person.class))
      .contains("getName", "getRoom", "setRoom", "sendMessage",
        "getAttribute", "setAttribute", "isAttribute", "removeAttribute",
        "transferMoney", "addItem", "removeItem", "inventory");
    assertThat(ScriptApiSurface.names(Room.class))
      .contains("getId", "sendMessage", "getItems", "addItem", "removeItem",
        "getAttribute", "setAttribute");
    assertThat(ScriptApiSurface.names(Item.class))
      .contains("getId", "getDescription", "addItem", "removeItem", "getAttribute", "setAttribute");

    // The signature-level surface (name + parameter shapes) is non-empty for every scripting class.
    for (Class<?> clazz : new Class<?>[]{Person.class, Room.class, Item.class})
    {
      Set<String> surface = ScriptApiSurface.of(clazz);
      assertThat(surface).as(clazz.getSimpleName() + " surface").isNotEmpty();
    }
  }
}
