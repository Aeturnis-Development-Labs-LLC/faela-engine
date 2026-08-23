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
package org.karchan;

import java.nio.file.Path;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.Initialized;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.karchan.menus.MenuFactory;
import org.karchan.oldpages.OldPages;

/**
 * Mounts the deployment's <b>site presentation</b> at startup (M11 Track A2; coupling ledger #4). The website
 * war compiles in no theme, brand or long-form text: a deployment points {@code faela.site.path}
 * ({@code FAELA_SITE_PATH}) at a directory holding {@code book/book.json} + chapter fragments (read here), and
 * serves that directory's {@code docroot/} through the alternate document root ({@code /site/*}). No path —
 * the public engine's default — is a supported state: no book, nothing added to the navigation, the engine
 * shell for the pages the template corpus does not define.
 */
@ApplicationScoped
public class SitePresentation
{
  private static final Logger LOGGER = Logger.getLogger(SitePresentation.class.getName());

  static final String BOOK_DIR = "book";

  @Inject
  @ConfigProperty(name = "faela.site.path")
  Optional<String> sitePath; // package-private for tests

  void mountOnStartup(@Observes @Initialized(ApplicationScoped.class) Object init)
  {
    mount();
  }

  /** Loads the book from the configured mount (or none) and registers it with the navigation. */
  public OldPages.Book mount()
  {
    OldPages.Book book = sitePath
      .filter(p -> !p.isBlank())
      .map(p -> OldPages.load(Path.of(p.trim(), BOOK_DIR)))
      .orElseGet(() ->
      {
        LOGGER.log(Level.INFO, "faela.site.path is not set: no site presentation mounted (engine default).");
        return OldPages.Book.NONE;
      });
    OldPages.install(book);
    MenuFactory.registerBook(book);
    return book;
  }
}
