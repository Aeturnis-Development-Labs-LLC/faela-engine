/*
 * Copyright (C) 2026 Faela contributors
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

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.Initialized;
import jakarta.enterprise.event.Observes;
import org.eclipse.microprofile.config.Config;
import org.eclipse.microprofile.config.ConfigProvider;

/**
 * Fails deployment at boot — with one clear message — if a required
 * MicroProfile Config key is missing or blank, instead of throwing an opaque
 * 500 on the first request (e.g. the first login, which needs the JWT key).
 *
 * Required keys for the website war: the JWT signing key (shared with the game
 * war so the remember-me cookie cross-validates), the product version rendered
 * in pages, and the redirect URL. See
 * {@code config/microprofile-config.properties.example}.
 */
@ApplicationScoped
public class StartupConfigValidator
{
  private static final Logger LOGGER = Logger.getLogger(StartupConfigValidator.class.getName());

  // faela.redirect.url is intentionally NOT required: WebsiteServlet injects it
  // as Optional<String> and, when absent, simply performs no HTTP->HTTPS redirect
  // (the normal mode for local/plain-HTTP runs).
  private static final List<String> REQUIRED_KEYS = List.of(
    "faela.jwt.secret.key",
    "faela.version"
  );

  void validateOnStartup(@Observes @Initialized(ApplicationScoped.class) Object init)
  {
    final Config config = ConfigProvider.getConfig();
    final List<String> missing = new ArrayList<>();
    for (final String key : REQUIRED_KEYS)
    {
      final Optional<String> value = config.getOptionalValue(key, String.class);
      if (value.isEmpty() || value.get().isBlank())
      {
        missing.add(key);
      }
    }
    if (!missing.isEmpty())
    {
      final String message = "Faela (website) cannot start: missing required configuration key(s): "
        + String.join(", ", missing)
        + ". Provide them via environment variables (dots to underscores, upper-cased — e.g. "
        + "FAELA_JWT_SECRET_KEY) or a microprofile-config.properties on the classpath. "
        + "See config/microprofile-config.properties.example.";
      LOGGER.severe(message);
      throw new IllegalStateException(message);
    }
    LOGGER.info("Faela (website) configuration validated: all required keys present.");
  }
}
