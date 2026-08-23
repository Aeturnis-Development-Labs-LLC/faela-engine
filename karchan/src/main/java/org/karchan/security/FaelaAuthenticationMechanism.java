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

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.security.enterprise.AuthenticationStatus;
import jakarta.security.enterprise.authentication.mechanism.http.HttpAuthenticationMechanism;
import jakarta.security.enterprise.authentication.mechanism.http.HttpMessageContext;
import jakarta.security.enterprise.authentication.mechanism.http.RememberMe;
import jakarta.security.enterprise.credential.UsernamePasswordCredential;
import jakarta.security.enterprise.identitystore.CredentialValidationResult;
import jakarta.security.enterprise.identitystore.IdentityStoreHandler;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.eclipse.microprofile.config.inject.ConfigProperty;

@RememberMe(
        cookieMaxAgeSeconds = FaelaAuthenticationMechanism.TWENTYFOUR_HOURS,
        // Secure (HTTPS-only) by default; the dev compose stack (plain HTTP) opts
        // out via faela.cookie.secure=false. Driven through the CookieConfig
        // bean so the same knob governs the manual cookies below.
        cookieSecureOnlyExpression = "#{cookieConfig.secure}"
)
@ApplicationScoped
public class FaelaAuthenticationMechanism implements HttpAuthenticationMechanism
{

  private static final Logger LOGGER = Logger.getLogger(FaelaAuthenticationMechanism.class.getName());

  private static final java.security.SecureRandom SECURE_RANDOM = new java.security.SecureRandom();

  public static final int TWENTYFOUR_HOURS = 60 * 60 * 24;

  @Inject
  private IdentityStoreHandler identityStoreHandler;

  @Inject
  @ConfigProperty(name = "faela.cookie.secure", defaultValue = "true")
  private boolean cookieSecure;

  @Override
  public AuthenticationStatus validateRequest(HttpServletRequest request,
          HttpServletResponse response,
          HttpMessageContext context)
  {
    LOGGER.entering(this.getClass().getName(), "validateRequest", request.getRequestURI());
    final String authorization = request.getHeader("Authorization");
    String name = null;
    String password = null;
    if (authorization != null && authorization.toLowerCase().startsWith("basic"))
    {
      // Authorization: Basic base64credentials
      String base64Credentials = authorization.substring("Basic".length()).trim();
      byte[] credDecoded = Base64.getDecoder().decode(base64Credentials);
      String credentials = new String(credDecoded, StandardCharsets.UTF_8);
      // credentials = username:password
      final String[] values = credentials.split(":", 2);
      if (values != null && values.length == 2)
      {
        name = values[0];
        password = values[1];
      }
    }
    if (name != null && password != null)
    {
      // Never log the password: it is a plaintext secret. The caller name alone
      // is enough of a debug breadcrumb, and only at FINEST.
      LOGGER.log(Level.FINEST, "credentials received for caller: {0}", name);
      CredentialValidationResult result = identityStoreHandler.validate(new UsernamePasswordCredential(name, password));
      if (result.getStatus() == CredentialValidationResult.Status.VALID)
      {
        String faelaname = result.getCallerPrincipal().getName();
        LOGGER.log(Level.FINE, "faelaname : {0}", faelaname);
        response.addCookie(uiCookie("faelaname", faelaname));

        String faelaroles = String.join("/", result.getCallerGroups());
        LOGGER.log(Level.FINE, "faelaroles : {0}", faelaroles);
        response.addCookie(uiCookie("faelaroles", faelaroles));
        response.addCookie(uiCookie("XSRF-TOKEN", generateCsrfToken()));
        return context.notifyContainerAboutLogin(result.getCallerPrincipal(), result.getCallerGroups());
      }
      return context.responseUnauthorized();
    } else if (context.isProtected())
    {
      return context.responseUnauthorized();
    }
    return context.doNothing();
  }

  /**
   * Builds one of the non-authoritative UI cookies (faelaname / faelaroles /
   * XSRF-TOKEN). These are NOT the credential — the credential is the container's
   * HttpOnly JREMEMBERMEID JWT, which the server validates on every request. These
   * are deliberately readable by JavaScript: the Angular frontend reads
   * faelaname/faelaroles to show the player name and gate deputy-only UI, and
   * the XSRF-TOKEN must be readable for the double-submit CSRF scheme. So HttpOnly
   * stays false here; the hardening that matters is Secure + SameSite. The
   * attributes (path, secure) mirror what {@code Cookies.remove} uses to delete
   * them at logout — keep the two in sync.
   */
  /**
   * A fresh CSPRNG CSRF token per login. This replaces the former
   * {@code (name + ":" + roles).hashCode()} value, which was a 32-bit hash of
   * semi-public data — forgeable, and never validated anyway. The client echoes
   * this cookie back in the X-XSRF-TOKEN header; the game war's CsrfProtectionFilter
   * enforces the double-submit match on mutating requests.
   */
  private static String generateCsrfToken()
  {
    byte[] bytes = new byte[32];
    SECURE_RANDOM.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  private Cookie uiCookie(String name, String value)
  {
    Cookie cookie = new Cookie(name, value);
    cookie.setMaxAge(TWENTYFOUR_HOURS);
    cookie.setHttpOnly(false);
    cookie.setSecure(cookieSecure);
    cookie.setPath("/");
    cookie.setAttribute("SameSite", "Lax");
    return cookie;
  }

}
