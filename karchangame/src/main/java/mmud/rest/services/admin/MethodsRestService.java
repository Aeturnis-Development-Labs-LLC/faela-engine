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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import jakarta.annotation.security.DeclareRoles;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.json.Json;
import jakarta.json.JsonArrayBuilder;
import jakarta.json.JsonObjectBuilder;
import jakarta.json.bind.JsonbBuilder;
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
import mmud.database.entities.game.BehaviorRevision;
import mmud.database.entities.game.Event;
import mmud.database.entities.game.Method;
import mmud.database.entities.game.UserCommand;
import mmud.exceptions.MudWebException;
import mmud.rest.webentities.admin.AdminBehaviorRevision;
import mmud.rest.webentities.admin.AdminMethod;
import mmud.rest.webentities.admin.AdminUserCommand;
import mmud.scripting.BehaviorValidator;
import mmud.scripting.ExecutionContext;
import mmud.scripting.ScriptContract;
import mmud.scripting.sandbox.ProductionSandboxSource;
import mmud.scripting.sandbox.SandboxItems;
import mmud.scripting.sandbox.SandboxPerson;
import mmud.scripting.sandbox.SandboxPersons;
import mmud.scripting.sandbox.SandboxRoom;
import mmud.scripting.sandbox.SandboxRooms;
import mmud.scripting.sandbox.SandboxRunResult;
import mmud.scripting.sandbox.SandboxRunner;
import mmud.scripting.sandbox.SandboxTestRequest;
import mmud.scripting.sandbox.SandboxWorld;
import mmud.scripting.sandbox.SandboxWorldProxy;
import mmud.scripting.sandbox.SideEffect;
import mmud.services.BehaviorBindings;
import mmud.services.LogService;
import mmud.services.MethodHealthService;

/**
 * @author maartenl
 */
@DeclareRoles("deputy")
@RolesAllowed("deputy")
@Transactional
@Path("/administration/methods")
public class MethodsRestService
{

  private static final Logger LOGGER = Logger.getLogger(MethodsRestService.class.getName());

  @PersistenceContext(unitName = "karchangamePU")
  private EntityManager em;

  @Inject
  private LogService logService;

  @Inject
  private MethodHealthService methodHealthService;

  @Context
  private SecurityContext sc;

  @POST
  @Consumes(
    {
      MediaType.APPLICATION_JSON
    })
  public void create(String json)
  {
    AdminMethod adminMethod = AdminMethod.fromJson(json);
    final String name = sc.getUserPrincipal().getName();
    Admin admin = getEntityManager().find(Admin.class, name);

    Method method = new Method();
    method.setName(adminMethod.name);
    method.setSrc(adminMethod.src);
    final LocalDateTime now = LocalDateTime.now();
    method.setCreation(now);
    method.setModified(now);
    method.setEditor(name);
    method.setVersion(BigDecimal.ONE);
    method.setOwner(admin);
    // ADR-0001: the contract version is chosen at create (default 1) and immutable via edit. Closed set.
    int apiVersion = adminMethod.apiVersion == 0 ? 1 : adminMethod.apiVersion;
    if (apiVersion != 1 && apiVersion != 2)
    {
      throw new MudWebException(name, "Unsupported Behavior apiVersion " + apiVersion + " (expected 1 or 2).", Response.Status.BAD_REQUEST);
    }
    method.setApiVersion(apiVersion);
    // Server is the gate (Contract #1): syntactically-invalid source cannot be persisted. A brand-new
    // Behavior is unbound, so no entry point is required yet — syntax validity is the whole test here.
    checkSource(name, adminMethod.src, Set.of());
    ValidationUtils.checkValidation(name, method);
    getEntityManager().persist(method);
    // First immutable revision, for the created source (A4.2).
    method.setCurrentRevisionId(writeRevision(method, name, now));
    logService.writeDeputyLog(admin, "New method '" + method.getName() + "' created.");
  }

