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
package mmud.rest.services.admin;

import java.io.StringReader;
import java.time.LocalDateTime;
import java.util.List;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Collectors;

import jakarta.annotation.security.DeclareRoles;
import jakarta.annotation.security.RolesAllowed;
import jakarta.json.Json;
import jakarta.json.JsonObject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import jakarta.ws.rs.core.UriInfo;
import mmud.database.entities.game.Admin;
import mmud.database.entities.game.Method;
import mmud.database.entities.game.Room;
import mmud.database.entities.game.UserCommand;
import mmud.exceptions.MudWebException;
import mmud.scripting.BehaviorValidator;
import mmud.scripting.ScriptContract;
import mmud.services.BehaviorBindings;
import mmud.rest.webentities.admin.AdminUserCommand;

/**
 * @author maartenl
 */
@DeclareRoles("deputy")
@RolesAllowed("deputy")
@Transactional
@Path("/administration/commands")
public class UserCommandsRestService
{

  private static final Logger LOGGER = Logger.getLogger(UserCommandsRestService.class.getName());

  @PersistenceContext(unitName = "karchangamePU")
  private EntityManager em;

  @Context
  private SecurityContext sc;

  @POST
  @Consumes(
    {
      MediaType.APPLICATION_JSON
    })
  @Produces(MediaType.APPLICATION_JSON)
  public String create(String json)
  {
    AdminUserCommand adminUserCommand = AdminUserCommand.fromJson(json);
    final String name = sc.getUserPrincipal().getName();
    checkPattern(name, adminUserCommand.command);
    Admin admin = getEntityManager().find(Admin.class, name);

    Room room = null;
    if (adminUserCommand.room != null)
    {
      room = getEntityManager().find(Room.class, adminUserCommand.room);
      if (room == null)
      {
        throw new MudWebException(name, "Room " + adminUserCommand.room + " not found.", Response.Status.NOT_FOUND);
      }
    }
    Method method = null;
    if (adminUserCommand.methodName != null)
    {
      method = getEntityManager().find(Method.class, adminUserCommand.methodName);
      if (method == null)
      {
        throw new MudWebException(name, "Method " + adminUserCommand.methodName + " not found.", Response.Status.NOT_FOUND);
      }
      // Binding-time entry-point check (Contract #4): a command dispatches command(...), so the target
      // Behavior must define it (with valid source). This is where the entry-point requirement is enforced
      // — the Behavior save gate reports a missing entry point only as advisory.
      String objection = BehaviorValidator.entryPointObjection(method.getSrc(), BehaviorBindings.entryPointFor(method, ScriptContract.COMMAND_ENTRY));
      if (objection != null)
      {
        throw new MudWebException(name, "Behavior '" + method.getName() + "' cannot back a command: " + objection + ".", Response.Status.BAD_REQUEST);
      }
    } else
    {
      throw new MudWebException(name, "Method not provided.", Response.Status.NOT_FOUND);
    }

    UserCommand userCommand = new UserCommand();
    userCommand.setCallable(adminUserCommand.callable);
    userCommand.setCommand(adminUserCommand.command);
    userCommand.setRoom(room);
    userCommand.setMethodName(method);
    userCommand.setCreation(LocalDateTime.now());
    userCommand.setOwner(admin);

    ValidationUtils.checkValidation(name, userCommand);
    getEntityManager().persist(userCommand);
    // Flush so the IDENTITY-generated id is populated on the entity before we read it (persist alone
    // leaves getId() null under this provider).
    getEntityManager().flush();
    // Return the DB-assigned id so the client can key the new row (and show it) without a full refresh.
    // Commands are number-keyed; without a body the UI showed "command null was added" with no id until
    // the list was reloaded. Returned as a String under @Produces(JSON): a bare Integer serialises to
    // 204/no-body under this JAX-RS runtime, and text/plain is refused (406) because the Angular client
    // sends Accept: application/json. The String writer emits the raw "5" — valid JSON the client parses
    // to a number (same approach as findRange).
    return String.valueOf(userCommand.getId());
  }

  /**
   * Authoritatively validate a command pattern with Java's regex engine (the same engine the runtime
   * uses to match commands) so the Studio can show an inline error instead of the deputy discovering it
   * only when the command silently never matches. The browser's {@code RegExp} is not identical to
   * {@code java.util.regex.Pattern}, so this — not the client — is the exact answer. Returns 200 with
   * {@code { ok, message, index }} (a validity <i>result</i>, not an error); the create/edit save paths
   * are the actual gate that refuses to persist an invalid pattern.
   */
  @POST
  @Path("validate-pattern")
  @Consumes(MediaType.APPLICATION_JSON)
  @Produces(MediaType.APPLICATION_JSON)
  public String validatePattern(String json)
  {
    final JsonObject request = Json.createReader(new StringReader(json)).readObject();
    final String pattern = request.getString("pattern", "");
    try
    {
      Pattern.compile(pattern);
      return Json.createObjectBuilder().add("ok", true).build().toString();
    } catch (PatternSyntaxException ex)
    {
      return Json.createObjectBuilder()
        .add("ok", false)
        .add("message", ex.getDescription() == null ? ex.getMessage() : ex.getDescription())
        .add("index", ex.getIndex())
        .build().toString();
    }
  }

  @PUT
  @Path("{id}")
  @Consumes(
    {
      MediaType.APPLICATION_JSON
    })

