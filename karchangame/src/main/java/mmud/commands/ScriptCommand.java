/*
 * Copyright (C) 2014 maartenl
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
package mmud.commands;

import jakarta.ws.rs.core.Response;
import mmud.database.entities.characters.User;
import mmud.database.entities.game.DisplayInterface;
import mmud.database.entities.game.UserCommand;
import mmud.exceptions.MudException;
import mmud.exceptions.MudWebException;
import mmud.scripting.BehaviorEngine;
import mmud.services.MethodHealthService;
import org.graalvm.polyglot.PolyglotException;

import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The Script Command. Runs a script.
 *
 * @see mmud.Constants#getCommand
 */
public class ScriptCommand extends NormalCommand
{

  private static final Logger LOGGER = Logger.getLogger(ScriptCommand.class.getName());

  private final UserCommand theUserCommand;

  private final BehaviorEngine behaviorEngine;

  /**
   * Constructor for the script command.
   *
   * @param myCom data class containing information about the command.
   */
  ScriptCommand(UserCommand myCom, BehaviorEngine behaviorEngine)
  {
    super(myCom.getCommand());
    theUserCommand = myCom;
    this.behaviorEngine = behaviorEngine;
  }

  @Override
  public DisplayInterface run(String command, User aUser) throws MudException
  {
        /*
         Very hard to get right, but here's some info:
         - throwing an exception, means something's wrong (we can safely tell the user.)
         - returning null means, show the room
         - returning a Display, which implements DisplayInterface, means everything's fine.
         */
    LOGGER.entering(this.getClass().getName(), "run");
    final String methodName = theUserCommand.getMethodName().getName();
    final Long bindingId = theUserCommand.getId() == null ? null : theUserCommand.getId().longValue();
    try
    {
      // Dispatch through the engine (ADR-0001): v1 Behaviors run the unchanged legacy path, v2 run
      // execute(ctx). The engine reads method.getApiVersion() and getSrc() off the bound Behavior.
      DisplayInterface result = behaviorEngine.runCommand(theUserCommand.getMethodName(), aUser, command, bindingId);
      // A4.3: a successful run resets the failure streak — but only if there is one, so a healthy
      // Behavior does no health write at all.
      if (theUserCommand.getMethodName().getFailureCount() > 0)
      {
        recordSuccess(methodName);
      }
      return result == null ? aUser.getRoom() : result;
    } catch (PolyglotException ex)
    {
      final String logMessage = "Error executing method " + theUserCommand.getId() + " because of command " + command + " by user " + aUser.getName();
      Logger.getLogger(ScriptCommand.class.getName()).log(Level.SEVERE, logMessage, ex);
      getLogService().writeLogException(aUser, logMessage, ex);
      // A4.3: record the failure toward the consecutive-failure streak (quarantine at threshold). Isolated
      // so a health-write problem never masks the real script error the user needs to see.
      recordFailure(methodName, ex);
      throw new MudWebException(aUser.getName(), command, ex, Response.Status.BAD_REQUEST);
    }
  }

  private void recordSuccess(String methodName)
  {
    try
    {
      MethodHealthService health = getMethodHealthService();
      if (health != null)
      {
        health.recordSuccess(methodName);
      }
    } catch (RuntimeException healthEx)
    {
      LOGGER.log(Level.WARNING, "Could not record success health for behavior '" + methodName + "'.", healthEx);
    }
  }

  private void recordFailure(String methodName, PolyglotException ex)
  {
    try
    {
      MethodHealthService health = getMethodHealthService();
      if (health != null)
      {
        health.recordFailure(methodName, ex);
      }
    } catch (RuntimeException healthEx)
    {
      LOGGER.log(Level.WARNING, "Could not record failure health for behavior '" + methodName + "'.", healthEx);
    }
  }

}