  @PUT
  @Path("{id}")
  @Consumes(
    {
      MediaType.APPLICATION_JSON
    })
  public void edit(@PathParam("id") String id, String json)
  {
    AdminMethod adminMethod = AdminMethod.fromJson(json);
    final String name = sc.getUserPrincipal().getName();
    if (!id.equals(adminMethod.name))
    {
      throw new MudWebException(name, "Method names do not match.", Response.Status.BAD_REQUEST);
    }
    Method method = getEntityManager().find(Method.class, adminMethod.name);

    if (method == null)
    {
      throw new MudWebException(name, "Method " + id + " not found.", Response.Status.NOT_FOUND);
    }
    Admin admin = (new OwnerHelper(getEntityManager())).authorize(name, method);
    final LocalDateTime now = LocalDateTime.now();
    method.setSrc(adminMethod.src);
    method.setOwner(OwnerHelper.getNewOwner(adminMethod.owner, admin, getEntityManager()));
    method.increaseVersion();
    method.setModified(now);
    method.setEditor(name);
    // Server is the gate (Contract #1): reject syntactically-invalid source. A missing required entry
    // point is reported by the validate endpoint but is NOT a save blocker — editing a Behavior that is
    // still missing an entry point (e.g. a legacy one bound to both a command and an event) must not be
    // blocked by an unrelated change; the binding-creation check and runtime quarantine cover that drift.
    checkSource(name, adminMethod.src, BehaviorBindings.requiredEntryPoints(id, getEntityManager()));
    ValidationUtils.checkValidation(name, method);
    // A new immutable revision for the incoming source; point the Behavior at it (A4.2).
    method.setCurrentRevisionId(writeRevision(method, name, now));
  }

  /**
   * Persist an immutable {@link BehaviorRevision} for the Behavior's current source at its current
   * version, attributed to the acting deputy, and return its generated id. Flushed so the caller can
   * point {@code Method.currentRevisionId} at it.
   */
  private Long writeRevision(Method method, String author, LocalDateTime when)
  {
    BehaviorRevision revision = new BehaviorRevision(method.getName(), method.getVersion(), method.getSrc(), author, when);
    getEntityManager().persist(revision);
    getEntityManager().flush();
    return revision.getId();
  }

  @DELETE
  @Path("{id}")

  public void remove(@PathParam("id") String id)
  {
    final String name = sc.getUserPrincipal().getName();
    final Method method = getEntityManager().find(Method.class, id);
    if (method == null)
    {
      throw new MudWebException(name, "Method " + id + " not found.", Response.Status.NOT_FOUND);
    }
    Admin admin = (new OwnerHelper(getEntityManager())).authorize(name, method);
    // Dependency guard: a Behavior that still backs a command or a scheduled event may not be deleted
    // (the FK would fail anyway, with an opaque 500). Refuse with an informative 409 so the Studio can
    // show the deputy exactly which bindings to remove first. The server is the boundary, not the UI.
    List<UserCommand> commands = getEntityManager()
      .createNamedQuery("UserCommand.findByMethodName", UserCommand.class)
      .setParameter("methodname", id).getResultList();
    List<Event> events = getEntityManager()
      .createQuery("SELECT e FROM Event e WHERE e.method.name = :name", Event.class)
      .setParameter("name", id).getResultList();
    if (!commands.isEmpty() || !events.isEmpty())
    {
      String commandIds = commands.stream().map(c -> "#" + c.getId()).collect(Collectors.joining(", "));
      String eventIds = events.stream().map(e -> "#" + e.getEventid()).collect(Collectors.joining(", "));
      String detail = "Behavior '" + id + "' is still in use and cannot be deleted."
        + (commands.isEmpty() ? "" : " Commands: " + commandIds + ".")
        + (events.isEmpty() ? "" : " Schedules: " + eventIds + ".")
        + " Remove those bindings first.";
      throw new MudWebException(name, detail, Response.Status.CONFLICT);
    }
    getEntityManager().remove(method);
  }

  /**
   * The scripting engine's contract (bindings + entry points) as a single source of truth for the
   * Behavior Studio validator/editor. Literal path — matched ahead of the {@code {id}} template.
   */
  @GET
  @Path("contract")
  @Produces(
    {
      MediaType.APPLICATION_JSON
    })
  public String contract()
  {
    return ScriptContract.toJson();
  }

