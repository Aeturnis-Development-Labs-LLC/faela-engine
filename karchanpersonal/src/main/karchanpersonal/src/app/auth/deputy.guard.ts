import { inject } from '@angular/core';
import { CanMatchFn, Router, UrlTree } from '@angular/router';
import { PlayerService } from '../player.service';

/**
 * Gates the lazy admin feature area (M8). Uses CanMatch (not CanActivate) so the admin
 * route is never even matched — and its ag-grid chunk never fetched — for a non-deputy.
 *
 * This is UX/feature gating only. The backend REST endpoints are independently authoritative
 * (@RolesAllowed("deputy")); a forged karchanroles cookie is still denied by the server.
 *
 * Returns a UrlTree (redirect to /settings) rather than false: there is no wildcard route, so a
 * bare false would match nothing and throw a navigation error on a non-deputy deep-link.
 */
export const deputyGuard: CanMatchFn = (): boolean | UrlTree => {
  const player = inject(PlayerService);
  const router = inject(Router);
  return player.isDeputy() ? true : router.parseUrl('/settings');
};
