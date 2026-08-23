import { Routes } from '@angular/router';
import { AllCommunityModule, ModuleRegistry } from 'ag-grid-community';
import { AdminShell } from './admin-shell/admin-shell';
import { AdminHome } from './admin-home/admin-home';
import { Characters } from './characters/characters';
import { Rooms } from './rooms/rooms';
import { Items } from './items/items';
import { Areas } from './areas/areas';
import { Guilds } from './guilds/guilds';
import { Manpages } from './manpages/manpages';
import { Methods } from './methods/methods';
import { Commands } from './commands/commands';
import { Events } from './events/events';
import { Attributes } from './attributes/attributes';
import { Worldattributes } from './worldattributes/worldattributes';
import { Banishment } from './banishment/banishment';
import { Boards } from './boards/boards';
import { Blogs } from './blogs/blogs';
import Templates from './templates/templates';
import { Systemlogs } from './systemlogs/systemlogs';
import { Emotions } from './emotions/emotions';
import { Adverbs } from './adverbs/adverbs';

// ag-grid is registered here, at lazy-chunk load time, NOT in the eager root app.ts.
// This is what keeps ag-grid out of the player's initial bundle: the whole admin area
// (this module + everything it imports) only loads once a deputy navigates to /admin.
ModuleRegistry.registerModules([AllCommunityModule]);

/**
 * Lazily loaded, deputy-gated admin feature area (merged in from the former karchanadmin app,
 * M8). Mounted at /admin/* in the player app's routes behind a CanMatch deputy guard. AdminShell
 * renders the admin sub-navbar + <router-outlet>; the player shell provides the header/toasts/errors.
 */
export const ADMIN_ROUTES: Routes = [
  {
    path: '',
    component: AdminShell,
    children: [
      { path: 'blogs/:id', component: Blogs },
      { path: 'blogs', component: Blogs },
      { path: 'templates/:id', component: Templates },
      { path: 'templates', component: Templates },
      { path: 'systemlog', component: Systemlogs },
      { path: 'rooms/:id', component: Rooms },
      { path: 'rooms', component: Rooms },
      { path: 'areas/:id', component: Areas },
      { path: 'areas', component: Areas },
      { path: 'methods/:id', component: Methods },
      { path: 'methods', component: Methods },
      { path: 'commands/:id', component: Commands },
      { path: 'commands', component: Commands },
      { path: 'items/:id', component: Items },
      { path: 'items', component: Items },
      { path: 'ban', component: Banishment },
      { path: 'manpages/:id', component: Manpages },
      { path: 'manpages', component: Manpages },
      { path: 'events/:id', component: Events },
      { path: 'events', component: Events },
      { path: 'attributes/:name', component: Attributes },
      { path: 'attributes', component: Attributes },
      { path: 'worldattributes/:id', component: Worldattributes },
      { path: 'worldattributes', component: Worldattributes },
      { path: 'characters/:id', component: Characters },
      { path: 'characters', component: Characters },
      { path: 'boards/:id', component: Boards },
      { path: 'boards', component: Boards },
      { path: 'guilds/:id', component: Guilds },
      { path: 'guilds', component: Guilds },
      { path: 'emotions/:id', component: Emotions },
      { path: 'emotions', component: Emotions },
      { path: 'adverbs/:id', component: Adverbs },
      { path: 'adverbs', component: Adverbs },
      { path: '', component: AdminHome, pathMatch: 'full' },
    ],
  },
];
