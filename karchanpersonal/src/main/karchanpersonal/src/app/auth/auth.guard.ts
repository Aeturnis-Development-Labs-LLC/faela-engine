import { inject } from '@angular/core';
import { CanActivateFn } from '@angular/router';
import { PlayerService } from '../player.service';

/**
 * Requires a logged-in player (M10). Without a session the player surfaces would
 * still mount and fire REST calls that 401 — spamming error toasts — so gate them.
 *
 * Not logged in -> full-page redirect to the website login at '/' (a different
 * context root, faela-web, not an Angular route), and cancel the in-app navigation.
 * UX gating only; the backend stays independently authoritative.
 */
export const authGuard: CanActivateFn = (): boolean => {
  const player = inject(PlayerService);
  if (player.isLoggedIn()) {
    return true;
  }
  window.location.href = '/';
  return false;
};
