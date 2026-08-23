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
package mmud.world;

import java.util.List;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

/**
 * Reads and writes the single {@code mm_installed_world} bookkeeping row (ADR-0004 §2/§7, Phase 2b) — the
 * engine's durable record of which world (identity + installed baseline version) lives in this persistence
 * store. An <b>empty</b> table means "no world installed" (the world-empty boot profile, Invariant 8b).
 *
 * <p>Native SQL by intent: this is a single engine-owned row, not a world entity, so it stays off the JPA
 * entity registration (the two {@code persistence.xml} files) and out of the world content mapping.
 *
 * <p>It is what makes identity binding (Inv. 7) and install-vs-authoring safety load-bearing: the loader reads
 * {@link #current()} to decide bind / skip-reinstall / refuse before it touches any content.
 */
@ApplicationScoped
public class InstalledWorldStore
{
  @PersistenceContext(unitName = "karchangamePU")
  EntityManager em; // package-private for the store test

  /**
   * The installed-world record, or empty when the store carries no world (world-empty). {@code dirty}/
   * {@code localRevision} reflect authored divergence since install (0/false until the Inv. 8 divergence
   * retrofit populates them).
   */
  public Optional<InstalledWorld> current()
  {
    List<?> rows = em.createNativeQuery(
        "SELECT world_id, base_content_version, local_revision, dirty FROM mm_installed_world WHERE id = 1")
      .getResultList();
    if (rows.isEmpty())
    {
      return Optional.empty();
    }
    Object[] r = (Object[]) rows.get(0);
    String worldId = (String) r[0];
    String baseContentVersion = (String) r[1];
    long localRevision = ((Number) r[2]).longValue();
    // MariaDB's JDBC driver maps TINYINT(1) to Boolean, not Number — handle both so the mapping is robust.
    boolean dirty = (r[3] instanceof Boolean b) ? b : ((Number) r[3]).intValue() != 0;
    return Optional.of(new InstalledWorld(worldId, baseContentVersion, localRevision, dirty));
  }

  /**
   * Record (or overwrite) the installed baseline: pins the singleton row to {@code worldId} at
   * {@code baseContentVersion} and resets divergence ({@code localRevision=0}, {@code dirty=false}). Called by
   * the {@code ContentLoader} inside the same transaction as the content commit, so identity and content can
   * never disagree. This is a baseline (re)install; it deliberately clears divergence, so the loader must only
   * call it when it actually installs content (empty store or a new baseline version), never on a skipped
   * re-boot.
   */
  public void recordInstalled(String worldId, String baseContentVersion)
  {
    em.createNativeQuery(
        "INSERT INTO mm_installed_world (id, world_id, base_content_version, local_revision, dirty, installed_at) "
      + "VALUES (1, ?1, ?2, 0, 0, NOW()) "
      + "ON DUPLICATE KEY UPDATE world_id = VALUES(world_id), base_content_version = VALUES(base_content_version), "
      + "local_revision = 0, dirty = 0, installed_at = NOW()")
      .setParameter(1, worldId)
      .setParameter(2, baseContentVersion)
      .executeUpdate();
  }
}
