/*
 * Copyright (C) 2018 maartenl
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

import java.io.IOException;
import java.io.Reader;
import java.util.List;
import java.util.Locale;
import java.util.logging.Logger;

import freemarker.cache.ClassTemplateLoader;
import freemarker.cache.MultiTemplateLoader;
import freemarker.cache.TemplateLoader;
import freemarker.core.HTMLOutputFormat;
import freemarker.template.Configuration;
import freemarker.template.TemplateExceptionHandler;
import jakarta.annotation.PostConstruct;
import jakarta.inject.Singleton;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceUnit;
import jakarta.persistence.TypedQuery;
import mmud.database.entities.web.HtmlTemplate;
import no.api.freemarker.java8.Java8ObjectWrapper;

/**
 *
 * @author maartenl
 */
@Singleton
public class Freemarker implements TemplateLoader
{
  private static final Logger LOGGER = Logger.getLogger(Freemarker.class.getName());

  @PersistenceUnit
  private EntityManagerFactory entityManagerFactory;

  private Configuration configuration;

  public Configuration getConfiguration()
  {
    return configuration;
  }

  @PostConstruct
  private void init()
  {
    LOGGER.info("Started Freemarker initialization.");
    // Create your Configuration instance, and specify if up to what FreeMarker
    // version (here 2.3.27) do you want to apply the fixes that are not 100%
    // backward-compatible. See the Configuration JavaDoc for details.
    configuration = new Configuration(Configuration.VERSION_2_3_27);

    // HTML auto-escaping: every ${...} interpolation is HTML-escaped by default, so a value that
    // reaches a template (player/room/guild text, names, wiki titles, ...) cannot inject markup.
    // Values that intentionally hold pre-built, already-sanitized HTML (wiki/blog bodies) opt out
    // per-interpolation with ?no_esc in the template source. FreeMarker defaults to NO escaping
    // unless an output format is set. (Milestone 3, Task 7.)
    configuration.setOutputFormat(HTMLOutputFormat.INSTANCE);

    // For java.time support.
    configuration.setObjectWrapper(new Java8ObjectWrapper(Configuration.VERSION_2_3_27));

    // Templates come from the mounted site corpus (the `templates` table) FIRST; the neutral ENGINE SHELL on
    // the classpath (src/main/resources/engine-shell: header, footer, index, notFound) is the fallback, so a
    // deployment with no site presentation mounted still answers every route instead of throwing
    // TemplateNotFoundException into a 500 (ADR-0004 Inv. 8b; M11 Track A3: absence of the Tier-W
    // presentation mounts is a supported world-empty state). Non-sticky: a name served from the shell is
    // looked up in the corpus again next time, so a later-mounted corpus wins without special handling.
    MultiTemplateLoader loaders = new MultiTemplateLoader(new TemplateLoader[]{
      this, new ClassTemplateLoader(Freemarker.class, "/engine-shell")});
    loaders.setSticky(false);
    configuration.setTemplateLoader(loaders);

    // Set the preferred charset template files are stored in. UTF-8 is
    // a good choice in most applications:
    configuration.setDefaultEncoding("UTF-8");

    // Charset for the ?url built-in (used e.g. by the command reference to encode
    // command names with spaces into the ?command= query). Set here so templates can
    // just write ${x?url} without a charset argument (whose quotes would otherwise have
    // to be escaped inside the single-quoted DB template strings).
    configuration.setURLEscapingCharset("UTF-8");

    configuration.setLocalizedLookup(false);
    configuration.setLocale(Locale.US);

    // Sets how errors will appear.
    // During web page *development* TemplateExceptionHandler.HTML_DEBUG_HANDLER is better.
    configuration.setTemplateExceptionHandler(TemplateExceptionHandler.RETHROW_HANDLER);

    // Don't log exceptions inside FreeMarker that it will thrown at you anyway:
    configuration.setLogTemplateExceptions(false);

    // Wrap unchecked exceptions thrown during template processing into TemplateException-s.
    configuration.setWrapUncheckedExceptions(true);

    LOGGER.info("Finished Freemarker initialization.");
  }

  @Override
  public Object findTemplateSource(String name) throws IOException
  {
    EntityManager entityManager = entityManagerFactory.createEntityManager();
    TypedQuery<HtmlTemplate> findByNameQuery = entityManager.createNamedQuery("HtmlTemplate.findByName", HtmlTemplate.class);
    findByNameQuery.setParameter("name", name);
    List<HtmlTemplate> templates = findByNameQuery.getResultList();
    if (templates == null || templates.size() != 1) {
      return null;
    }
    return templates.get(0);
  }

  @Override
  public long getLastModified(Object templateSource)
  {
    HtmlTemplate template = (HtmlTemplate) templateSource;
    return template.getLastModified();
  }

  @Override
  public Reader getReader(Object templateSource, String encoding) throws IOException
  {
    HtmlTemplate template = (HtmlTemplate) templateSource;
    return template.getReader();
  }

  @Override
  public void closeTemplateSource(Object arg0) throws IOException
  {
    // do nothing for now.
  }

  @Override
  public String toString()
  {
    return "Freemarker(database)";
  }


}