  public void edit(@PathParam("id") Integer id, String json)
  {
    AdminUserCommand adminUserCommand = AdminUserCommand.fromJson(json);
    final String name = sc.getUserPrincipal().getName();
    if (!id.equals(adminUserCommand.id))
    {
      throw new MudWebException(name, "UserCommand ids do not match.", Response.Status.BAD_REQUEST);
    }
    checkPattern(name, adminUserCommand.command);
    Room room = null;
    if (adminUserCommand.room != null)
    {
      room = getEntityManager().find(Room.class, adminUserCommand.room);
      if (room == null)
      {
        throw new MudWebException(name, "Room " + adminUserCommand.room + " not found.", Response.Status.NOT_FOUND);
      }
    }
    Method method = null;
    if (adminUserCommand.methodName != null)
    {
      method = getEntityManager().find(Method.class, adminUserCommand.methodName);
      if (method == null)
      {
        throw new MudWebException(name, "Method " + adminUserCommand.methodName + " not found.", Response.Status.NOT_FOUND);
      }
      // Binding-time entry-point check (Contract #4): a command dispatches command(...), so the target
      // Behavior must define it (with valid source). This is where the entry-point requirement is enforced
      // — the Behavior save gate reports a missing entry point only as advisory.
      String objection = BehaviorValidator.entryPointObjection(method.getSrc(), BehaviorBindings.entryPointFor(method, ScriptContract.COMMAND_ENTRY));
      if (objection != null)
      {
        throw new MudWebException(name, "Behavior '" + method.getName() + "' cannot back a command: " + objection + ".", Response.Status.BAD_REQUEST);
      }
    } else
    {
      throw new MudWebException(name, "Method not provided.", Response.Status.NOT_FOUND);
    }
    UserCommand userCommand = getEntityManager().find(UserCommand.class, adminUserCommand.id);

    if (userCommand == null)
    {
      throw new MudWebException(name, "UserCommand " + id + " not found.", Response.Status.NOT_FOUND);
    }
    Admin admin = (new OwnerHelper(getEntityManager())).authorize(name, userCommand);
    userCommand.setCommand(adminUserCommand.command);
    userCommand.setMethodName(method);
    userCommand.setRoom(room);
    userCommand.setCallable(adminUserCommand.callable);
    userCommand.setOwner(OwnerHelper.getNewOwner(adminUserCommand.owner, admin, getEntityManager()));
    ValidationUtils.checkValidation(name, userCommand);
  }

  @DELETE
  @Path("{id}")

  public void remove(@PathParam("id") Integer id)
  {
    final String name = sc.getUserPrincipal().getName();
    final UserCommand userCommand = getEntityManager().find(UserCommand.class, id);
    if (userCommand == null)
    {
      throw new MudWebException(name, "UserCommand " + id + " not found.", Response.Status.NOT_FOUND);
    }
    Admin admin = (new OwnerHelper(getEntityManager())).authorize(name, userCommand);
    getEntityManager().remove(userCommand);
  }

  @GET
  @Path("{id}")
  @Produces(
    {
      MediaType.APPLICATION_JSON
    })

  public String find(@PathParam("id") Integer id)
  {

    final String name = sc.getUserPrincipal().getName();
    UserCommand userCommand = getEntityManager().find(UserCommand.class, id);
    if (userCommand == null)
    {
      throw new MudWebException(name, "UserCommand " + id + " not found.", Response.Status.NOT_FOUND);
    }
    return new AdminUserCommand(userCommand).toJson();
  }

  @GET

  @Produces(
    {
      MediaType.APPLICATION_JSON
    })
  public Response findAll(@Context UriInfo info)
  {
    return Response.ok(StreamerHelper.getStream(getEntityManager(), AdminUserCommand.GET_QUERY)).build();
  }

  @GET
  @Path("{offset}/{pageSize}")
  @Produces(
          {
            MediaType.APPLICATION_JSON
          })

  public String findRange(@Context UriInfo info, @PathParam("offset") Integer offset,
          @PathParam("pageSize") Integer pageSize
  )
  {
    List<String> userCommands = null;
    userCommands = getEntityManager().createNativeQuery(AdminUserCommand.GET_QUERY)
            .setMaxResults(pageSize)
            .setFirstResult(offset)
            .getResultList();
    return "[" + userCommands.stream().collect(Collectors.joining(",")) + "]";
  }

  @GET
  @Path("count")
  @Produces("text/plain")

  public String count(@Context UriInfo info)
  {
    return String.valueOf(getEntityManager().createNamedQuery("UserCommand.countAll").getSingleResult());
  }

  /**
   * Refuse to persist a command whose pattern is not a valid Java regex — otherwise it would save
   * cleanly and simply never match at runtime. The server is the gate (the Studio's inline check is
   * advisory). Null/blank is left to bean-validation.
   */
  private void checkPattern(String name, String pattern)
  {
    if (pattern == null)
    {
      return;
    }
    try
    {
      Pattern.compile(pattern);
    } catch (PatternSyntaxException ex)
    {
      String message = ex.getDescription() == null ? ex.getMessage() : ex.getDescription();
      throw new MudWebException(name, "Invalid command pattern: " + message, Response.Status.BAD_REQUEST);
    }
  }

  private EntityManager getEntityManager()
  {
    return em;
  }

}
