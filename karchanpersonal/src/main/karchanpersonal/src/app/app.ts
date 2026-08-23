import { Component, inject, OnInit, signal } from '@angular/core';
import { Router, RouterOutlet, RouterLink, RouterLinkActive } from '@angular/router';
import { Toasts } from './toasts/toasts';
import { Errors } from './errors/errors';
import { Game } from './game/game';
import { PlayerService } from './player.service';
import { GameService } from './game.service';
import { ThemeService } from './theme.service';
import { ToastService } from './toast.service';
import { HasNewMail } from './game/newmail.model';
import { environment } from '../environments/environment';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, Toasts, Errors, Game],
  templateUrl: './app.html',
  styleUrl: './app.css'
})
export class App implements OnInit {

  protected readonly playerService = inject(PlayerService);
  protected readonly gameService = inject(GameService);
  protected readonly themeService = inject(ThemeService);
  private readonly toastService = inject(ToastService);
  private readonly router = inject(Router);

  private readonly LOGOUT_URL = '/game/goodbye.html?logout=true';

  protected readonly title = signal('Faela' + (environment.production ? "" : " (DEV)"));

  /** New-mail indicator for the Mail nav item (moved out of the old game strip). */
  protected readonly hasNewMail = signal(false);

  collapsed = true;
  characterOpen = false;

  ngOnInit(): void {
    // Don't probe for mail when logged out — the request 401s and the service
    // surfaces it as an error toast. (The player routes are gated by authGuard.)
    if (!this.playerService.isLoggedIn()) {
      return;
    }
    this.playerService.hasNewMail().subscribe({
      next: (result: HasNewMail) => {
        if (result.hasMail) {
          this.hasNewMail.set(true);
          this.toastService.showMessage('You have new mail.', 'Message');
        }
      },
      error: () => { /* not logged in / transport error — the guard strip covers it */ },
    });
  }

  toggleCharacter(): void {
    this.characterOpen = !this.characterOpen;
  }

  /** Collapse the mobile nav and close the Character menu after navigating. */
  closeMenus(): void {
    this.collapsed = true;
    this.characterOpen = false;
  }

  toggleTheme(): void {
    this.themeService.toggleTheme();
  }

  isDark(): boolean {
    return this.themeService.isDarkThemeActive();
  }

  /** The in-game status strip is a player thing; hide it while in the admin area. */
  showGameStrip(): boolean {
    return !this.router.url.startsWith('/admin');
  }

  /**
   * Log out. The character stays `active` in the game (and so on the `who` list) until the game
   * session is explicitly ended, so clearing the login alone left a ghost online for hours. Call
   * `quit` first to deactivate, then continue to the website logout page. The redirect happens
   * whether quit succeeds or fails — if the character was not actually in the game, `quit` 401s,
   * which must not block logging out.
   */
  logout(event: Event): void {
    event.preventDefault();
    const done = () => { window.location.href = this.LOGOUT_URL; };
    this.gameService.quitGame().subscribe({ next: done, error: done });
  }
}
