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

import java.time.LocalDateTime;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;

/**
 * Records the runtime health of Behaviors (Methods) with consecutive-failure semantics (A4.3).
 *
 * <p>A run that throws increments a failure streak; a successful run resets it. At
 * {@link #QUARANTINE_THRESHOLD} consecutive failures the Behavior is quarantined, which excludes it
 * from command resolution (the built-in fallback still runs) and skips it on the event path, until a
 * deputy releases it.
 *
 * <p>Every mutating method runs in its <strong>own</strong> transaction ({@code REQUIRES_NEW}) and
 * swallows its own failures, so a health write can never roll back or mask the game action (or the
 * original script error) that triggered it. Writes go straight to the database via bulk JPQL updates so
 * they neither depend on nor pollute the caller's persistence context; the (shared-cache-off) hot path
 * then reads the committed {@code quarantined} flag directly off the loaded Method.
 */
public class MethodHealthService
{
  private static final Logger LOGGER = Logger.getLogger(MethodHealthService.class.getName());

  /** Consecutive failures at which a Behavior is quarantined. */
  public static final int QUARANTINE_THRESHOLD = 3;

  /** Cap on the stored error text (the column is TEXT, but a bounded message keeps the UI sane). */
  private static final int MAX_ERROR_LENGTH = 1000;

  @PersistenceContext(unitName = "karchangamePU")
  private EntityManager em;

  /**
   * Record a failed run: extend the consecutive-failure streak, stamp the time and (truncated) error,
   * and quarantine the Behavior once the streak reaches {@link #QUARANTINE_THRESHOLD}. Isolated in its
   * own transaction and best-effort — a failure to write health is logged and never propagated.
   *
   * @param methodName the Behavior's name (its primary key)
   * @param throwable  the error that the run threw; may be null
   */
  @Transactional(Transactional.TxType.REQUIRES_NEW)
  public void recordFailure(String methodName, Throwable throwable)
  {
    if (methodName == null)
    {
      return;
    }
    try
    {
      em.createQuery("UPDATE Method m SET m.failureCount = m.failureCount + 1, "
          + "m.lastFailure = :now, m.lastError = :error WHERE m.name = :name")
        .setParameter("now", LocalDateTime.now())
        .setParameter("error", describe(throwable))
        .setParameter("name", methodName)
        .executeUpdate();
      // Quarantine once the streak reaches the threshold (idempotent — only flips a not-yet-quarantined
      // Behavior).
      em.createQuery("UPDATE Method m SET m.quarantined = true WHERE m.name = :name "
          + "AND m.failureCount >= :threshold AND m.quarantined = false")
        .setParameter("name", methodName)
        .setParameter("threshold", QUARANTINE_THRESHOLD)
        .executeUpdate();
    } catch (RuntimeException ex)
    {
      LOGGER.log(Level.WARNING, "Could not record failure health for behavior '" + methodName + "'.", ex);
    }
  }

  /**
   * Record a successful run by resetting the failure streak — but only if there is one, so a healthy
   * Behavior does no database write at all. Does <strong>not</strong> lift a quarantine (a quarantined
   * Behavior never runs, so this is never reached for one); release is an explicit deputy action.
   *
   * @param methodName the Behavior's name
   */
  @Transactional(Transactional.TxType.REQUIRES_NEW)
  public void recordSuccess(String methodName)
  {
    if (methodName == null)
    {
      return;
    }
    try
    {
      em.createQuery("UPDATE Method m SET m.failureCount = 0, m.lastError = null "
          + "WHERE m.name = :name AND m.failureCount > 0")
        .setParameter("name", methodName)
        .executeUpdate();
    } catch (RuntimeException ex)
    {
      LOGGER.log(Level.WARNING, "Could not record success health for behavior '" + methodName + "'.", ex);
    }
  }

  /**
   * Clear a Behavior's quarantine and reset its health (a deputy action). Returns to the fully-healthy
   * state so the Behavior is eligible to run again.
   *
   * <p>Unlike the failure/success writers, this <strong>joins</strong> the caller's transaction (the
   * deputy REST call) rather than running in its own: the caller reads the Behavior back to return it, and
   * under REPEATABLE READ a separate committed transaction would be invisible to that read view — the UI
   * would show stale "Quarantined" immediately after a successful release.
   *
   * @param methodName the Behavior's name
   */
  @Transactional
  public void release(String methodName)
  {
    if (methodName == null)
    {
      return;
    }
    em.createQuery("UPDATE Method m SET m.quarantined = false, m.failureCount = 0, "
        + "m.lastError = null, m.lastFailure = null WHERE m.name = :name")
      .setParameter("name", methodName)
      .executeUpdate();
  }

  /** A bounded, non-null description of the throwable for storage. */
  private static String describe(Throwable throwable)
  {
    if (throwable == null)
    {
      return "(no detail)";
    }
    String message = throwable.getMessage();
    if (message == null || message.isBlank())
    {
      message = throwable.getClass().getName();
    }
    return message.length() > MAX_ERROR_LENGTH ? message.substring(0, MAX_ERROR_LENGTH) : message;
  }
}