  /**
   * Server-authoritative validation of a candidate Behavior source (A4.4a) — path-independent so a
   * <b>new/unsaved</b> Behavior can be validated before Create. Literal path, matched ahead of the
   * {@code {id}} template. Evaluates the source with no bindings (Contract #5a — nothing world-facing is
   * in scope, so it can mutate nothing) and reports syntax validity (+ line/column) and how the defined
   * entry points compare to those the Behavior's bindings require. For an existing name the required set
   * is derived from live bindings (ignoring any client claim); a new/unbound name requires none.
   */
  @POST
  @Path("validate")
  @Consumes(
    {
      MediaType.APPLICATION_JSON
    })
  @Produces(
    {
      MediaType.APPLICATION_JSON
    })
  public String validate(String json)
  {
    AdminMethod adminMethod = AdminMethod.fromJson(json);
    Set<String> required = Set.of();
    if (adminMethod.name != null && getEntityManager().find(Method.class, adminMethod.name) != null)
    {
      required = BehaviorBindings.requiredEntryPoints(adminMethod.name, getEntityManager());
    }
    return BehaviorValidator.validate(adminMethod.src, required).toJson();
  }

  /**
   * The save gate (Contract #1): refuse to persist a Behavior whose source does not parse/evaluate.
   * A missing required entry point is deliberately <b>not</b> enforced here (only reported by
   * {@link #validate}) — see the edit-path comment for why.
   */
  private void checkSource(String name, String source, Set<String> required)
  {
    BehaviorValidator.ValidationReport report = BehaviorValidator.validate(source, required);
    if (!report.syntaxOk())
    {
      String where = report.errorLine() != null
        ? " (line " + report.errorLine() + (report.errorColumn() != null ? ", column " + report.errorColumn() : "") + ")"
        : "";
      throw new MudWebException(name, "Behavior source is invalid" + where + ": " + report.errorMessage(), Response.Status.BAD_REQUEST);
    }
  }

  @GET
  @Path("{id}")
  @Produces(
    {
      MediaType.APPLICATION_JSON
    })

  public String find(@PathParam("id") String id)
  {

    final String name = sc.getUserPrincipal().getName();
    Method method = getEntityManager().find(Method.class, id);
    if (method == null)
    {
      throw new MudWebException(name, "Method " + id + " not found.", Response.Status.NOT_FOUND);
    }
    return new AdminMethod(method).toJson();
  }

  @GET
  @Path("{id}/commands")
  @Produces(
    {
      MediaType.APPLICATION_JSON
    })

  public String getCommands(@PathParam("id") String id)
  {
    final String name = sc.getUserPrincipal().getName();
    final List<UserCommand> userCommands = getEntityManager().createNamedQuery("UserCommand.findByMethodName").setParameter("methodname", id).getResultList();
    List<AdminUserCommand> adminCommands = userCommands.stream().map(AdminUserCommand::new).collect(Collectors.toList());
    return JsonbBuilder.create().toJson(adminCommands);
  }

  /**
   * The Behavior's immutable revision history (newest version first) for the Studio's History tab.
   */
  @GET
  @Path("{id}/history")
  @Produces(
    {
      MediaType.APPLICATION_JSON
    })
  public String history(@PathParam("id") String id)
  {
    final List<BehaviorRevision> revisions = getEntityManager()
      .createNamedQuery("BehaviorRevision.findByName", BehaviorRevision.class)
      .setParameter("name", id).getResultList();
    List<AdminBehaviorRevision> dtos = revisions.stream().map(AdminBehaviorRevision::new).collect(Collectors.toList());
    return JsonbBuilder.create().toJson(dtos);
  }

  /**
   * Release a Behavior from quarantine (a deputy action): clears the quarantine flag and resets the
   * consecutive-failure streak so the Behavior is eligible to run again. Returns the refreshed Behavior.
   */
  @POST
  @Path("{id}/release")
  @Produces(
    {
      MediaType.APPLICATION_JSON
    })
  public String release(@PathParam("id") String id)
  {
    final String name = sc.getUserPrincipal().getName();
    Method method = getEntityManager().find(Method.class, id);
    if (method == null)
    {
      throw new MudWebException(name, "Method " + id + " not found.", Response.Status.NOT_FOUND);
    }
    Admin admin = (new OwnerHelper(getEntityManager())).authorize(name, method);
    methodHealthService.release(id);
    logService.writeDeputyLog(admin, "Behavior '" + id + "' released from quarantine.");
    // Re-read the (independently-committed) health state for the response.
    getEntityManager().refresh(method);
    return new AdminMethod(method).toJson();
  }

