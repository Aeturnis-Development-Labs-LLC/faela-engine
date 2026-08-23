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

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import mmud.world.WorldBecameReady;

import org.testng.annotations.Test;

/**
 * ADR-0004: a world becoming READY must reconcile the Chronicle invariant — this is what closes the
 * "seeded/imported characters have no canonical page until first logon" gap by folding the reconcile into
 * world activation.
 */
public class WorldReadyChronicleReconcilerTest
{
  @Test
  public void aWorldBecomingReadyReconcilesTheMissingCanonicalPages()
  {
    WorldReadyChronicleReconciler reconciler = new WorldReadyChronicleReconciler();
    reconciler.wikipageService = mock(WikipageService.class);
    when(reconciler.wikipageService.ensureMissingCanonicalPages()).thenReturn(3);

    reconciler.onWorldReady(new WorldBecameReady("ACTIVATION", 1L));

    verify(reconciler.wikipageService).ensureMissingCanonicalPages();
  }
}
