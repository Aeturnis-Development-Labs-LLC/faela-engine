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
package mmud.services;

import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;

import mmud.world.WorldBecameReady;

/**
 * Reconciles the Chronicle invariant — every character/guild has its canonical {@code Person:}/{@code Guild:}
 * wikipage — whenever a world becomes READY (ADR-0004). This closes the gap where a world loaded outside the
 * normal birth flow (the dev seed inserts characters by raw SQL; 2b's {@code ContentLoader} will import a
 * world wholesale) would otherwise have no canonical pages until each character's first game logon or a manual
 * deputy reconcile.
 *
 * <p>It reacts to the Tier-P {@link WorldBecameReady} event rather than being called by the lifecycle service,
 * so world knowledge stays out of {@code WorldStateService}. The reconcile is idempotent (creates only missing
 * pages) and defensive (each page failure is logged, never propagated), so re-firing on every activation is
 * safe and cheap in steady state.
 */
@ApplicationScoped
public class WorldReadyChronicleReconciler
{
  private static final Logger LOGGER = Logger.getLogger(WorldReadyChronicleReconciler.class.getName());

  @Inject
  WikipageService wikipageService; // package-private for the observer test

  void onWorldReady(@Observes WorldBecameReady event)
  {
    int created = wikipageService.ensureMissingCanonicalPages();
    LOGGER.log(Level.INFO, "World READY ({0}): reconciled {1} missing canonical Chronicle page(s).",
      new Object[]{event.trigger(), created});
  }
}
