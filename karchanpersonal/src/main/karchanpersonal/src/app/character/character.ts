import {Component, inject, OnInit, signal} from '@angular/core';
import {form, FormField} from '@angular/forms/signals';

import {Player} from '../player-settings/player.model';
import {Family} from '../player-settings/family.model';
import {PlayerService} from '../player.service';
import {ToastService} from '../toast.service';
import {Logger} from '../consolelog.service';

export interface CharacterData {
  title: string
  familyname: string
  homepageurl: string
  imageurl: string
  dateofbirth: string
  cityofbirth: string
  storyline: string
}

export interface FamilyData {
  toname: string
  description: string
}

/**
 * The Character page (M10 Task 4) — the charactersheet and family relations,
 * split out of the old combined settings page. Preferences, password, and
 * deletion live on the Settings page. Both pages load the full player and
 * preserve the fields they do not edit (here: websockets), so saving from
 * either never clobbers the other's data.
 */
@Component({
  selector: 'app-character',
  imports: [FormField],
  templateUrl: './character.html',
  styleUrl: './character.css',
})
export class Character implements OnInit {

  private playerService = inject(PlayerService);
  private toastService = inject(ToastService);

  player = signal(new Player());

  playerModel = signal<CharacterData>({
    title: '',
    familyname: '',
    homepageurl: '',
    imageurl: '',
    dateofbirth: '',
    cityofbirth: '',
    storyline: '',
  })

  playerForm = form(this.playerModel);

  familyModel = signal<FamilyData>({
    toname: '',
    description: ''
  })

  familyForm = form(this.familyModel)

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
      title: player.title ?? '',
      familyname: player.familyname ?? '',
      homepageurl: player.homepageurl ?? '',
      imageurl: player.imageurl ?? '',
      dateofbirth: player.dateofbirth ?? '',
      cityofbirth: player.cityofbirth ?? '',
      storyline: player.storyline ?? '',
    });
  }

  onSubmitPlayer(event: Event) {
    event.preventDefault();
    const newPlayer = this.prepareSavePlayer();
    this.playerService.updatePlayer(newPlayer).subscribe({
      next: (result: any) => {
        this.toastService.showMessage("Charactersheet successfully updated.", "Updated...");
      }
    });
  }

  private prepareSavePlayer(): Player {
    const formModel = this.playerModel();
    const original = this.player();
    // Compose the outgoing player from this page's fields plus the fields it does
    // not edit, taken from the loaded player — websockets in particular must be
    // preserved or saving the sheet would silently reset it (it lives on Settings).
    const savePlayer: Player = {
      name: original.name,
      title: formModel.title as string,
      familyname: formModel.familyname as string,
      sex: original.sex as string,
      description: original.description as string,
      guild: original.guild as string,
      homepageurl: formModel.homepageurl as string,
      imageurl: formModel.imageurl as string,
      cityofbirth: formModel.cityofbirth as string,
      dateofbirth: formModel.dateofbirth as string,
      storyline: formModel.storyline as string,
      familyvalues: original.familyvalues as Family[],
      websockets: original.websockets as boolean,
    };
    return savePlayer;
  }

  cancel() {
    this.resetForm(this.player());
  }

  setFamilyForm(family: Family) {
    this.familyModel.set({
      toname: family.toname,
      description: family.description
    });
  }

  onSubmitFamily(event: Event) {
    event.preventDefault();
    const formModel = this.familyModel();
    const toname = formModel.toname as string;
    const description = formModel.description as string;
    let family: Family | null = this.getFamily(toname);
    if (family === null) {
      family = new Family();
      family.toname = toname;
      family.description = description;
      this.add(family);
      return;
    }
    family.toname = toname;
    family.description = description;
    this.update(family);
  }

  private getFamily(toname: string): Family | null {
    const found: Family[] = this.player().familyvalues.filter((fam) => fam.toname === toname);
    if (found.length === 0) {
      return null;
    }
    return found[0];
  }

  delete(family: Family) {
    this.playerService.deleteFamily(family).subscribe(
      (result: any) => {
        this.player.update(player => {
          const index = player.familyvalues.indexOf(family, 0);
          if (index > -1) {
            player.familyvalues.splice(index, 1);
          }
          return player;
        });
        this.toastService.showMessage("Family entry successfully deleted.", "Deleted...");
      }
    );
  }

  add(family: Family) {
    this.playerService.updateFamily(family).subscribe(
      (result: any) => {
        this.player.update(player => {
          player.familyvalues.push(family);
          return player;
        });
        this.toastService.showMessage("Family entry successfully added.", "Added...");
      }
    );
  }

  update(family: Family) {
    this.playerService.updateFamily(family).subscribe((result: any) => {
      this.toastService.showMessage("Family entry successfully updated.", "Updated...");
    });
  }

  public getAllPossibleFamilyValues(): string[] {
    return Family.FAMILYVALUES;
  }
}
