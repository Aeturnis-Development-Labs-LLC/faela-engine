package mmud.services.websocket;

import java.io.IOException;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.security.Principal;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.websocket.EncodeException;
import jakarta.websocket.OnClose;
import jakarta.websocket.OnError;
import jakarta.websocket.OnMessage;
import jakarta.websocket.OnOpen;
import jakarta.websocket.Session;
import jakarta.websocket.server.ServerEndpoint;
import mmud.rest.webentities.Message;
import mmud.rest.webentities.MessageType;

/**
 * The websocket defined for real time chat communication among players that are playing the game.
 * Every instance of this class, corresponds to an active user chatting.
 * We are communicating via text, the {@link Message} class is encoded and decoded to JSON format.
 */
@ServerEndpoint(value = "/chat",
  decoders = MessageDecoder.class,
  encoders = MessageEncoder.class)
public class ChatLogEndPoint
{

  private static final Logger LOGGER = Logger.getLogger(ChatLogEndPoint.class.getName());

  private Session session;
  private static final Set<ChatLogEndPoint> chatEndpoints = new CopyOnWriteArraySet<>();
  private static final Map<String, String> users = new ConcurrentHashMap<>();
  public static boolean internalpong = true;

  @OnOpen
  public void onOpen(Session session) throws IOException, EncodeException
  {
    String username = session.getUserPrincipal().getName();
    LOGGER.finest(() -> "onOpen " + session.getId() + "," + username);
    // Get session and WebSocket connection
    this.session = session;
    chatEndpoints.add(this);
    users.put(session.getId(), username);

    Message message = new Message();
    message.from = username;
    message.content = username + " has entered the game.";
    message.type = MessageType.CHAT;
    broadcast(message);
  }

  @OnMessage
  public void onMessage(Session session, Message message) throws IOException, EncodeException
  {
    // Handle new messages
    message.from = users.get(session.getId());
    if (MessageType.PING.equals(message.type))
    {
      send(message.from, new Message(message.from, "pong", MessageType.PONG));
      return;
    }
    if (MessageType.INTERNALPING.equals(message.type))
    {
      if (internalpong)
      {
        send(message.from, new Message(message.from, "internalpong", MessageType.INTERNALPONG));
      }
      return;
    }
    broadcast(message);
  }

  @OnClose
  public void onClose(Session session)
  {
    // Resolve the username BEFORE removing the mapping. getUserPrincipal() can be null on an
    // abnormal close (e.g. the client toggling websockets off), so fall back to the users map.
    final Principal principal = session.getUserPrincipal();
    final String username = users.getOrDefault(session.getId(),
      principal != null ? principal.getName() : "Someone");
    LOGGER.finest(() -> "onClose " + session.getId() + "," + username);
    // WebSocket connection closes
    chatEndpoints.remove(this);
    users.remove(session.getId());
    Message message = new Message();
    message.from = username;
    message.content = username + " has left the game.";
    message.type = MessageType.CHAT;
    broadcast(message);
  }

  @OnError
  public void onError(Session session, Throwable throwable)
  {
    LOGGER.throwing("ChatLogEndPoint", "onError", throwable);
    // Do error handling here
  }

  public static void broadcast(Message message)
  {
    for (ChatLogEndPoint endpoint : chatEndpoints)
    {
      try
      {
        synchronized (endpoint)
        {
          endpoint.session.getBasicRemote().sendObject(message);
        }
      }
      catch (IOException | EncodeException | RuntimeException e)
      {
        // One unreachable/half-closed session must not sink the message for everyone else,
        // nor propagate out of the lifecycle method that triggered the broadcast. Drop the
        // dead endpoint and carry on. CopyOnWriteArraySet tolerates removal during iteration.
        LOGGER.log(Level.FINE, e, () -> "broadcast: dropping unreachable endpoint " + endpoint.session.getId());
        chatEndpoints.remove(endpoint);
        users.remove(endpoint.session.getId());
      }
    }
  }

  public static void send(String user, Message message) throws IOException, EncodeException
  {
    Optional<ChatLogEndPoint> endpointOpt = chatEndpoints
      .stream()
      // user-first equals: users.get(...) can be null mid-disconnect; this avoids the NPE.
      .filter(endpoint -> user.equals(users.get(endpoint.session.getId())))
      .findFirst();
    if (endpointOpt.isEmpty())
    {
      // LOGGER.severe("Chatlogendpoint not found for user %s".formatted(user));
      return;
    }
    synchronized (endpointOpt.get())
    {
      endpointOpt.get().session.getBasicRemote().sendObject(message);
    }
  }
}

