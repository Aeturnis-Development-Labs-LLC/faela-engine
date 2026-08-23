/*
 * Copyright (C) 2026 Aeturnis Development Labs, LLC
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
package mmud.services;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import jakarta.transaction.Transactional;
import mmud.database.entities.characters.User;
import mmud.database.entities.game.Guild;
import mmud.database.entities.web.Wikipage;
import org.apache.commons.lang3.StringUtils;

/**
 * Keeps the wiki's <em>canonical entity pages</em> in step with the game world:
 * every {@link User} has exactly one <code>Person:&lt;name&gt;</code> wikipage and
 * every {@link Guild} exactly one <code>Guild:&lt;name&gt;</code> wikipage. In the
 * world's terms each such page is that character's/guild's <b>Codex</b>, kept in the
 * shared <b>Registries</b> &mdash; a place each can write who they are.
 *
 * <p>The correspondence is an <em>invariant</em>, not a one-shot: {@code ensure*} is
 * idempotent, so a missing page is reliably recreated wherever the miss is noticed &mdash;
 * at creation, at game logon (lazy self-heal), or by {@link #ensureMissingCanonicalPages()}
 * (the batch reconcile). Character/guild identity is derived from the <b>immutable</b>
 * primary keys {@code User.name}/{@code Guild.name} (both {@code [a-zA-Z]{3,}}, a strict
 * subset of the wikipage-title charset), so a namespaced title is valid and unique by
 * construction. If a rename path is ever added, page titles and inbound links must be
 * migrated with it.</p>
 *
 * <p>The public {@code ensurePersonPage}/{@code ensureGuildPage} run in their <b>own</b>
 * transaction ({@code REQUIRES_NEW}, mirroring {@link LogService}) so that a wiki failure
 * can never roll back &mdash; and never block &mdash; character/guild creation; the caller
 * logs a recoverable {@link #CONSISTENCY_DEFECT} and proceeds, and the invariant self-heals
 * later.</p>
 *
 * @author Aeturnis Development Labs
 */
public class WikipageService
{

  private static final Logger LOGGER = Logger.getLogger(WikipageService.class.getName());

  /** Reserved title namespace for a character's canonical page. */
  public static final String PERSON_NAMESPACE = "Person:";

  /** Reserved title namespace for a guild's canonical page. */
  public static final String GUILD_NAMESPACE = "Guild:";

  /** Title of the parent hub page listing characters. */
  public static final String PEOPLE_HUB_TITLE = "People";

  /** Title of the parent hub page listing guilds. */
  public static final String GUILDS_HUB_TITLE = "Guilds";

  /**
   * Greppable marker written to the log table when a canonical page could not be
   * created in-band. Its presence means "a canonical page is missing and should be
   * reconciled" &mdash; not a generic error.
   */
  public static final String CONSISTENCY_DEFECT = "CHRONICLE-CONSISTENCY-DEFECT";

  @PersistenceContext(unitName = "karchangamePU")
  private EntityManager em;

  @Inject
  private LogService logService;

  /** Test seam only. */
  @com.google.common.annotations.VisibleForTesting
  public void setEntityManager(EntityManager entityManager)
  {
    this.em = entityManager;
  }

  /** Test seam only. */
  @com.google.common.annotations.VisibleForTesting
  public void setLogService(LogService logService)
  {
    this.logService = logService;
  }

  /**
   * True when a title lives in one of the reserved, service-managed namespaces
   * (players may not create these by hand through the REST API).
   *
   * @param title the wikipage title
   * @return whether the title is reserved
   */
  public static boolean isReservedNamespace(String title)
  {
    return title != null && (title.startsWith(PERSON_NAMESPACE) || title.startsWith(GUILD_NAMESPACE));
  }

  /**
   * Ensures the canonical <code>Person:&lt;name&gt;</code> page exists. Idempotent.
   * Runs in its own transaction so a failure neither rolls back nor blocks the caller.
   *
   * @param person the character
   */
  @Transactional(Transactional.TxType.REQUIRES_NEW)
  public void ensurePersonPage(User person)
  {
    if (person == null)
    {
      return;
    }
    ensurePage(PERSON_NAMESPACE + person.getName(), person.getName(), PEOPLE_HUB_TITLE, personStub(person));
  }

