import {Component, inject} from '@angular/core';
import {PlayerService} from '../player.service';

/**
 * The game strip is now just a login guard (M10 Task 4): the redundant welcome
 * banner and duplicate Play/Log out links moved into the nav, and the new-mail
 * check moved to the shell (App), where it drives a dot on the Mail nav item.
 */
@Component({
  selector: 'app-game',
  imports: [],
  templateUrl: './game.html',
  styleUrl: './game.css',
})
export class Game {
  private playerService: PlayerService = inject(PlayerService)

  public isLoggedIn(): boolean {
    return this.playerService.isLoggedIn();
  }
}
