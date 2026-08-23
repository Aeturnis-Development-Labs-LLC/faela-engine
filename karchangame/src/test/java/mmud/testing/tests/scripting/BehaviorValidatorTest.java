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

import mmud.scripting.BehaviorValidator;
import mmud.scripting.BehaviorValidator.ValidationReport;
import org.testng.annotations.Test;

/**
 * A4.4a: the server-authoritative Behavior validator. Proves syntax is a hard result, entry-point
 * discovery is declaration-form agnostic, a missing required entry point is reported (but see the save
 * gate for why it is advisory), and — the Contract #5a guarantee — a top-level reference to a world
 * binding is unreachable (there is no binding in scope to reach).
 */
public class BehaviorValidatorTest
{

  @Test
  public void validCommandSourceSatisfiesItsRequirement()
  {
    ValidationReport report = BehaviorValidator.validate(
      "function command(person, command) { return { title: 'x', body: 'y' }; }",
      Set.of("command"));
    assertThat(report.syntaxOk()).isTrue();
    assertThat(report.ok()).isTrue();
    assertThat(report.availableEntryPoints()).contains("command");
    assertThat(report.missingEntryPoints()).isEmpty();
  }

  @Test
  public void arrowFunctionEntryPointIsDiscovered()
  {
    // Declaration-form agnostic: an arrow assigned to a top-level const counts as defining the entry.
    ValidationReport report = BehaviorValidator.validate(
      "const command = (person, cmd) => null;", Set.of("command"));
    assertThat(report.syntaxOk()).isTrue();
    assertThat(report.availableEntryPoints()).contains("command");
    assertThat(report.missingEntryPoints()).isEmpty();
  }

  @Test
  public void syntaxErrorIsAHardFailureWithLocation()
  {
    ValidationReport report = BehaviorValidator.validate(
      "function command(person, command) { return ; ;; )", Set.of("command"));
    assertThat(report.syntaxOk()).isFalse();
    assertThat(report.ok()).isFalse();
    assertThat(report.errorMessage()).isNotBlank();
    assertThat(report.errorLine()).isNotNull();
  }

  @Test
  public void missingRequiredEntryPointIsReportedButSyntaxStillOk()
  {
    // Defines only command; bound to both a command and a schedule → event is missing. Syntax is fine
    // (the save gate keys on syntaxOk), but ok() is false and the miss is reported for the Studio.
    ValidationReport report = BehaviorValidator.validate(
      "function command(person, command) { return null; }", Set.of("command", "event"));
    assertThat(report.syntaxOk()).isTrue();
    assertThat(report.ok()).isFalse();
    assertThat(report.missingEntryPoints()).containsExactly("event");
  }

  @Test
  public void unboundBehaviourNeedsOnlyValidSyntax()
  {
    ValidationReport report = BehaviorValidator.validate(
      "const helper = 1 + 1;", Set.of());
    assertThat(report.syntaxOk()).isTrue();
    assertThat(report.ok()).isTrue();
    assertThat(report.missingEntryPoints()).isEmpty();
  }

  @Test
  public void topLevelBindingAccessIsUnreachable()
  {
    // Contract #5a: with no bindings installed, a top-level reference to a world binding is a
    // ReferenceError — the source cannot reach a live object, so it can mutate nothing. This asserts
    // unreachability (there is no live world wired in to leak to); a full isolation proof against the
    // Sandbox* doubles belongs to A4.4b.
    ValidationReport report = BehaviorValidator.validate(
      "persons.find('Karn').setAttribute('x', 'y');", Set.of());
    assertThat(report.syntaxOk()).isFalse();
    assertThat(report.errorMessage()).contains("persons");
    assertThat(report.availableEntryPoints()).isEmpty();
  }

  @Test
  public void blankSourceIsRejected()
  {
    ValidationReport report = BehaviorValidator.validate("   ", Set.of());
    assertThat(report.syntaxOk()).isFalse();
    assertThat(report.errorMessage()).contains("empty");
  }

  // ---- ADR-0001 v2: the execute(ctx) entry point ----

  @Test
  public void v2ExecuteEntryPointIsDiscovered()
  {
    ValidationReport report = BehaviorValidator.validate(
      "function execute(ctx) { return null; }", Set.of("execute"));
    assertThat(report.syntaxOk()).isTrue();
    assertThat(report.ok()).isTrue();
    assertThat(report.availableEntryPoints()).contains("execute");
    assertThat(report.missingEntryPoints()).isEmpty();
  }

  @Test
  public void v2MissingExecuteIsReported()
  {
    ValidationReport report = BehaviorValidator.validate("const helper = 1;", Set.of("execute"));
    assertThat(report.syntaxOk()).isTrue();
    assertThat(report.ok()).isFalse();
    assertThat(report.missingEntryPoints()).containsExactly("execute");
  }

  @Test
  public void entryPointObjectionForExecute()
  {
    assertThat(BehaviorValidator.entryPointObjection("function execute(ctx) {}", "execute")).isNull();
    assertThat(BehaviorValidator.entryPointObjection("const x = 1;", "execute"))
      .isNotNull().contains("execute");
    assertThat(BehaviorValidator.entryPointObjection("function bad(  {", "execute"))
      .isNotNull().contains("invalid");
  }
}
