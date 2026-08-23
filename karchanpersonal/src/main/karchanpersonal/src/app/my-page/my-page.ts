import {Component, inject, OnInit, signal} from '@angular/core';
import {DatePipe} from '@angular/common';
import {FormsModule} from '@angular/forms';
import {PlayerService} from '../player.service';
import {ToastService} from '../toast.service';
import {Wikipage} from '../wikipages/wikipage.model';
import {Logger} from '../consolelog.service';

/**
 * "My Codex" — the logged-in character's own Codex (wiki page), Person:&lt;name&gt;.
 * Replaces the old raw "create a wiki page" form as the player-facing entry point.
 * Shows the Codex rendered (as it appears in the public Registries) with an Edit toggle
 * that reveals a slim content/summary editor; the Codex itself is auto-created at
 * character birth, so this never has to create it, only view and edit it.
 */
@Component({
  selector: 'app-my-page',
  imports: [DatePipe, FormsModule],
  templateUrl: './my-page.html',
  styleUrl: './my-page.css',
})
export class MyPage implements OnInit {
  private playerService = inject(PlayerService);
  private toastService = inject(ToastService);

  name = signal('');
  title = signal('');
  publicUrl = signal('');
  wikipage = signal<Wikipage | null>(null);
  renderedHtml = signal('');
  notFound = signal(false);

  editing = signal(false);
  editContent = signal('');
  editSummary = signal('');
  previewHtml = signal('');

  ngOnInit(): void {
    const name = this.playerService.getName();
    const title = 'Person:' + name;
    this.name.set(name);
    this.title.set(title);
    this.publicUrl.set('/wiki/' + title + '.html');
    this.load(title);
  }

  private load(title: string): void {
    this.playerService.getWikipage(title).subscribe({
      next: (wp: Wikipage) => {
        this.wikipage.set(wp);
        this.notFound.set(false);
        this.render(wp.content);
      },
      error: () => {
        // Page missing (rare: covered by logon self-heal + the reconcile backfill).
        this.notFound.set(true);
      },
    });
  }

  /** Render raw wiki markup to HTML using the same server renderer the public page uses. */
  private render(content: string): void {
    this.playerService.getWikipagePreview(content).subscribe({
      next: (html: string) => this.renderedHtml.set(html),
      error: (err: any) => Logger.logError('my-page preview', err),
    });
  }

  startEdit(): void {
    const wp = this.wikipage();
    if (!wp) {
      return;
    }
    this.editContent.set(wp.content);
    this.editSummary.set(wp.summary ?? '');
    this.previewHtml.set('');
    this.editing.set(true);
  }

  preview(): void {
    this.playerService.getWikipagePreview(this.editContent()).subscribe({
      next: (html: string) => this.previewHtml.set(html),
    });
  }

  cancel(): void {
    this.editing.set(false);
  }

  save(): void {
    const wp = this.wikipage();
    if (!wp) {
      return;
    }
    const updated: Wikipage = {
      ...wp,
      content: this.editContent(),
      summary: this.editSummary() ?? '',
      comment: wp.comment ?? '',
    };
    this.playerService.updateWikipage(updated).subscribe({
      complete: () => {
        this.wikipage.set(updated);
        this.render(updated.content);
        this.editing.set(false);
        this.toastService.showMessage('Your page has been saved.', 'Saved');
      },
    });
  }
}
