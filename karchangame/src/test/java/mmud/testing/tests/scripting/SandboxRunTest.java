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

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import mmud.scripting.ExecutionContext;
import mmud.scripting.sandbox.PersonSnapshot;
import mmud.scripting.sandbox.RoomSnapshot;
import mmud.scripting.sandbox.SandboxItems;
import mmud.scripting.sandbox.SandboxPerson;
import mmud.scripting.sandbox.SandboxPersons;
import mmud.scripting.sandbox.SandboxRoom;
import mmud.scripting.sandbox.SandboxRooms;
import mmud.scripting.sandbox.SandboxRunResult;
import mmud.scripting.sandbox.SandboxRunner;
import mmud.scripting.sandbox.SandboxSource;
import mmud.scripting.sandbox.SandboxWorld;
import mmud.scripting.sandbox.SandboxWorldProxy;
import mmud.scripting.sandbox.SideEffectKind;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

/**
 * A4.4b end-to-end sandbox execution (ADR-0002 §4/§6): a v2 {@code execute(ctx)} Behavior runs through the
 * real dispatch path — pure load, no globals, one {@code execute(ctx)} call — with a {@code ctx} whose world
 * is the {@code Sandbox*} doubles. Proves effects land in the journal (not a live world), the display comes
 * back, guest errors are captured with a source location, {@code ctx.room} stays a construction snapshot,
 * and the run is health-neutral (nothing here can touch {@code MethodHealthService}).
 */
public class SandboxRunTest
{
  private SandboxWorld world;
  private ExecutionContext commandCtx;
  private final SandboxRunner runner = new SandboxRunner();

  private static PersonSnapshot person(String name, long room, int money)
  {
    return new PersonSnapshot(name, "male", null, room, money, Map.of(), List.of(), Map.of(), Map.of());
  }

  private static RoomSnapshot room(long id, String... occupants)
  {
    return new RoomSnapshot(id, Map.of(), "A plain room.", "plain.gif", "Room " + id, "room.gif",
      Map.of(), List.of(), List.of(occupants));
  }

  @BeforeMethod
  public void setup()
  {
    SandboxSource source = new InMemorySandboxSource()
      .withPerson(person("Marvin", 1, 100))
      .withPerson(person("Bob", 1, 0))
      .withRoom(room(1, "Marvin", "Bob"))
      .withRoom(room(2))
      .withDefinition(new SandboxSource.ItemDefinitionView(50, "a brass lantern", "It glows."));
    world = new SandboxWorld(source);
    SandboxPerson actor = world.findPlayingPerson("Marvin");
    SandboxRoom actorRoom = world.findRoom(1);
    commandCtx = ExecutionContext.forCommandRaw(1L, actor, actorRoom, "ring bell",
      new SandboxPersons(world), new SandboxRooms(world), new SandboxItems(world),
      new SandboxWorldProxy(world), LocalDateTime.of(2026, 8, 19, 12, 0));
  }

  @Test
  public void v2BehaviorRunsAndEffectsAreJournaledNotExecuted()
  {
    String source = """
      function execute(ctx) {
        ctx.actor.setAttribute('rung', 'true');
        ctx.actor.sendMessage('You ring the bell.');
        var bob = ctx.persons.find('Bob');
        ctx.actor.transferMoney(10, bob);
        return { title: 'Bell', body: 'Ding!' };
      }
      """;

    SandboxRunResult result = runner.run(commandCtx, source, world);

    assertThat(result.ok()).isTrue();
    assertThat(result.error()).isNull();
    assertThat(result.display()).isNotNull();
    assertThat(result.display().title()).isEqualTo("Bell");
    assertThat(result.display().body()).isEqualTo("Ding!");
    // The effects landed in the journal, in order — not against a live world.
    assertThat(result.sideEffects()).extracting(e -> e.kind())
      .containsExactly(SideEffectKind.SET_ATTRIBUTE, SideEffectKind.MESSAGE_ROOM,
        SideEffectKind.TRANSFER_MONEY);
    // Overlay reflects the writes within the run.
    assertThat(world.findPlayingPerson("Marvin").getMoney()).isEqualTo(90);
    assertThat(world.findPlayingPerson("Bob").getMoney()).isEqualTo(10);
    assertThat(world.findPlayingPerson("Marvin").isAttribute("rung")).isTrue();
  }

  @Test
  public void ctxRoomIsAConstructionSnapshotWhileActorRoomIsLive()
  {
    String source = """
      function execute(ctx) {
        ctx.actor.setRoom(ctx.rooms.find(2));
      }
      """;
    SandboxRunResult result = runner.run(commandCtx, source, world);
    assertThat(result.ok()).isTrue();
    // ctx.actor.getRoom() reflects the move; ctx.room stays the room captured at construction (ADR-0001 §13.2).
    SandboxRoom ctxRoom = (SandboxRoom) commandCtx.getMember("room");
    SandboxPerson actor = (SandboxPerson) commandCtx.getMember("actor");
    assertThat(actor.getRoom().getId()).isEqualTo(2L);
    assertThat(ctxRoom.getId()).isEqualTo(1L);
  }

  @Test
  public void aThrowingBehaviorFailsClosedWithoutTouchingHealth()
  {
    // No MethodHealthService is reachable from this path — a deliberate throw cannot degrade/quarantine.
    String source = """
      function execute(ctx) {
        ctx.actor.setAttribute('a', 'b');
        throw new Error('boom');
      }
      """;
    SandboxRunResult result = runner.run(commandCtx, source, world);
    assertThat(result.ok()).isFalse();
    assertThat(result.error()).isNotNull();
    assertThat(result.error().message()).contains("boom");
    // Effects recorded before the throw are still visible (partial journal).
    assertThat(result.sideEffects()).extracting(e -> e.kind()).containsExactly(SideEffectKind.SET_ATTRIBUTE);
  }

  @Test
  public void aSyntaxErrorIsReportedWithASourceLocation()
  {
    SandboxRunResult result = runner.run(commandCtx, "function execute(ctx) { this is not js }", world);
    assertThat(result.ok()).isFalse();
    assertThat(result.error()).isNotNull();
    assertThat(result.error().line()).isNotNull();
  }

  @Test
  public void aMissingExecuteEntryPointFailsClosed()
  {
    SandboxRunResult result = runner.run(commandCtx, "function command(p, c) { return null; }", world);
    assertThat(result.ok()).isFalse();
    assertThat(result.error()).isNotNull();
  }
}
