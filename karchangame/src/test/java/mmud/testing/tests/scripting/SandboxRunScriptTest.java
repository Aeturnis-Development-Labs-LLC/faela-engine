/*
 *  Copyright (C) 2026 Faela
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

import mmud.scripting.RunScript;
import org.graalvm.polyglot.PolyglotException;
import org.testng.annotations.Test;

import static org.testng.Assert.assertNotNull;

/**
 * Security regression tests for the deputy-script sandbox (Milestone 3, Task 1).
 * <p>
 * Deputy-authored scripts are untrusted. Before the fix, {@code RunScript} ran them on a GraalVM
 * context with {@code HostAccess.ALL} + {@code allowHostClassLookup(true)}, which let a script do
 * {@code Java.type('java.lang.Runtime').getRuntime().exec(...)} — arbitrary code execution as the
 * app-server user. These tests assert the escape routes are now closed while the legitimate scripting
 * API still works.
 */
public class SandboxRunScriptTest extends RunScriptTest
{

  /**
   * The headline exploit: reach {@code java.lang.Runtime} via {@code Java.type} and exec a process.
   * Class lookup is now denied, so {@code Java} is not defined and the script throws.
   */
  @Test(expectedExceptions = PolyglotException.class)
  public void scriptCannotLookUpRuntimeViaJavaType()
  {
    RunScript runScript = new RunScript(persons, rooms, items, world, null);
    String source = "function command(person, command) {"
      + "  var Runtime = Java.type('java.lang.Runtime');"
      + "  Runtime.getRuntime().exec('id');"
      + "  return;"
      + "}";
    runScript.run(hotblack, "hack", source);
  }

  /**
   * The subtler escape that {@code HostAccess.ALL} alone would still allow even without class lookup:
   * walk reflection off a legitimately-exposed host object via {@code getClass()}. {@code getClass()}
   * is an {@code Object} method and is deliberately NOT on the allow-list, so this throws.
   */
  @Test(expectedExceptions = PolyglotException.class)
  public void scriptCannotWalkReflectionViaGetClass()
  {
    RunScript runScript = new RunScript(persons, rooms, items, world, null);
    String source = "function command(person, command) {"
      + "  var cl = person.getClass().getClassLoader();"
      + "  cl.loadClass('java.lang.Runtime');"
      + "  return;"
      + "}";
    runScript.run(hotblack, "hack", source);
  }

  /**
   * A runaway script must not wedge the request thread forever: the statement limit aborts it with a
   * PolyglotException. The timeout is a safety net — if the limit ever stops firing, fail rather than
   * hang the whole suite.
   */
  @Test(expectedExceptions = PolyglotException.class, timeOut = 30000)
  public void runawayScriptIsAborted()
  {
    RunScript runScript = new RunScript(persons, rooms, items, world, null);
    String source = "function command(person, command) {"
      + "  var i = 0;"
      + "  while (true) { i = i + 1; }"
      + "  return;"
      + "}";
    runScript.run(hotblack, "spin", source);
  }

  /**
   * Positive control: the legitimate scripting API must still work under the tightened policy —
   * bean-property access ({@code person.name}), method calls ({@code sendMessage}) and item creation.
   * If the allow-list were too tight, this would throw.
   */
  @Test
  public void legitimateScriptStillRuns()
  {
    RunScript runScript = new RunScript(persons, rooms, items, world, null);
    String source = "function command(person, command) {"
      + "  person.sendMessage('%SNAME waves at ' + person.name + '.');"
      + "  var newitem = items.createItem(4);"
      + "  person.addItem(newitem);"
      + "  return;"
      + "}";
    runScript.run(hotblack, "wave", source);
    assertNotNull(hotblack.getItems(), "the legit script should have run and added an item");
  }
}
