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

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import jakarta.transaction.Transactional;

/**
 * Persists the "rehash on login" upgrade: when a player authenticates with a legacy (unsalted
 * SHA-512) password, {@link FaelaAuthenticationStore} replaces their stored hash with a modern
 * PBKDF2 one so the whole active fleet migrates off the weak scheme over time.
 * <p>
 * A native UPDATE against the base table {@code mm_usertable} — the login view {@code mmv_users}
 * is read-only for this purpose — keyed on the exact name read back from the verified row. Same
 * transactional pattern as {@code TokenRevocationStore}.
 */
@ApplicationScoped
public class PasswordRehashStore
{

  @PersistenceContext(unitName = "karchangamePU")
  private EntityManager em;

  @Transactional
  public void upgrade(String name, String modernHash)
  {
    Query query = em.createNativeQuery("UPDATE mm_usertable SET newpassword = ?1 WHERE name = ?2");
    query.setParameter(1, modernHash);
    query.setParameter(2, name);
    query.executeUpdate();
  }
}
