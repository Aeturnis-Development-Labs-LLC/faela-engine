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
package mmud.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Set;

import jakarta.annotation.Priority;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.container.ResourceInfo;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Cookie;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.Provider;

/**
 * CSRF protection for the game REST API via the double-submit-cookie pattern.
 * <p>
 * The requests that matter are cookie-authenticated (the browser attaches {@code JREMEMBERMEID}
 * automatically), which is exactly what makes them forgeable from another origin. The website login
 * also issues a non-HttpOnly {@code XSRF-TOKEN} cookie (a CSPRNG value); the Angular clients echo it
 * back in the {@code X-XSRF-TOKEN} header (Angular's built-in XSRF interceptor). A cross-site attacker
 * cannot read that cookie (same-origin policy), so it cannot set the matching header — this filter
 * rejects any mutating request whose header does not match the cookie.
 * <p>
 * Safe methods (GET/HEAD/OPTIONS) are never checked. Endpoints reachable before a session exists
 * (registration) opt out with {@link CsrfExempt}. Auto-registered as a {@code @Provider} (see
 * {@code MudApplication}).
 */
@Provider
@Priority(Priorities.AUTHORIZATION)
public class CsrfProtectionFilter implements ContainerRequestFilter
{

  static final String COOKIE_NAME = "XSRF-TOKEN";

  static final String HEADER_NAME = "X-XSRF-TOKEN";

  private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS");

  @Context
  private ResourceInfo resourceInfo;

  @Override
  public void filter(ContainerRequestContext requestContext)
  {
    if (SAFE_METHODS.contains(requestContext.getMethod()) || isExempt())
    {
      return;
    }
    String header = requestContext.getHeaderString(HEADER_NAME);
    Cookie cookie = requestContext.getCookies().get(COOKIE_NAME);
    if (header == null || header.isEmpty() || cookie == null
      || !constantTimeEquals(header, cookie.getValue()))
    {
      requestContext.abortWith(Response.status(Response.Status.FORBIDDEN)
        .entity("CSRF token missing or invalid.").build());
    }
  }

  private boolean isExempt()
  {
    return (resourceInfo.getResourceMethod() != null
      && resourceInfo.getResourceMethod().isAnnotationPresent(CsrfExempt.class))
      || (resourceInfo.getResourceClass() != null
      && resourceInfo.getResourceClass().isAnnotationPresent(CsrfExempt.class));
  }

  private static boolean constantTimeEquals(String a, String b)
  {
    if (a == null || b == null)
    {
      return false;
    }
    return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
  }
}
