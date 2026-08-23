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
package org.karchan;

import java.util.Optional;
import java.util.stream.Stream;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 *
 * @author maartenl
 */
class Cookies
{

  private final Cookie[] cookies;

  private HttpServletResponse response;

  private final boolean secure;

  Cookies(HttpServletRequest request, HttpServletResponse response, boolean secure)
  {
    if (request == null || request.getCookies() == null)
    {
      cookies = new Cookie[0];
    } else
    {
      cookies = request.getCookies();
    }
    this.response = response;
    this.secure = secure;
  }

  boolean isEmpty()
  {
    return cookies.length == 0;
  }

  boolean contains(String cookieName)
  {
    return Stream.of(cookies)
            .anyMatch(cookie -> cookie.getName().equals(cookieName));
  }

  boolean remove(String cookieName)
  {
    Optional<Cookie> foundCookie = Stream.of(cookies).filter(cookie -> cookie.getName().equals(cookieName)).findAny();
    foundCookie.ifPresent(cookie ->
    {
      // Request cookies carry only name+value — no Path/Domain/Secure. To actually
      // delete, the expiring Set-Cookie must MATCH how the cookie was set: the
      // login cookies use Path=/, so re-adding the raw request cookie (default
      // path = the request's directory) never matched and never deleted them.
      // The Secure flag must also match the creation flag: a Secure Set-Cookie is
      // ignored entirely over plain HTTP, which would silently break logout in dev.
      Cookie deletion = new Cookie(cookie.getName(), "");
      deletion.setMaxAge(0);
      deletion.setPath("/");
      deletion.setSecure(secure);
      deletion.setAttribute("SameSite", "Lax");
      response.addCookie(deletion);
    });

    return foundCookie.isPresent();
  }

  Optional<Cookie> get(String cookieName)
  {
    return Stream.of(cookies)
            .filter(cookie -> cookie.getName().equals(cookieName))
            .findFirst();
  }

}
