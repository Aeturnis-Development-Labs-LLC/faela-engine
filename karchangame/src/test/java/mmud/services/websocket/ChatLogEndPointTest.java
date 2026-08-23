/*
 * Copyright (C) 2026 Aeturnis Development Labs LLC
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
package mmud.services.websocket;

import java.io.IOException;
import java.lang.reflect.Field;
import java.security.Principal;
import java.util.Map;
import java.util.Set;

import jakarta.websocket.RemoteEndpoint;
import jakarta.websocket.Session;

import mmud.rest.webentities.Message;
import mmud.rest.webentities.MessageType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.mockito.ArgumentCaptor;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

/**
 * Regression tests for the disconnect-race defects fixed in {@link ChatLogEndPoint} (issue #312).
 * These exercise the static broadcast/send machinery directly by seeding the endpoint registry
 * via reflection, so no running websocket container is needed.
 */
public class ChatLogEndPointTest
{
  @BeforeMethod
  public void resetRegistry() throws Exception
  {
    endpoints().clear();
    users().clear();
  }

  /**
   * #312 core: closing a session whose principal is null (an abnormal close, e.g. the client
   * toggling websockets off) must not throw, and the "has left" broadcast must carry a resolved
   * (non-null) name taken from the users map before it is removed.
   */
  @Test
  public void onCloseWithNullPrincipalDoesNotThrowAndBroadcastsResolvedName() throws Exception
  {
    RemoteEndpoint.Basic aliceRemote = mock(RemoteEndpoint.Basic.class);
    register("alice-id", "Alice", aliceRemote);          // a listener that stays connected
    Session bobSession = register("bob-id", "Bob", mock(RemoteEndpoint.Basic.class)).getRight();
    ChatLogEndPoint bobEndpoint = lastRegistered;

    // Simulate the abnormal close: the principal is no longer available.
    when(bobSession.getUserPrincipal()).thenReturn(null);
    clearInvocations(aliceRemote);

    Throwable thrown = catchThrowable(() -> bobEndpoint.onClose(bobSession));

    assertThat(thrown).as("onClose must not throw on a null principal").isNull();
    assertThat(users()).doesNotContainKey("bob-id");
    assertThat(endpoints()).doesNotContain(bobEndpoint);

    ArgumentCaptor<Message> captor = ArgumentCaptor.forClass(Message.class);
    verify(aliceRemote, times(1)).sendObject(captor.capture());
    Message left = captor.getValue();
    assertThat(left.from).as("from must be resolved from users map, not null").isEqualTo("Bob");
    assertThat(left.content).contains("has left the game");
    assertThat(left.type).isEqualTo(MessageType.CHAT);
  }

  /**
   * #312: send() to a user whose users-map entry has already been removed (endpoint still in the
   * set) must be a clean no-op, not an NPE from users.get(...).equals(user).
   */
  @Test
  public void sendToDisconnectedUserIsNoOpNotNpe() throws Exception
  {
    RemoteEndpoint.Basic aliceRemote = mock(RemoteEndpoint.Basic.class);
    register("alice-id", "Alice", aliceRemote);
    // Race: the endpoint is still registered but the users entry is gone.
    users().remove("alice-id");
    clearInvocations(aliceRemote);

    Throwable thrown = catchThrowable(
      () -> ChatLogEndPoint.send("Alice", new Message("Alice", "hi", MessageType.CHAT)));

    assertThat(thrown).as("send must not NPE when the users entry is missing").isNull();
    verify(aliceRemote, never()).sendObject(any());
  }

  /**
   * #312: a single unreachable endpoint (its sendObject throws) must not sink the broadcast for
   * everyone else, and the dead endpoint should be pruned from the registry.
   */
  @Test
  public void broadcastSkipsAndPrunesDeadEndpointStillDeliversToOthers() throws Exception
  {
    RemoteEndpoint.Basic aliceRemote = mock(RemoteEndpoint.Basic.class);
    RemoteEndpoint.Basic bobRemote = mock(RemoteEndpoint.Basic.class);
    register("alice-id", "Alice", aliceRemote);
    ChatLogEndPoint bob = register("bob-id", "Bob", bobRemote).getLeft();
    doThrow(new IOException("boom")).when(bobRemote).sendObject(any());
    clearInvocations(aliceRemote);

    Message message = new Message("System", "hello all", MessageType.CHAT);
    Throwable thrown = catchThrowable(() -> ChatLogEndPoint.broadcast(message));

    assertThat(thrown).as("broadcast must never propagate a send failure").isNull();
    verify(aliceRemote, times(1)).sendObject(message);   // healthy endpoint still received it
    assertThat(endpoints()).as("dead endpoint pruned").doesNotContain(bob);
    assertThat(users()).doesNotContainKey("bob-id");
  }

  // --- helpers -------------------------------------------------------------

  /** The most recently registered endpoint, for tests that need a handle to it. */
  private ChatLogEndPoint lastRegistered;

  /**
   * Seeds a connected endpoint into the static registry with a mocked session and remote.
   * Returns a tiny pair so callers can grab either the endpoint or the session.
   */
  private Pair register(String sessionId, String username, RemoteEndpoint.Basic remote) throws Exception
  {
    Session session = mock(Session.class);
    when(session.getId()).thenReturn(sessionId);
    when(session.getBasicRemote()).thenReturn(remote);
    Principal principal = mock(Principal.class);
    when(principal.getName()).thenReturn(username);
    when(session.getUserPrincipal()).thenReturn(principal);

    ChatLogEndPoint endpoint = new ChatLogEndPoint();
    Field sessionField = ChatLogEndPoint.class.getDeclaredField("session");
    sessionField.setAccessible(true);
    sessionField.set(endpoint, session);

    endpoints().add(endpoint);
    users().put(sessionId, username);
    lastRegistered = endpoint;
    return new Pair(endpoint, session);
  }

  @SuppressWarnings("unchecked")
  private static Set<ChatLogEndPoint> endpoints() throws Exception
  {
    Field f = ChatLogEndPoint.class.getDeclaredField("chatEndpoints");
    f.setAccessible(true);
    return (Set<ChatLogEndPoint>) f.get(null);
  }

  @SuppressWarnings("unchecked")
  private static Map<String, String> users() throws Exception
  {
    Field f = ChatLogEndPoint.class.getDeclaredField("users");
    f.setAccessible(true);
    return (Map<String, String>) f.get(null);
  }

  private static final class Pair
  {
    private final ChatLogEndPoint left;
    private final Session right;

    private Pair(ChatLogEndPoint left, Session right)
    {
      this.left = left;
      this.right = right;
    }

    private ChatLogEndPoint getLeft()
    {
      return left;
    }

    private Session getRight()
    {
      return right;
    }
  }
}