  /**
   * Sandbox test-run (ADR-0002): execute the <b>editor-buffer</b> source (ephemeral — never persisted)
   * against standalone {@code Sandbox*} doubles and return the display plus the ordered journal of side
   * effects it <i>would</i> have caused, with zero effect on the live world. The persisted Behavior supplies
   * only its {@code apiVersion} (the client cannot forge it). Health-neutral: {@code MethodHealthService} is
   * never touched, so a deliberately-failing test cannot degrade or quarantine the live Behavior — and a
   * quarantined Behavior stays testable.
   *
   * <p>The trigger/focus matrix is enforced server-side (400 on an impossible context), and the
   * REPEATABLE-READ precondition behind the transaction-consistent-snapshot guarantee (Invariant 12) is
   * verified fail-closed before anything runs.
   */
  @POST
  @Path("{id}/test")
  @Consumes(
    {
      MediaType.APPLICATION_JSON
    })
  @Produces(
    {
      MediaType.APPLICATION_JSON
    })
  public String test(@PathParam("id") String id, String json)
  {
    final String name = sc.getUserPrincipal().getName();
    SandboxTestRequest request = SandboxTestRequest.fromJson(json);
    String invalid = request.validationError();
    if (invalid != null)
    {
      throw new MudWebException(name, invalid, Response.Status.BAD_REQUEST);
    }
    // apiVersion comes from the persisted row, never the client (Invariant 8).
    Method method = getEntityManager().find(Method.class, id);
    if (method == null)
    {
      throw new MudWebException(name, "Method " + id + " not found.", Response.Status.NOT_FOUND);
    }
    if (method.getApiVersion() != 2)
    {
      throw new MudWebException(name, "The sandbox test-run currently supports only apiVersion 2 Behaviors; '"
        + id + "' is v" + method.getApiVersion() + " (v1 sandbox is a later slice).", Response.Status.BAD_REQUEST);
    }
    assertRepeatableRead(name);

    SandboxWorld world = new SandboxWorld(new ProductionSandboxSource(getEntityManager()));
    ExecutionContext ctx = buildSandboxContext(name, request, world);
    SandboxRunResult result = new SandboxRunner().run(ctx, request.source(), world);
    return sandboxResultToJson(result);
  }

  /**
   * Fail-closed check that the sandbox's transaction observes REPEATABLE READ, so its lazily-materialised
   * reads see one consistent snapshot (ADR-0002 §2, Invariant 12). If a future JDBC-pool or engine change
   * weakened isolation, this reds the request rather than silently degrading the snapshot claim.
   */
  private void assertRepeatableRead(String actor)
  {
    Object isolation = getEntityManager().createNativeQuery("SELECT @@transaction_isolation").getSingleResult();
    String level = String.valueOf(isolation).replace('-', '_').toUpperCase();
    if (!"REPEATABLE_READ".equals(level))
    {
      throw new MudWebException(actor, "The sandbox needs REPEATABLE READ isolation for a consistent snapshot,"
        + " but the connection reports '" + isolation + "'. Refusing to run (fail-closed).",
        Response.Status.INTERNAL_SERVER_ERROR);
    }
  }

