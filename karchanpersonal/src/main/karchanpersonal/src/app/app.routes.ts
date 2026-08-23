import { Routes } from '@angular/router';
import { Guilds } from './guilds/guilds';
import { Mails } from './mails/mails';
import { PlayerSettings } from './player-settings/player-settings';
import { Wikipages } from './wikipages/wikipages';
import { MyPage } from './my-page/my-page';
import { Pictures } from './pictures/pictures';
import { Play } from './play/play';
import { Chronicle } from './chronicle/chronicle';
import { Character } from './character/character';
import { Legal } from './legal/legal';
import { deputyGuard } from './auth/deputy.guard';
import { authGuard } from './auth/auth.guard';

export const routes: Routes = [
  // Player surfaces require a session; without one, authGuard redirects to the
  // website login rather than letting the surface mount and 401-spam toasts.
  { path: 'settings', component: PlayerSettings, canActivate: [authGuard] },
  { path: 'character', component: Character, canActivate: [authGuard] },
  { path: 'mail', component: Mails, canActivate: [authGuard] },
  { path: 'guild', component: Guilds, canActivate: [authGuard] },
  // "My Codex" — the player's own Codex page (rendered view + edit toggle).
  { path: 'mypage', component: MyPage, canActivate: [authGuard] },
  // The full wiki editor stays for deep links (guild pages, lore pages, deputy work),
  // but is no longer the primary nav entry point.
  { path: 'wikipages/:title', component: Wikipages, canActivate: [authGuard] },
  { path: 'play', component: Play, canActivate: [authGuard] },
  { path: 'chronicle', component: Chronicle, canActivate: [authGuard] },
  { path: 'pictures', component: Pictures, canActivate: [authGuard] },
  // Footer legal stubs — one component, route data supplies the copy.
  { path: 'legal/terms', component: Legal, data: { title: 'Terms of Service', blurb: 'The Faela Terms of Service govern your use of the game and this site. They are being finalized.' } },
  { path: 'legal/privacy', component: Legal, data: { title: 'Privacy Policy', blurb: 'The Faela Privacy Policy explains what information we collect and how it is used. It is being finalized.' } },
  { path: 'legal/conduct', component: Legal, data: { title: 'Code of Conduct', blurb: 'Faela is a shared world. Our Code of Conduct sets out the standards of behaviour expected of every player. It is being finalized.' } },
  { path: 'legal/contact', component: Legal, data: { title: 'Contact', blurb: 'Questions, reports, or feedback for the Faela team are always welcome.', email: 'contact@aeturnis.dev' } },
  // Deputy-only admin area (M8). CanMatch means the lazy chunk — and its ag-grid
  // dependency — is never fetched for a non-deputy; the guard redirects them to /settings.
  {
    path: 'admin',
    canActivate: [authGuard],
    canMatch: [deputyGuard],
    loadChildren: () => import('./admin/admin.routes').then(m => m.ADMIN_ROUTES),
  },
];
