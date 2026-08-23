import {Component, inject, OnInit, signal} from '@angular/core';
import {form, FormField} from '@angular/forms/signals';

import {Player} from './player.model';
import {Family} from './family.model';
import {PlayerService} from '../player.service';
import {ToastService} from '../toast.service';
import {ChatlogService} from '../chatlog.service';
import {Logger, LogLevel} from "../consolelog.service";

export interface PlayerSettingsData {
  websockets: boolean
  debuglog: LogLevel
}

export interface PasswordData {
  oldpassword: string
  password: string
  password2: string
}

/**
 * The Settings page (M10 Task 4) — preferences, password, and character
 * deletion, split out from the old combined page (the charactersheet and
 * family relations are now the Character page; the dark toggle lives in the
 * nav). Loads the full player and preserves every charactersheet field it does
 * not edit, so saving preferences never clobbers the sheet.
 */
@Component({
  selector: 'app-player-settings',
  imports: [FormField],
  templateUrl: './player-settings.html',
  styleUrl: './player-settings.css',
})
export class PlayerSettings implements OnInit {

  private playerService = inject(PlayerService);
  private chatlogService = inject(ChatlogService);
  private toastService = inject(ToastService);

  player = signal(new Player());

  playerModel = signal<PlayerSettingsData>({
    websockets: true,
    debuglog: Logger.getLogLevel() as LogLevel,
  })

  playerForm = form(this.playerModel);

  passwordModel = signal<PasswordData>({
    oldpassword: '',
    password: '',
    password2: '',
  })

  resetpasswordForm = form(this.passwordModel)

  ngOnInit() {
    this.playerService.getPlayer()
      .subscribe({
        next: (result: any) => {
          this.player.set(result as Player);
          this.resetForm(result);
        }
      });
  }

  resetForm(player: Player) {
    this.playerModel.set({
      websockets: player.websockets ?? true,
      debuglog: Logger.getLogLevel() as LogLevel,
    });
  }

  onSubmitPlayer(event: Event) {
    event.preventDefault();
    const newPlayer = this.prepareSavePlayer();
    if (newPlayer.websockets) {
      this.chatlogService.enableWebsockets();
    } else {
      this.chatlogService.disableWebsockets();
    }
    this.playerService.updatePlayer(newPlayer).subscribe({
      next: (result: any) => {
        this.toastService.showMessage("Settings successfully updated.", "Updated...");
      }
    });
  }

  private prepareSavePlayer(): Player {
    const formModel = this.playerModel();
    const original = this.player();

    const logLevel: LogLevel = formModel.debuglog as LogLevel;
    Logger.setLogLevel(logLevel);
    // Compose from the loaded player (every charactersheet field preserved) plus
    // this page's only persisted field, websockets. debuglog is client-only.
    const savePlayer: Player = {
      name: original.name,
      title: original.title as string,
      familyname: original.familyname as string,
      sex: original.sex as string,
      description: original.description as string,
      guild: original.guild as string,
      homepageurl: original.homepageurl as string,
      imageurl: original.imageurl as string,
      cityofbirth: original.cityofbirth as string,
      dateofbirth: original.dateofbirth as string,
      storyline: original.storyline as string,
      familyvalues: original.familyvalues as Family[],
      websockets: formModel.websockets as boolean,
    };
    return savePlayer;
  }

  cancel() {
    this.resetForm(this.player());
  }

  onSubmitResetPassword(event: Event) {
    event.preventDefault();
    const formModel = this.passwordModel();
    const oldpassword = formModel.oldpassword as string;
    const password = formModel.password as string;
    const password2 = formModel.password2 as string;
    this.playerService.resetPassword(this.player().name, oldpassword, password, password2).subscribe((result: any) => {
      this.toastService.showMessage("Password reset.", "Reset...");
    });
    this.passwordModel.set({
      oldpassword: '',
      password: '',
      password2: '',
    })
  }

  deleteCharacter() {
    if (confirm('Are you sure you want to delete this character? This cannot be undone.')) {
      this.playerService.deleteCharacter().subscribe(
        (result: any) => {
          if (window.location !== window.parent.location) {
            window.parent.location.href = '/index.html?logout=true';
          }
          window.location.href = '/index.html?logout=true';
        }
      );
    }
  }
}
