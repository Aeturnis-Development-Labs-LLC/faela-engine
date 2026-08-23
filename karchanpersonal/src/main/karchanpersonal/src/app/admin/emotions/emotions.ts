import {Component, inject, OnInit, signal} from '@angular/core';
import {form, FormField} from '@angular/forms/signals';
import {WorkspaceComponent} from '../admin/workspace.component';
import {Emotion} from './emotion.model';
import {ColDef} from 'ag-grid-community';
import {rowSelection} from '../aggrid.utils';
import {ToastService} from '../../toast.service';
import {EmotionsRestService} from '../emotions-rest.service';
import {AgGridAngular} from 'ag-grid-angular';

export interface EmotionData {
  name: string;
  firstPersonPhrase: string;
  thirdPersonPhrase: string;
  targeted: boolean;
}

/**
 * Deputy authoring for the emote vocabulary (ADR-0003 Phase 1). Emotes are World data — a save here changes
 * what players can type, with no rebuild: the server reloads the runtime snapshot atomically.
 */
@Component({
  selector: 'app-emotions',
  imports: [AgGridAngular, FormField],
  templateUrl: './emotions.html',
  styleUrls: ['./emotions.css', '../admin/admin-workspace.css'],
})
export class Emotions extends WorkspaceComponent<Emotion, string> implements OnInit {

  override restService = inject(EmotionsRestService);
  override toastService = inject(ToastService);
  protected override readonly entityRoute = '/admin/emotions';

  /** Emotions are keyed by name (the typed verb); the raw URL segment is the id. */
  protected override idFromParam(raw: string): string | null {
    return raw === '' ? null : raw;
  }

  override colDefs: ColDef[] = [
    {field: "name", filter: true, width: 130},
    {field: "firstPersonPhrase", headerName: "First person", filter: true, width: 170},
    {field: "thirdPersonPhrase", headerName: "Third person", filter: true, width: 170},
    {field: "targeted", width: 100},
  ];

  emotionModel = signal<EmotionData>({
    name: "",
    firstPersonPhrase: "",
    thirdPersonPhrase: "",
    targeted: false
  });

  form = form(this.emotionModel);

  ngOnInit(): void {
    this.watchRoute();
  }

  override setForm(): void {
    const item = this.item();
    this.emotionModel.set({
      name: item.name ?? "",
      firstPersonPhrase: item.firstPersonPhrase ?? "",
      thirdPersonPhrase: item.thirdPersonPhrase ?? "",
      targeted: item.targeted ?? false
    });
  }

  override makeItem(): Emotion {
    return new Emotion();
  }

  override getForm(): Emotion {
    const item = this.item();
    const model = this.emotionModel();
    item.name = model.name;
    item.firstPersonPhrase = model.firstPersonPhrase;
    item.thirdPersonPhrase = model.thirdPersonPhrase;
    item.targeted = model.targeted;
    return item;
  }

  override setItemById(id: string | null | undefined): boolean {
    if (id === undefined || id === null) {
      return false;
    }
    this.restService.get(id).subscribe({
      next: (data) => {
        if (data !== undefined) {
          this.item.set(data);
          this.setForm();
          this.mode.set('edit');
        }
      }
    });
    return false;
  }

  protected readonly rowSelection = rowSelection;
}
