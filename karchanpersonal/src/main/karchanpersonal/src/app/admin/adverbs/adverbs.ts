import {Component, inject, OnInit, signal} from '@angular/core';
import {form, FormField} from '@angular/forms/signals';
import {WorkspaceComponent} from '../admin/workspace.component';
import {Adverb} from './adverb.model';
import {ColDef} from 'ag-grid-community';
import {rowSelection} from '../aggrid.utils';
import {ToastService} from '../../toast.service';
import {AdverbsRestService} from '../adverbs-rest.service';
import {AgGridAngular} from 'ag-grid-angular';

export interface AdverbData {
  name: string;
}

/**
 * Deputy authoring for the adverb vocabulary (ADR-0003 Phase 1). An adverb is only a name (the key), so the
 * screen is create + delete; a save reloads the runtime snapshot with no rebuild.
 */
@Component({
  selector: 'app-adverbs',
  imports: [AgGridAngular, FormField],
  templateUrl: './adverbs.html',
  styleUrls: ['./adverbs.css', '../admin/admin-workspace.css'],
})
export class Adverbs extends WorkspaceComponent<Adverb, string> implements OnInit {

  override restService = inject(AdverbsRestService);
  override toastService = inject(ToastService);
  protected override readonly entityRoute = '/admin/adverbs';

  protected override idFromParam(raw: string): string | null {
    return raw === '' ? null : raw;
  }

  override colDefs: ColDef[] = [
    {field: "name", filter: true, width: 220},
  ];

  adverbModel = signal<AdverbData>({name: ""});

  form = form(this.adverbModel);

  ngOnInit(): void {
    this.watchRoute();
  }

  override setForm(): void {
    this.adverbModel.set({name: this.item().name ?? ""});
  }

  override makeItem(): Adverb {
    return new Adverb();
  }

  override getForm(): Adverb {
    const item = this.item();
    item.name = this.adverbModel().name;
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
