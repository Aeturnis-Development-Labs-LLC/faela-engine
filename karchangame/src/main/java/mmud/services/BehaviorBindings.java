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
package mmud.services;

import java.util.LinkedHashSet;
import java.util.Set;

import jakarta.persistence.EntityManager;
import mmud.database.entities.game.Method;
import mmud.scripting.ScriptContract;

/**
 * Derives which script entry points a Behavior (Method) is <b>required</b> to define, from the
 * bindings that reference it — the rule behind the Behavior-Studio validator (a Behavior's obligations
 * come from how it is used, not from a declared "type"):
 * <ul>
 *   <li>referenced by ≥1 command (a {@code UserCommand}) ⇒ it must define {@code command(...)};</li>
 *   <li>referenced by ≥1 schedule (an {@code Event}) ⇒ it must define {@code event(...)};</li>
 *   <li>referenced by both ⇒ both (a Behavior may define both);</li>
 *   <li>referenced by neither (unbound) ⇒ nothing is required — syntactic validity is enough.</li>
 * </ul>
 * The returned strings are the engine's own entry-point names ({@link ScriptContract#COMMAND_ENTRY} /
 * {@link ScriptContract#EVENT_ENTRY}), so this stays in step with the contract's single source.
 */
public final class BehaviorBindings
{

  private BehaviorBindings()
  {
    // static helper
  }

  /**
   * The entry-point functions the given Behavior must define, given its current bindings <b>and its
   * contract version</b> (ADR-0001). For a v2 Behavior every binding requires the single {@code execute}
   * entry point; for v1 a command binding requires {@code command} and a schedule requires {@code event}.
   *
   * @param methodName the Behavior (Method) name.
   * @param em         an entity manager to query the bindings and the Behavior.
   * @return an insertion-ordered set of required entry points; empty when unbound (or unknown).
   */
  public static Set<String> requiredEntryPoints(String methodName, EntityManager em)
  {
    Set<String> required = new LinkedHashSet<>();
    boolean hasCommand = count(em, "SELECT COUNT(c) FROM UserCommand c WHERE c.methodName.name = :name", methodName) > 0;
    boolean hasEvent = count(em, "SELECT COUNT(e) FROM Event e WHERE e.method.name = :name", methodName) > 0;
    Method method = em.find(Method.class, methodName);
    if (method != null && method.getApiVersion() >= 2)
    {
      // v2: one entry point regardless of which kind of binding fires it.
      if (hasCommand || hasEvent)
      {
        required.add(ScriptContract.EXECUTE_ENTRY);
      }
      return required;
    }
    if (hasCommand)
    {
      required.add(ScriptContract.COMMAND_ENTRY);
    }
    if (hasEvent)
    {
      required.add(ScriptContract.EVENT_ENTRY);
    }
    return required;
  }

  /**
   * The entry point a binding of the given legacy kind requires from the given Behavior, honouring its
   * contract version (ADR-0001): a v2 Behavior always answers on {@code execute}; a v1 Behavior on the
   * legacy entry ({@code command} / {@code event}). Used by the binding-time check (Contract #4).
   *
   * @param method      the target Behavior.
   * @param legacyEntry the v1 entry point the binding would need ({@code command} or {@code event}).
   * @return the entry point the Behavior must actually define for this binding.
   */
  public static String entryPointFor(Method method, String legacyEntry)
  {
    return method.getApiVersion() >= 2 ? ScriptContract.EXECUTE_ENTRY : legacyEntry;
  }

  private static long count(EntityManager em, String jpql, String methodName)
  {
    return ((Number) em.createQuery(jpql).setParameter("name", methodName).getSingleResult()).longValue();
  }
}
