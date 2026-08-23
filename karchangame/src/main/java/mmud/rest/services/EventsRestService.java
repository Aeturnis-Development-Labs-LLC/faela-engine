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
package mmud.rest.services;

import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response;
import mmud.database.entities.characters.User;
import mmud.database.entities.game.Event;
import mmud.database.entities.game.Method;
import mmud.database.entities.game.Room;
import mmud.database.entities.items.Item;
import mmud.exceptions.MudWebException;
import mmud.scripting.*;
import mmud.services.*;
import org.graalvm.polyglot.PolyglotException;

import java.time.LocalDateTime;
import java.util.Calendar;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Takes care of all the events.
 *
 * @author maartenl
 * @plantuml <!--
 * class EventsBean
 * EventsBean : +events()
 * -->
 */
@Transactional
@Path("/crontab/events")
public class EventsRestService
{

  public static final String LOCALHOST = "localhost";
  public static final String ONLY_LOCALHOST_MAY_ACCESS_THIS = "Only localhost may access this.";
  @Inject
  private PersonService personService;
  @Inject
  private ItemService itemService;
  @Inject
  private RoomsService roomsService;
  @Inject
  private AttributeService attributeService;
  @Inject
  private EventsService eventsService;
  @Inject
  private LogService logService;
  @Inject
  private IdleUsersService idleUsersService;
  @Inject
  private MethodHealthService methodHealthService;

  @PersistenceContext(unitName = "karchangamePU")
  private EntityManager em;

  /**
   * Returns the entity manager of JPA. This is defined in
   * build/web/WEB-INF/classes/META-INF/persistence.xml.
   *
   * @return EntityManager
   */
  protected EntityManager getEntityManager()
  {
    return em;
  }

  private static final Logger LOGGER = Logger.getLogger(EventsRestService.class.getName());

  @GET
  @Path("{eventid}")
  public String runSingleEvent(@PathParam("eventid") Integer eventid, @Context HttpServletRequest request)
  {
    if (!request.getRequestURL().toString().contains(LOCALHOST))
    {
      throw new MudWebException("root", ONLY_LOCALHOST_MAY_ACCESS_THIS, Response.Status.FORBIDDEN);
    }
    Object[] objects = {eventid, request.getRequestURL()};
    LOGGER.log(Level.INFO, "Run single event {0}. (accessed {1})", objects);
    if (eventid >= 0)
    {
      eventsService.runSingleEvent(null, eventid);
    }
    return "Ok";
  }

