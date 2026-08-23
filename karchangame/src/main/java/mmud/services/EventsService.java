package mmud.services;

import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.ws.rs.core.Response;
import mmud.database.entities.characters.Administrator;
import mmud.database.entities.game.Event;
import mmud.database.entities.game.Method;
import mmud.database.entities.game.Room;
import mmud.database.entities.items.Item;
import mmud.exceptions.MudWebException;
import mmud.rest.services.EventsRestService;
import mmud.scripting.*;
import org.graalvm.polyglot.PolyglotException;

import java.util.logging.Logger;

public class EventsService
{
  private static final Logger LOGGER = Logger.getLogger(EventsService.class.getName());

  @Inject
  private LogService logService;

  @Inject
  private MethodHealthService methodHealthService;

  @PersistenceContext(unitName = "karchangamePU")
  private EntityManager em;

  @Inject
  private PersonService personService;

  @Inject
  private RoomsService roomsService;

  @Inject
  private ItemService itemService;

  @Inject
  private AttributeService attributeService;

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

  /**
   * Runs a single event, right now. Used by administrators for testing.
   *
   * @param aUser   the administrator running the event
   * @param eventid an event id, a number.
   */
  public void runSingleEvent(Administrator aUser, Integer eventid)
  {
    LOGGER.entering(this.getClass().getName(), "runSingleEvent");
    if (eventid == null)
    {
      throw new MudWebException(null, "Event id was empty.", Response.Status.BAD_REQUEST);
    }
    Event event = getEntityManager().find(Event.class, eventid);
    if (event == null)
    {
      throw new MudWebException(null, "Event was not found.", Response.Status.NOT_FOUND);
    }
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
    Method method = event.getMethod();
    final Long bindingId = event.getEventid() == null ? null : event.getEventid().longValue();
    try
    {
      // Dispatch through the engine (ADR-0001): v1 runs the legacy event path, v2 runs execute(ctx).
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
      // A4.3: a successful (admin-triggered) run resets the failure streak, if any.
      if (method.getFailureCount() > 0)
      {
        methodHealthService.recordSuccess(method.getName());
      }
    } catch (PolyglotException ex)
    {
      // Log it and record the failure toward the quarantine streak, then surface it to the admin.
      logService.writeLogException(ex);
      LOGGER.throwing(EventsRestService.class.getName(), "events()", ex);
      methodHealthService.recordFailure(method.getName(), ex);
      throw new MudWebException(aUser == null ? null : aUser.getName(), ex.getMessage(), ex, Response.Status.BAD_REQUEST);
    }
  }
}
