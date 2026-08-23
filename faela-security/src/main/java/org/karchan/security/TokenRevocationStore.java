/*
 * Copyright (C) 2026 Faela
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
package org.karchan.security;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.List;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import jakarta.transaction.Transactional;

/**
 * Server-side revocation for the otherwise stateless remember-me JWT.
 * <p>
 * Each player row carries a {@code lastlogout} instant. A token is revoked if it was issued
 * (its {@code iat} claim) strictly before {@code lastlogout}. Logging out sets
 * {@code lastlogout = now}, which invalidates every outstanding token for that player — in
 * <b>both</b> wars, since they share the {@code karchangamePU} database and both check here on
 * every request. This is what makes logout (and a future forced "revoke all sessions") actually
 * end a session; the stateless JWT cannot otherwise be revoked before it expires.
 * <p>
 * Native queries are used so neither war needs the heavy {@code mm_usertable} entity mapped, and
 * the timestamp is handled at second granularity from the <i>application</i> clock (never SQL
 * {@code NOW()}) so it lines up with the JWT {@code iat} (also seconds) regardless of any
 * app/DB clock skew.
 */
@ApplicationScoped
public class TokenRevocationStore
{

  @PersistenceContext(unitName = "karchangamePU")
  private EntityManager em;

  /**
   * @param name     the token subject (player name)
   * @param issuedAt the token's {@code iat}; {@code null} for legacy tokens minted before this
   *                 feature existed — those cannot be checked and are allowed until they expire.
   * @return {@code true} if the token must be rejected.
   */
  public boolean isRevoked(String name, Date issuedAt)
  {
    if (name == null || issuedAt == null)
    {
      return false;
    }
    Query query = em.createNativeQuery("SELECT lastlogout FROM mm_usertable WHERE name = ?1");
    query.setParameter(1, name);
    List<?> results = query.getResultList();
    if (results.isEmpty() || results.get(0) == null)
    {
      return false;
    }
    Instant lastLogout = toInstant(results.get(0));
    // Strict isBefore: a logout-then-immediate-relogin within the same second gives
    // iat == lastlogout (both truncated to seconds), so the fresh token stays valid.
    return lastLogout != null && issuedAt.toInstant().isBefore(lastLogout);
  }

  /**
   * Marks every outstanding token for {@code name} as revoked. The instant is truncated to
   * seconds (JWT {@code iat} resolution) and comes from the application clock.
   */
  @Transactional
  public void revokeSessions(String name, Instant when)
  {
    if (name == null)
    {
      return;
    }
    Query query = em.createNativeQuery("UPDATE mm_usertable SET lastlogout = ?1 WHERE name = ?2");
    query.setParameter(1, Timestamp.from(when.truncatedTo(ChronoUnit.SECONDS)));
    query.setParameter(2, name);
    query.executeUpdate();
  }

  private static Instant toInstant(Object dbValue)
  {
    if (dbValue instanceof Timestamp ts)
    {
      return ts.toInstant();
    }
    if (dbValue instanceof LocalDateTime ldt)
    {
      return ldt.atZone(ZoneId.systemDefault()).toInstant();
    }
    if (dbValue instanceof Date d)
    {
      return d.toInstant();
    }
    return null;
  }
}