  /**
   * Ensures the canonical <code>Guild:&lt;name&gt;</code> page exists. Idempotent.
   * Runs in its own transaction so a failure neither rolls back nor blocks the caller.
   *
   * @param guild the guild
   */
  @Transactional(Transactional.TxType.REQUIRES_NEW)
  public void ensureGuildPage(Guild guild)
  {
    if (guild == null)
    {
      return;
    }
    String owner = guild.getBoss() != null ? guild.getBoss().getName() : guild.getName();
    ensurePage(GUILD_NAMESPACE + guild.getName(), owner, GUILDS_HUB_TITLE, guildStub(guild));
  }

  /**
   * The canonical URL of a guild's wiki page, derived from its immutable name. Displayed
   * surfaces compute this rather than storing it, so it is always correct and needs no
   * backfill for existing guilds.
   *
   * @param guildName the guild's (immutable) name
   * @return the wiki URL, e.g. {@code /wiki/Guild:Sentinels.html}
   */
  public static String guildPageUrl(String guildName)
  {
    return "/wiki/" + GUILD_NAMESPACE + guildName + ".html";
  }

  /**
   * Batch reconcile: create any missing canonical page for every character and guild in
   * the world, leaving existing pages untouched. This is the repair path that restores
   * the invariant en masse (run once after deploying the feature; safe to re-run).
   *
   * @return the number of pages created.
   */
  @Transactional(Transactional.TxType.REQUIRES_NEW)
  public int ensureMissingCanonicalPages()
  {
    int created = 0;
    List<User> users = em.createQuery("SELECT p FROM User p", User.class).getResultList();
    for (User user : users)
    {
      if (ensurePage(PERSON_NAMESPACE + user.getName(), user.getName(), PEOPLE_HUB_TITLE, personStub(user)))
      {
        created++;
      }
    }
    List<Guild> guilds = em.createNamedQuery("Guild.findAll", Guild.class).getResultList();
    for (Guild guild : guilds)
    {
      String owner = guild.getBoss() != null ? guild.getBoss().getName() : guild.getName();
      if (ensurePage(GUILD_NAMESPACE + guild.getName(), owner, GUILDS_HUB_TITLE, guildStub(guild)))
      {
        created++;
      }
    }
    LOGGER.log(Level.INFO, "ensureMissingCanonicalPages created {0} pages.", created);
    return created;
  }

  /**
   * The actual, idempotent create-if-absent. Joins whatever transaction the caller is in
   * (the {@code REQUIRES_NEW} wrappers give the creation path its own; the batch shares
   * its own). On any failure it records a {@link #CONSISTENCY_DEFECT} and returns false
   * rather than propagating &mdash; the caller must never be broken by a wiki write.
   *
   * @return true if a page was created, false if it already existed or could not be made.
   */
  private boolean ensurePage(String title, String ownerName, String hubTitle, String content)
  {
    try
    {
      TypedQuery<Wikipage> existing = em.createNamedQuery("Wikipage.checkExistenceOfWikipage", Wikipage.class);
      existing.setParameter("title", title);
      if (!existing.getResultList().isEmpty())
      {
        return false;
      }
      Wikipage page = new Wikipage();
      page.setTitle(title);
      page.setName(StringUtils.isNotBlank(ownerName) ? ownerName : "Faela");
      page.setContent(content);
      page.setCreateDate(LocalDateTime.now());
      page.setModifiedDate(LocalDateTime.now());
      page.setVersion("1.0");
      page.setAdministration(false);
      findByTitle(hubTitle).ifPresent(page::setParent);
      em.persist(page);
      LOGGER.log(Level.FINE, "Created canonical wikipage {0}.", title);
      return true;
    } catch (RuntimeException e)
    {
      // A canonical page is now missing. Do not propagate: creation/logon must not break.
      // Record a recoverable defect so a reconcile can restore the invariant.
      LOGGER.log(Level.WARNING, CONSISTENCY_DEFECT + " could not create wikipage " + title, e);
      logService.writeError(null, CONSISTENCY_DEFECT + " missing canonical wikipage: " + title);
      return false;
    }
  }