  /**
   * Build the sandbox {@code ctx} for the requested trigger/focus (the matrix is already validated), using
   * the same {@link ExecutionContext} shape production uses (holding {@code Sandbox*} doubles). A focus the
   * live engine could not produce — an actor who is not currently playing, or a missing room — is a 400.
   */
  private ExecutionContext buildSandboxContext(String actorName, SandboxTestRequest request, SandboxWorld world)
  {
    LocalDateTime now = request.now() == null || request.now().isBlank()
      ? LocalDateTime.now() : LocalDateTime.parse(request.now());
    SandboxPersons persons = new SandboxPersons(world);
    SandboxRooms rooms = new SandboxRooms(world);
    SandboxItems items = new SandboxItems(world);
    SandboxWorldProxy worldProxy = new SandboxWorldProxy(world);

    if (request.parseTrigger() == ExecutionContext.TriggerKind.COMMAND)
    {
      SandboxPerson actor = world.findPlayingPerson(request.focusId());
      if (actor == null)
      {
        throw new MudWebException(actorName, "The acting person '" + request.focusId()
          + "' is not currently playing, so a command cannot be tested with them as actor.", Response.Status.BAD_REQUEST);
      }
      return ExecutionContext.forCommandRaw(null, actor, actor.getRoom(), request.command(),
        persons, rooms, items, worldProxy, now);
    }
    // SCHEDULE
    SandboxTestRequest.FocusType focus = request.parseFocus();
    SandboxPerson subject = null;
    SandboxRoom room = null;
    if (focus == SandboxTestRequest.FocusType.PERSON)
    {
      subject = world.findPlayingPerson(request.focusId());
      if (subject == null)
      {
        throw new MudWebException(actorName, "The focused person '" + request.focusId()
          + "' is not currently playing.", Response.Status.BAD_REQUEST);
      }
      room = subject.getRoom();
    }
    else if (focus == SandboxTestRequest.FocusType.ROOM)
    {
      long roomId;
      try
      {
        roomId = Long.parseLong(request.focusId());
      }
      catch (NumberFormatException e)
      {
        throw new MudWebException(actorName, "focusId '" + request.focusId() + "' is not a room id.", Response.Status.BAD_REQUEST);
      }
      room = world.findRoom(roomId);
      if (room == null)
      {
        throw new MudWebException(actorName, "Room '" + request.focusId() + "' not found.", Response.Status.BAD_REQUEST);
      }
    }
    return ExecutionContext.forScheduleRaw(null, subject, room, persons, rooms, items, worldProxy, now);
  }

  /** Serialise a {@link SandboxRunResult} to the Studio's {@code {ok, display?, sideEffects, error?}} shape. */
  private String sandboxResultToJson(SandboxRunResult result)
  {
    JsonObjectBuilder root = Json.createObjectBuilder().add("ok", result.ok());
    if (result.display() != null)
    {
      JsonObjectBuilder display = Json.createObjectBuilder();
      addIfPresent(display, "title", result.display().title());
      addIfPresent(display, "image", result.display().image());
      addIfPresent(display, "body", result.display().body());
      root.add("display", display);
    }
    JsonArrayBuilder effects = Json.createArrayBuilder();
    for (SideEffect effect : result.sideEffects())
    {
      JsonObjectBuilder detail = Json.createObjectBuilder();
      for (var entry : effect.detail().entrySet())
      {
        addDetailValue(detail, entry.getKey(), entry.getValue());
      }
      effects.add(Json.createObjectBuilder()
        .add("kind", effect.kind().name())
        .add("target", effect.targetLabel())
        .add("detail", detail));
    }
    root.add("sideEffects", effects);
    if (result.error() != null)
    {
      JsonObjectBuilder error = Json.createObjectBuilder();
      addIfPresent(error, "message", result.error().message());
      if (result.error().line() != null)
      {
        error.add("line", result.error().line());
      }
      if (result.error().column() != null)
      {
        error.add("column", result.error().column());
      }
      root.add("error", error);
    }
    return root.build().toString();
  }

  private static void addIfPresent(JsonObjectBuilder builder, String key, String value)
  {
    if (value != null)
    {
      builder.add(key, value);
    }
  }

  private static void addDetailValue(JsonObjectBuilder builder, String key, Object value)
  {
    switch (value)
    {
      case null -> builder.addNull(key);
      case Integer i -> builder.add(key, i);
      case Long l -> builder.add(key, l);
      default -> builder.add(key, value.toString());
    }
  }

  @GET
  @Produces(
    {
      MediaType.APPLICATION_JSON
    })
  public Response findAll(@Context UriInfo info)
  {
    return Response.ok(StreamerHelper.getStream(getEntityManager(), AdminMethod.GET_QUERY)).build();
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
    List<String> methods = getEntityManager().createNativeQuery(AdminMethod.GET_QUERY)
      .setMaxResults(pageSize)
      .setFirstResult(offset)
      .getResultList();
    return "[" + String.join(",", methods) + "]";
  }

  @GET
  @Path("count")
  @Produces("text/plain")

  public String count(@Context UriInfo info)
  {
    return String.valueOf(getEntityManager().createNamedQuery("Method.countAll").getSingleResult());
  }

  private EntityManager getEntityManager()
  {
    return em;
  }

}
