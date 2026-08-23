import {Component, inject, OnInit, signal} from '@angular/core';
import {form, FormField} from '@angular/forms/signals';
import {WorkspaceComponent} from '../admin/workspace.component';
import {Worldattribute} from './worldattribute.model';
import {ColDef} from 'ag-grid-community';
import {rowSelection} from '../aggrid.utils';
import {ToastService} from '../../toast.service';
import {WorldattributesRestService} from '../worldattributes-rest.service';
import {AgGridAngular} from 'ag-grid-angular';

export interface WorldattributeData {
  name: string;
  type: string;
  contents: string;
  owner: string;
}

@Component({
  selector: 'app-worldattributes',
  imports: [AgGridAngular, FormField],
  templateUrl: './worldattributes.html',
  styleUrls: ['./worldattributes.css', '../admin/admin-workspace.css'],
})
export class Worldattributes extends WorkspaceComponent<Worldattribute, string> implements OnInit {

  override restService = inject(WorldattributesRestService);
  override toastService = inject(ToastService);
  protected override readonly entityRoute = '/admin/worldattributes';

  /** World State entries are keyed by name; the raw URL segment is the id. */
  protected override idFromParam(raw: string): string | null {
    return raw === '' ? null : raw;
  }

  override colDefs: ColDef[] = [
    {field: "name", filter: true, width: 150},
    {field: "type", filter: true, width: 100},
    {field: "owner", filter: true, width: 100},
    {field: "creation"},
  ];

  worldattributeModel = signal<WorldattributeData>({
    name: "",
    type: "",
    contents: "",
    owner: ""
  });

  form = form(this.worldattributeModel);

  ngOnInit(): void {
    this.watchRoute();
  }

  override setForm(): void {
    const method = this.item();
    this.worldattributeModel.set({
      name: method.name ?? "",
      type: method.type ?? "",
      contents: method.contents ?? "",
      owner: method.owner ?? ""
    });
  }

  override makeItem(): Worldattribute {
    return new Worldattribute();
  }

  override getForm(): Worldattribute {
    const method = this.item();
    const formModel = this.worldattributeModel();
    method.name = formModel.name;
    method.type = formModel.type == "" ? null : formModel.type;
    method.contents = formModel.contents == "" ? null : formModel.contents;
    method.owner = formModel.owner == "" ? null : formModel.owner;
    return method;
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
