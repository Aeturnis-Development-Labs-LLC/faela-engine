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
package mmud.scripting.sandbox;

import java.util.logging.Logger;

import mmud.scripting.ExecutionContext;
import mmud.scripting.RunScript;
import mmud.scripting.ScriptContextFactory;
import org.graalvm.polyglot.PolyglotException;
import org.graalvm.polyglot.Value;

/**
 * Runs a v2 Behavior's {@code execute(ctx)} in the Studio sandbox (ADR-0002 §4): the <b>same</b> dispatch as
 * production ({@link RunScript#runExecute} — pure load, no globals, one {@code execute(ctx)} call), but with
 * the sandbox host-access allow-list and a {@code ctx} whose world is the {@code Sandbox*} doubles. It is
 * deliberately <b>health-neutral</b> (ADR-0002 §4, Invariant 9): it never touches {@code MethodHealthService},
 * so a deputy testing a deliberately-throwing Behavior neither degrades nor quarantines the live one.
 *
 * <p>Because the ctx's world is the standalone doubles, execution reaches no live JPA / {@code
 * CommunicationService} / file / socket — every effect lands in the {@link SandboxWorld} journal, which the
 * caller reads back (Invariant 1).
 */
public final class SandboxRunner
{
  private static final Logger LOGGER = Logger.getLogger(SandboxRunner.class.getName());

  /**
   * Evaluate {@code source} and invoke {@code execute(ctx)} against the sandbox world.
   *
   * @param ctx    the sandbox execution context ({@link ExecutionContext} holding {@code Sandbox*} doubles).
   * @param source the editor-buffer source under test (ephemeral; never persisted).
   * @param world  the sandbox world authority whose journal is returned.
   * @return the run result: display, ordered journal, and any guest error.
   */
  public SandboxRunResult run(ExecutionContext ctx, String source, SandboxWorld world)
  {
    LOGGER.entering(getClass().getName(), "run");
    try
    {
      // Same v2 dispatch primitive as production (Invariant 6) — only the host-access policy and the world
      // authority inside ctx differ. The display is extracted while the context is still open.
      return RunScript.executeV2(source, ctx, ScriptContextFactory.SANDBOX_HOST_ACCESS,
        returnValue -> new SandboxRunResult(true, toDisplay(returnValue), world.journal(), null));
    }
    catch (PolyglotException e)
    {
      // A guest error (syntax, missing execute, or a throw inside execute). The journal holds whatever
      // effects were recorded before the throw. Health is untouched — this is authoring, not a live run.
      return new SandboxRunResult(false, null, world.journal(), toError(e));
    }
  }

  private static SandboxRunResult.Display toDisplay(Value result)
  {
    if (result == null || !result.hasMembers())
    {
      return null;
    }
    String title = member(result, "title", "getTitle");
    String image = member(result, "image", "getImage");
    String body = member(result, "body", "getBody");
    if (title == null && image == null && body == null)
    {
      return null;
    }
    return new SandboxRunResult.Display(title, image, body);
  }

  private static String member(Value result, String propertyName, String getterName)
  {
    if (result.hasMember(propertyName) && !result.getMember(propertyName).isNull())
    {
      return result.getMember(propertyName).asString();
    }
    if (result.hasMember(getterName) && result.getMember(getterName).canExecute())
    {
      Value value = result.getMember(getterName).execute();
      return value.isNull() ? null : value.asString();
    }
    return null;
  }

  private static SandboxRunResult.Error toError(PolyglotException e)
  {
    Integer line = null;
    Integer column = null;
    if (e.getSourceLocation() != null)
    {
      line = e.getSourceLocation().getStartLine();
      column = e.getSourceLocation().getStartColumn();
    }
    return new SandboxRunResult.Error(e.getMessage(), line, column);
  }
}