  private java.util.Optional<Wikipage> findByTitle(String title)
  {
    TypedQuery<Wikipage> query = em.createNamedQuery("Wikipage.checkExistenceOfWikipage", Wikipage.class);
    query.setParameter("title", title);
    return query.getResultList().stream().findFirst();
  }

  /**
   * The auto-stub for a character's Record. Seeded from the character sheet &mdash; the
   * name, title, and physical description the player entered at creation &mdash; asserting
   * <em>only what the engine knows</em>, nothing invented. The description is a frozen
   * account taken at creation, not a live mirror: a Record is a written account, so it is
   * not re-derived on read even if the character later changes. Structured so a future
   * split between engine-recorded facts and player-authored prose stays easy. MediaWiki
   * markup; the page chrome already shows the name, so the body does not repeat it as a
   * heading.
   */
  private String personStub(User person)
  {
    String title = cleanField(person.getTitle());
    String subject = person.getName();
    if (!title.isEmpty())
    {
      subject = subject + ", " + title + ",";
    }
    String description = describe(person);
    StringBuilder body = new StringBuilder();
    body.append(subject).append(" is recorded among the Fallen.\n\n");
    if (!description.isEmpty())
    {
      body.append("The wardens who found them set this down: ").append(description).append(".\n\n");
    }
    body.append("This Codex is theirs to keep &mdash; a place to set down who they are.\n");
    return body.toString();
  }

  /**
   * A comma-joined physical description built from the character sheet &mdash; every field
   * guarded (null/blank/"none" dropped) so a minimally-filled character still yields clean
   * text, and each field stripped of MediaWiki emphasis so a stray {@code ''} in free text
   * cannot italicise the rest of the Record. Deliberately re-implemented rather than reusing
   * {@code Person.getLongDescription()}, which dereferences a possibly-null {@code getSex()}
   * and would NPE inside page creation.
   */
  private String describe(User person)
  {
    List<String> pieces = new ArrayList<>();
    addPiece(pieces, person.getAge());
    addPiece(pieces, person.getHeight());
    addPiece(pieces, person.getWidth());
    addPiece(pieces, person.getComplexion());
    addPiece(pieces, person.getEyes());
    addPiece(pieces, person.getFace());
    addPiece(pieces, person.getHair());
    addPiece(pieces, person.getBeard());
    addPiece(pieces, person.getArm());
    addPiece(pieces, person.getLeg());
    String descriptors = String.join(", ", pieces);
    String sex = person.getSex() == null ? "" : cleanField(String.valueOf(person.getSex()));
    String kind = (sex + " " + cleanField(person.getRace())).trim();
    if (descriptors.isEmpty())
    {
      return kind;
    }
    if (kind.isEmpty())
    {
      return descriptors;
    }
    return descriptors + ", " + kind;
  }

  private void addPiece(List<String> pieces, String value)
  {
    String cleaned = cleanField(value);
    if (!cleaned.isEmpty() && !"none".equalsIgnoreCase(cleaned))
    {
      pieces.add(cleaned);
    }
  }

  /**
   * Trims a free-text sheet field and neutralises MediaWiki emphasis: a run of two or more
   * apostrophes ({@code ''} italic, {@code '''} bold) is collapsed to one, so a player's
   * title or descriptor cannot format the surrounding Record. A single apostrophe is fine.
   */
  private String cleanField(String value)
  {
    return value == null ? "" : value.trim().replaceAll("'{2,}", "'");
  }

  /**
   * The auto-stub for a guild page. As with characters, it asserts only the guild's name
   * and its nature as a fellowship, nothing invented.
   */
  private String guildStub(Guild guild)
  {
    String display = StringUtils.isNotBlank(guild.getTitle()) ? guild.getTitle() : guild.getName();
    return display + " is a fellowship of the Fallen.\n\n"
      + "This Codex is theirs to keep &mdash; a place to set down what they are.\n";
  }
}
