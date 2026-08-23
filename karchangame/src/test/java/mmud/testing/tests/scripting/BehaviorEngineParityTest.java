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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;

import mmud.database.entities.game.DisplayInterface;
import mmud.database.entities.game.Method;
import mmud.scripting.BehaviorEngine;
import mmud.scripting.RunScript;
import org.graalvm.polyglot.PolyglotException;
import org.testng.annotations.Test;

/**
 * ADR-0001 v2.0 primary acceptance gate: <b>differential v1 parity</b>. For each legacy shape the same
 * source / same fixture / same invocation is run two ways — directly through {@link RunScript} (today's
 * path) and through the new {@link BehaviorEngine} → {@code LegacyBehaviorAdapter} seam — and the outcomes
 * must match (return interpretation, globals presence, thrown errors). If the adapter cannot reproduce v1
 * exactly, v2.0 stops here.
 *
 * <p>Plus a v2 smoke test that {@code execute(ctx)} runs with a correctly-populated context, and the three
 * §13 caution guarantees: the context half is read-only, {@code ctx.room} is a construction snapshot, and
 * {@code ctx.now} is a single stable timestamp.
 */
public class BehaviorEngineParityTest extends RunScriptTest
{
  private RunScript legacy()
  {
    return new RunScript(persons, rooms, items, world, null);
  }

  private BehaviorEngine engine()
  {
    return new BehaviorEngine(persons, rooms, items, world, null);
  }

  private static Method v1(String src)
  {
    return new Method("m", src, LocalDateTime.now());  // apiVersion defaults to 1
  }

  private static Method v2(String src)
  {
    Method m = new Method("m", src, LocalDateTime.now());
    m.setApiVersion(2);
    return m;
  }

  // ---------- differential v1 parity: the four legacy shapes ----------

  @Test
  public void commandReturnParity() throws Exception
  {
    String src = "function command(person, command) { return { title: person.getName(), body: command }; }";
    DisplayInterface direct = legacy().run(hotblack, "wave", src);
    DisplayInterface viaEngine = engine().runCommand(v1(src), hotblack, "wave", 1L);
    assertThat(viaEngine.getMainTitle()).isEqualTo(direct.getMainTitle()).isEqualTo("Hotblack");
    assertThat(viaEngine.getBody()).isEqualTo(direct.getBody()).isEqualTo("wave");
  }

  @Test
  public void commandNullReturnParity()
  {
    String src = "function command(person, command) { return null; }";
    assertThat(legacy().run(hotblack, "x", src)).isNull();
    assertThat(engine().runCommand(v1(src), hotblack, "x", 1L)).isNull();
  }

  @Test
  public void eventPersonParity()
  {
    String src = "function event(person) { return person.getName() === 'Hotblack'; }";
    boolean direct = legacy().run(hotblack, src);
    boolean viaEngine = engine().runEvent(v1(src), hotblack, 1L);
    assertThat(viaEngine).isEqualTo(direct).isTrue();
  }

  @Test
  public void eventRoomParity()
  {
    String src = "function event(room) { return room.getId() === 1; }";
    boolean direct = legacy().run(room, src);
    boolean viaEngine = engine().runEvent(v1(src), room, 1L);
    assertThat(viaEngine).isEqualTo(direct).isTrue();
  }

  @Test
  public void eventNoFocusParity()
  {
    String src = "function event() { return true; }";
    boolean direct = legacy().run(src);
    boolean viaEngine = engine().runEvent(v1(src), 1L);
    assertThat(viaEngine).isEqualTo(direct).isTrue();
  }

  @Test
  public void commandErrorParity()
  {
    String src = "function command(person, command) { throw new Error('boom'); }";
    assertThatThrownBy(() -> legacy().run(hotblack, "x", src)).isInstanceOf(PolyglotException.class);
    assertThatThrownBy(() -> engine().runCommand(v1(src), hotblack, "x", 1L)).isInstanceOf(PolyglotException.class);
  }

  @Test
  public void v1HasGlobalsInstalled()
  {
    // The legacy path installs persons/rooms/items/world as globals — proven by referencing one.
    String src = "function event(person) { return typeof persons !== 'undefined' && typeof world !== 'undefined'; }";
    assertThat(engine().runEvent(v1(src), hotblack, 1L)).isTrue();
  }

