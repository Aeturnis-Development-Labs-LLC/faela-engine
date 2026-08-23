/*
 * Copyright (C) 2019 maartenl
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

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceUnit;
import jakarta.persistence.TypedQuery;
import jakarta.security.enterprise.credential.Credential;
import jakarta.security.enterprise.credential.UsernamePasswordCredential;
import jakarta.security.enterprise.identitystore.CredentialValidationResult;
import jakarta.security.enterprise.identitystore.IdentityStore;
import mmud.database.entities.web.Users;
import mmud.encryption.PasswordHasher;
import static jakarta.security.enterprise.identitystore.CredentialValidationResult.INVALID_RESULT;
import static jakarta.security.enterprise.identitystore.CredentialValidationResult.NOT_VALIDATED_RESULT;

/**
 * Can locate a user and verify his/her password.
 *
 * @author maartenl
 */
@ApplicationScoped
public class FaelaAuthenticationStore implements IdentityStore
{

  private static final Logger LOGGER = Logger.getLogger(FaelaAuthenticationStore.class.getName());

  @PersistenceUnit
  private EntityManagerFactory entityManagerFactory;

  @Inject
  private PasswordRehashStore passwordRehashStore;

  @Override
  public CredentialValidationResult validate(Credential credential)
  {
    LOGGER.entering(this.getClass().getName(), "validate");

    if (credential instanceof UsernamePasswordCredential userCredential)
    {
      // Load the stored hash by name, then verify in Java (rather than hashing the input and
      // matching in SQL) — this is what lets the hash be salted and lets us verify legacy and
      // modern hashes alike, and upgrade legacy ones on the fly.
      EntityManager entityManager = entityManagerFactory.createEntityManager();
      try
      {
        TypedQuery<Users> query = entityManager.createNamedQuery("Users.findByName", Users.class);
        query.setParameter("name", userCredential.getCaller());
        List<Users> users = query.getResultList();
        if (users.size() != 1)
        {
          LOGGER.log(Level.FINEST, "INVALID_RESULT");
          return INVALID_RESULT;
        }
        Users user = users.get(0);
        String presented = userCredential.getPasswordAsString();
        if (!PasswordHasher.verify(presented, user.getPassword()))
        {
          LOGGER.log(Level.FINEST, "INVALID_RESULT");
          return INVALID_RESULT;
        }
        if (PasswordHasher.needsRehash(user.getPassword()))
        {
          // Rehash on login: transparently upgrade a legacy SHA-512 hash to PBKDF2. Non-fatal —
          // a failed upgrade must never turn a correct password into a login failure.
          try
          {
            passwordRehashStore.upgrade(user.getName(), PasswordHasher.hash(presented));
          } catch (RuntimeException e)
          {
            LOGGER.log(Level.WARNING, "Password rehash-on-login failed for " + user.getName(), e);
          }
        }
        LOGGER.finest("VALID_RESULT");
        return new CredentialValidationResult(userCredential.getCaller());
      } finally
      {
        entityManager.close();
      }
    }
    LOGGER.finest("NOT_VALIDATED_RESULT");
    return NOT_VALIDATED_RESULT;
  }

  @Override
  public Set<ValidationType> validationTypes()
  {
    return Collections.singleton(ValidationType.VALIDATE);
  }

}
