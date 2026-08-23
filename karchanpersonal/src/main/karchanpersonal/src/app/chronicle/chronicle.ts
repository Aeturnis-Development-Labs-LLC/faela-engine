import {Component, inject, OnInit} from '@angular/core';
import {Chatlog} from '../play/chatlog/chatlog';
import {ChatlogService} from '../chatlog.service';
import {GameService} from '../game.service';
import {Log} from '../play/log.model';
import {Logger} from '../consolelog.service';

/**
 * The Chronicle (M10 Task 3) — a standalone, full-page view of the running log.
 * Reuses the Chatlog component (with its inline label suppressed) and loads the
 * server-stored log on entry, so the page has content even when the player
 * arrives outside an active game session.
 */
@Component({
  selector: 'app-chronicle',
  imports: [Chatlog],
  templateUrl: './chronicle.html',
  styleUrl: './chronicle.css',
})
export class Chronicle implements OnInit {
  private gameService = inject(GameService);
  private chatlogService = inject(ChatlogService);

  ngOnInit(): void {
    this.gameService.getLog().subscribe({
      next: (result: Log) => {
        this.chatlogService.setLog(new Log(result));
      },
      error: (err: any) => {
        Logger.logError('error loading chronicle', err);
      },
    });
  }
}