  /**
   * Runs every minute, looks up which user-defined event to execute now. So,
   * this takes care of the events that have been dictated by the deputies.
   *
   * @return always "400"
   * @throws java.lang.IllegalAccessException            an exception because of javascript
   * @throws java.lang.InstantiationException            an exception because of javascript
   * @throws java.lang.reflect.InvocationTargetException an exception because of javascript
   */
  @GET
  public Response events(@Context HttpServletRequest request)
  {
    if (!request.getRequestURL().toString().contains(LOCALHOST))
    {
      throw new MudWebException("root", ONLY_LOCALHOST_MAY_ACCESS_THIS, Response.Status.FORBIDDEN);
    }
    if (idleUsersService.isNobodyPlaying())
    {
      return Response.ok().build();
    }
    Object[] objects = {LocalDateTime.now(), request.getRequestURL()};
    LOGGER.log(Level.INFO, "Events scheduled at time {0}. (accessed {1})", objects);
    // logBean.writeLog(null, "Events scheduled at time " + LocalDateTime.now() + ".");
    Query query = getEntityManager().createNamedQuery("Event.list");
    Calendar calendar = Calendar.getInstance();
    query.setParameter("month", calendar.get(Calendar.MONTH));
    query.setParameter("dayofmonth", calendar.get(Calendar.DAY_OF_MONTH));
    query.setParameter("dayofweek", calendar.get(Calendar.DAY_OF_WEEK));
    query.setParameter("hour", calendar.get(Calendar.HOUR_OF_DAY));
    query.setParameter("minute", calendar.get(Calendar.MINUTE));
    List<Event> list = query.getResultList();
    Persons persons = new Persons(personService);
    Rooms rooms = new Rooms(new RoomsInterface()
    {
      @Override
      public Room find(Long id)
      {
        return roomsService.find(id);
      }
    });
    Items items = new Items(new ItemsInterface()
    {
      @Override
      public Item createItem(long itemdefnr)
      {
        return itemService.createItem(itemdefnr);
      }
    });
    World world = new World(new WorldInterface()
    {
      @Override
      public String getAttribute(String name)
      {
        return attributeService.getAttribute(name);
      }
    });
    BehaviorEngine behaviorEngine = new BehaviorEngine(persons, rooms, items, world, logService);
    for (Event event : list)
    {
      // LOGGER.log(Level.INFO, "Event {0} executed.", event.getEventid());
      Method method = event.getMethod();
      // A4.3: a quarantined Behavior is skipped on the event path (it keeps failing) until a deputy
      // releases it — the built-in "turn this event off" the old TODOs wanted, but recoverable.
      if (method.isQuarantined())
      {
        LOGGER.log(Level.FINE, "Event {0} skipped: behavior ''{1}'' is quarantined.", new Object[]{event.getEventid(), method.getName()});
        continue;
      }
      logService.writeLog("Event " + event.getEventid() + " executed.");
      try
      {
        final Long bindingId = event.getEventid() == null ? null : event.getEventid().longValue();
        if (event.getRoom() != null)
        {
          behaviorEngine.runEvent(method, event.getRoom(), bindingId);
        } else if (event.getPerson() != null)
        {
          behaviorEngine.runEvent(method, event.getPerson(), bindingId);
        } else
        {
          behaviorEngine.runEvent(method, bindingId);
        }
        // A4.3: reset the failure streak on success — only if there is one (healthy events stay write-free).
        if (method.getFailureCount() > 0)
        {
          methodHealthService.recordSuccess(method.getName());
        }
      } catch (PolyglotException ex)
      {
        // Log it, record the failure toward the quarantine streak, and keep going with the next event.
        String logMessage = String.format("events(event=%d, method=%s)", event.getEventid(), method.getName());
        logService.writeLogException(logMessage, ex);
        LOGGER.throwing(EventsRestService.class.getName(), logMessage, ex);
        methodHealthService.recordFailure(method.getName(), ex);
      }
    }
    return Response.ok().build();
  }
  // TODO : scheduler that cleans up people, runs at midnight
  // TODO : scheduler that increments item durability, runs at high noon?
  // TODO : fighting scheduler (second = "*/2") -> bad idea, fix this differently, with a dedicated server thing

  /**
   * Started once an hour, and computes who has been idle too long.
   *
   * @return always "400".
   */
  @GET
  @Path("idles")
  public Response executeIdleCleanup(@Context HttpServletRequest request)
  {
    if (!request.getRequestURL().toString().contains(LOCALHOST))
    {
      throw new MudWebException("root", ONLY_LOCALHOST_MAY_ACCESS_THIS, Response.Status.FORBIDDEN);
    }
    LOGGER.log(Level.INFO, "Idle cleanup. (accessed {0})", request.getRequestURL());
    var query = getEntityManager().createNamedQuery("User.who", User.class);
    List<User> list = query.getResultList();
    List<String> idleUsers = idleUsersService.getIdleUsers();
    for (User user : list)
    {
      if (idleUsers.contains(user.getName()))
      {
        final String message = "executeIdleCleanup(): " + user.getName() + " was idle for " + idleUsersService.getIdleTime(user.getName()) + " minutes. Deactivated.";
        LOGGER.info(message);
        logService.writeLog(message);
        CommunicationService.getCommunicationService(user.getRoom()).sendMessageExcl(user, "%SNAME fade%VERB2 slowly from existence.<br/>\r\n");
        user.deactivate();
      }
    }
    return Response.ok().build();
  }

}