  // ---------- v2 execute(ctx) ----------

  @Test
  public void v2CommandContextIsPopulated() throws Exception
  {
    String src = "function execute(ctx) { return { title: ctx.trigger.kind + ':' + ctx.apiVersion, "
      + "body: ctx.actor.getName() + '/' + ctx.args.command + '/' + ctx.room.getId() }; }";
    DisplayInterface d = engine().runCommand(v2(src), hotblack, "wave", 7L);
    assertThat(d.getMainTitle()).isEqualTo("COMMAND:2");
    assertThat(d.getBody()).isEqualTo("Hotblack/wave/1");
  }

  @Test
  public void v2ScheduleContextIsPopulated()
  {
    // For a person-focused schedule: kind=SCHEDULE, actor=null, subject=the person. Any mismatch throws
    // inside the script (→ PolyglotException → test failure); a clean true means the context was right.
    String src = "function execute(ctx) {"
      + " if (ctx.trigger.kind !== 'SCHEDULE') throw new Error('kind');"
      + " if (ctx.actor !== null) throw new Error('actor should be null');"
      + " if (ctx.subject === null || ctx.subject.getName() !== 'Hotblack') throw new Error('subject');"
      + " return true; }";
    assertThat(engine().runEvent(v2(src), hotblack, 1L)).isTrue();
  }

  @Test
  public void v2HasNoGlobals()
  {
    // ADR-0001 §3.1: v2 installs no globals; all world access is via ctx.
    String src = "function execute(ctx) { return { title: (typeof persons === 'undefined') ? 'no-globals' : 'has-globals', "
      + "body: (typeof ctx.persons !== 'undefined') ? 'ctx-world' : 'missing' }; }";
    DisplayInterface d;
    try
    {
      d = engine().runCommand(v2(src), hotblack, "x", 1L);
      assertThat(d.getMainTitle()).isEqualTo("no-globals");
      assertThat(d.getBody()).isEqualTo("ctx-world");
    } catch (Exception e)
    {
      throw new AssertionError(e);
    }
  }

  // ---------- §13 caution guarantees ----------

  @Test
  public void contextHalfIsReadOnly() throws Exception
  {
    // §13.1: a Behavior cannot rewrite the invocation. Whether the write throws or is ignored, the value
    // it reads back must be unchanged.
    String src = "function execute(ctx) { try { ctx.trigger.kind = 'HACKED'; } catch (e) {} "
      + "return { title: ctx.trigger.kind, body: '' }; }";
    DisplayInterface d = engine().runCommand(v2(src), hotblack, "x", 1L);
    assertThat(d.getMainTitle()).isEqualTo("COMMAND");
  }

  @Test
  public void roomIsAConstructionSnapshot() throws Exception
  {
    // §13.2: moving the actor does not change ctx.room; ctx.actor.getRoom() tracks the actor.
    String src = "function execute(ctx) {"
      + " var before = ctx.room.getId();"
      + " ctx.actor.setRoom(ctx.rooms.find(2));"
      + " return { title: '' + before, body: ctx.room.getId() + ':' + ctx.actor.getRoom().getId() }; }";
    DisplayInterface d = engine().runCommand(v2(src), hotblack, "x", 1L);
    assertThat(d.getMainTitle()).isEqualTo("1");
    assertThat(d.getBody()).isEqualTo("1:2");
  }

  @Test
  public void nowIsASingleTimestamp() throws Exception
  {
    // §13.3: two reads of ctx.now, before and after work, are equal — not a live clock.
    String src = "function execute(ctx) {"
      + " var a = ctx.now.epochMillis; var s = 0; for (var i = 0; i < 20000; i++) { s += i; }"
      + " var b = ctx.now.epochMillis;"
      + " return { title: (a === b) ? 'stable' : 'changed', body: '' }; }";
    DisplayInterface d = engine().runCommand(v2(src), hotblack, "x", 1L);
    assertThat(d.getMainTitle()).isEqualTo("stable");
  }
}
