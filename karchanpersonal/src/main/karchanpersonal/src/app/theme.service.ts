import { effect, Injectable, signal } from '@angular/core';
import { CookieService } from "ngx-cookie-service";

/**
 * Faela theme switch (M10). Light and dark are two moods of ONE design system
 * (faela-theme.css); switching is just the `data-bs-theme` attribute on <html>,
 * which re-colours Bootstrap and every Faela token. No stylesheet swapping.
 *
 * Dark state is a signal so bindings that read isDarkThemeActive() (e.g. the
 * ag-grid theme in the admin area) react to changes. The preference persists in
 * the `faeladarkmode` cookie at Path=/ so it is sent on every request — including
 * the post-login `/` landing (this is the M2 #313-b fix, by construction).
 */
@Injectable({
  providedIn: 'root',
})
export class ThemeService {

  readonly #darkmode = signal(false);

  constructor(private cookieService: CookieService) {
    this.#darkmode.set(this.cookieService.check('faeladarkmode'));
    // Apply once immediately (before first paint), then react to any change.
    this.applyTheme();
    effect(() => {
      this.applyTheme();
    });
  }

  toggleTheme(): void {
    this.#darkmode.set(!this.#darkmode());
    if (this.#darkmode()) {
      this.cookieService.set('faeladarkmode', 'true', 365, '/');
    } else {
      this.cookieService.delete('faeladarkmode', '/');
    }
    // No stylesheet swap — the effect reacts to the signal and sets data-bs-theme.
  }

  isDarkThemeActive(): boolean {
    return this.#darkmode();
  }

  private applyTheme(): void {
    document.documentElement.setAttribute('data-bs-theme', this.#darkmode() ? 'dark' : 'light');
  }
}
