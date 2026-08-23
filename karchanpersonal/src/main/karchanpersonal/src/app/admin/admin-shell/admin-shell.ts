import { Component, inject, signal } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { Currentadmin } from '../currentadmin/currentadmin';
import { ADMIN_BASE } from '../admin-routes';
import { ADMIN_NAV } from '../admin/admin-nav';

/**
 * Shell for the deputy-gated admin area (M8). Derived from the former karchanadmin root
 * component: it renders the admin sub-navbar and a child <router-outlet> for the 16 admin
 * features, plus the current-admin strip. The player shell (app.ts) already provides the
 * page header, theme, errors and toasts, so this shell does not repeat them.
 */
@Component({
  selector: 'app-admin-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, Currentadmin],
  templateUrl: './admin-shell.html',
  styleUrl: './admin-shell.css',
})
export class AdminShell {
  private router = inject(Router);

  /** The workspace home (`/admin`) and the grouped navigation, shared with the dashboard. */
  protected readonly adminHome = ADMIN_BASE;
  protected readonly nav = ADMIN_NAV;

  /** Mobile drawer state: the sidebar is a slide-in drawer below the lg breakpoint. */
  collapsed = signal(true);

  toggleCollapsed() {
    this.collapsed.update(value => !value);
  }

  closeDrawer() {
    this.collapsed.set(true);
  }

  /**
   * Context-sensitive help link. this.router.url is now e.g. /admin/commands or
   * /admin/commands/15 or /admin, so strip the /admin prefix before building the wiki URL.
   */
  getHelpLink(): string {
    let url = this.router.url.substring(1); // e.g. "admin/commands" or "admin/commands/15" or "admin"
    if (url === 'admin') {
      return '/wiki/Admin Pages.html';
    }
    if (url.startsWith('admin/')) {
      url = url.substring('admin/'.length); // "commands" or "commands/15"
    }
    if (url.indexOf('/') === -1) {
      return '/wiki/Admin' + url + '.html';
    }
    const wikiUrl = url.substring(0, url.indexOf('/'));
    return '/wiki/Admin' + wikiUrl + '.html';
  }
}
