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
package mmud.scripting;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.List;

import mmud.scripting.entities.Room;
import org.graalvm.polyglot.Context;
import org.graalvm.polyglot.HostAccess;
import org.graalvm.polyglot.ResourceLimits;

/**
 * The single place that builds a GraalVM context for deputy-authored scripts, so <b>every</b>
 * execution path — production ({@link RunScript}), the Behavior Studio validate endpoint, and the
 * Studio sandbox test-run — shares the identical security envelope: an explicit host-access
 * allow-list, {@code allowHostClassLookup(false)} (no {@code Java.type(...)}), and a statement-count
 * {@link ResourceLimits} that aborts a runaway script. No path may be more permissive than another;
 * they differ only in <i>which</i> classes are allow-listed and <i>which</i> bindings are installed:
 * <ul>
 *   <li>production installs the live {@code persons/rooms/items/world} proxies and allow-lists the
 *       seven {@code mmud.scripting} API classes ({@link #PRODUCTION_HOST_ACCESS});</li>
 *   <li>validation installs <b>no</b> bindings (loading a Behavior must be pure — world interaction
 *       only begins inside an entry function), so a top-level reference to a binding is a clear
 *       {@code ReferenceError} and can mutate nothing;</li>
 *   <li>the sandbox installs capturing {@code Sandbox*} doubles and allow-lists those instead.</li>
 * </ul>
 * Centralising this here is the mechanical guarantee behind that invariant — a future change to the
 * envelope (limit, class-lookup policy, array/collection flags) changes it for all three at once.
 */
public final class ScriptContextFactory
{

  /**
   * Upper bound on the number of statements one deputy script may execute before the engine aborts
   * it with a {@code PolyglotException} (caught by the callers) instead of wedging the request thread.
   */
  public static final long STATEMENT_LIMIT = 10_000_000L;

  /**
   * Host-access policy for production scripts: the public methods of exactly the seven
   * {@code mmud.scripting} API classes and nothing else. See {@link RunScript} for the full rationale
   * (notably that {@code Object.getClass()} is deliberately not allow-listed).
   */
  public static final HostAccess PRODUCTION_HOST_ACCESS = buildHostAccess(List.of(
    Persons.class, Rooms.class, Items.class, World.class,
    mmud.scripting.entities.Person.class, Room.class, mmud.scripting.entities.Item.class));

  /**
   * Host-access policy for the Behavior Studio validate path: exposes <b>nothing</b> (no API classes).
   * Combined with installing no bindings, a validated source can call no host method and reach no live
   * world object — a top-level reference to {@code persons}/{@code rooms}/{@code items}/{@code world}
   * surfaces as a {@code ReferenceError} and can mutate nothing (Contract #5a).
   */
  public static final HostAccess VALIDATION_HOST_ACCESS = buildHostAccess(List.of());

  /**
   * Host-access policy for the Behavior Studio sandbox test-run (ADR-0002): the public methods of exactly
   * the seven {@code Sandbox*} doubles — the structural mirror of {@link #PRODUCTION_HOST_ACCESS}, differing
   * only in which classes are allow-listed (Invariant 2). A test-run therefore reaches the same JS-visible
   * surface as production, but every object behind it is a standalone double that touches no live world.
   */
  public static final HostAccess SANDBOX_HOST_ACCESS = buildHostAccess(List.of(
    mmud.scripting.sandbox.SandboxPersons.class, mmud.scripting.sandbox.SandboxRooms.class,
    mmud.scripting.sandbox.SandboxItems.class, mmud.scripting.sandbox.SandboxWorldProxy.class,
    mmud.scripting.sandbox.SandboxPerson.class, mmud.scripting.sandbox.SandboxRoom.class,
    mmud.scripting.sandbox.SandboxItem.class));

  private ScriptContextFactory()
  {
    // static factory
  }

  /**
   * Build a complete host-access allow-list exposing the public methods of exactly the given API
   * classes (plus the array/collection-crossing flags every scripting context needs), and nothing
   * else. Used for the production surface and, in the Studio sandbox, for the {@code Sandbox*} doubles.
   *
   * @param apiClasses the classes whose public methods the guest may call.
   * @return the host-access policy.
   */
  public static HostAccess buildHostAccess(List<Class<?>> apiClasses)
  {
    HostAccess.Builder builder = HostAccess.newBuilder()
      // Expose returned arrays/collections (e.g. Person.inventory(), Room.getItems()) to the guest;
      // these flags govern data crossing the boundary, not host reflection.
      .allowArrayAccess(true)
      .allowListAccess(true)
      .allowIterableAccess(true)
      .allowIteratorAccess(true)
      .allowMapAccess(true);
    for (Class<?> apiClass : apiClasses)
    {
      for (Method method : apiClass.getDeclaredMethods())
      {
        if (Modifier.isPublic(method.getModifiers()))
        {
          builder.allowAccess(method);
        }
      }
    }
    return builder.build();
  }

  /**
   * Build a fresh JS context with the shared envelope (no host class lookup + the statement limit) and
   * the given host-access policy. The caller installs whatever bindings the path requires (production:
   * the live proxies; validation: none; sandbox: the doubles) and is responsible for closing it.
   *
   * @param hostAccess the host-access allow-list for this context.
   * @return a new, open {@link Context} — close it (try-with-resources).
   */
  public static Context newContext(HostAccess hostAccess)
  {
    return Context.newBuilder("js")
      // Untrusted deputy scripts: expose only the allow-listed scripting API and forbid arbitrary Java
      // class lookup, so a script cannot reach java.lang.Runtime / reflection.
      .allowHostAccess(hostAccess)
      .allowHostClassLookup(className -> false)
      // Bound the work one script may do: a runaway (e.g. while(true){}) aborts with a
      // PolyglotException — caught by the callers — instead of wedging the request thread.
      .resourceLimits(ResourceLimits.newBuilder()
        .statementLimit(STATEMENT_LIMIT, null)
        .build())
      .build();
  }
}
