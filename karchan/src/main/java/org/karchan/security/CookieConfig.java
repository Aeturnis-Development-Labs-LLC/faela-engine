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
import jakarta.inject.Named;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import jakarta.inject.Inject;

/**
 * Exposes the cookie-security configuration to both the EL expression on
 * {@code @RememberMe} (which needs a named CDI bean — {@code #{cookieConfig.secure}})
 * and to the code that builds the manual cookies.
 * <p>
 * {@code faela.cookie.secure} defaults to {@code true}: cookies are marked
 * {@code Secure} (HTTPS-only) unless a deployment explicitly opts out. The local
 * plain-HTTP dev compose stack sets it to {@code false} — a {@code Secure} cookie
 * is never sent (and a {@code Secure} deletion is ignored) over HTTP, so leaving
 * the default on would silently break dev login and logout.
 */
@Named("cookieConfig")
@ApplicationScoped
public class CookieConfig
{

  @Inject
  @ConfigProperty(name = "faela.cookie.secure", defaultValue = "true")
  private boolean secure;

  public boolean isSecure()
  {
    return secure;
  }

  public boolean getSecure()
  {
    return secure;
  }
}
