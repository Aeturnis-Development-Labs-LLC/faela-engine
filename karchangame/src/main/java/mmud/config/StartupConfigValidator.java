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
package mmud.config;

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
 * MicroProfile Config key is missing or blank, instead of letting the war
 * deploy and then throw an opaque 500 on the first request that needs the key.
 *
 * Required keys for the game war: the server's own IP (used to recognise
 * local/internal calls) and the JWT signing key (shared with the karchan war so
 * the remember-me cookie cross-validates). See
 * {@code config/microprofile-config.properties.example}.
 */
@ApplicationScoped
public class StartupConfigValidator
{
  private static final Logger LOGGER = Logger.getLogger(StartupConfigValidator.class.getName());

  private static final List<String> REQUIRED_KEYS = List.of(
    "faela.localhost.ip",
    "faela.jwt.secret.key"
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
      final String message = "Faela (game) cannot start: missing required configuration key(s): "
        + String.join(", ", missing)
        + ". Provide them via environment variables (dots to underscores, upper-cased — e.g. "
        + "FAELA_LOCALHOST_IP) or a microprofile-config.properties on the classpath. "
        + "See config/microprofile-config.properties.example.";
      LOGGER.severe(message);
      throw new IllegalStateException(message);
    }
    LOGGER.info("Faela (game) configuration validated: all required keys present.");
  }
}
