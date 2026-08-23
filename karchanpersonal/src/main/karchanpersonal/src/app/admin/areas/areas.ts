import {Component, inject, OnInit, signal} from '@angular/core';
import {AgGridAngular} from 'ag-grid-angular';
import {form, FormField} from '@angular/forms/signals';
import {WorkspaceComponent} from '../admin/workspace.component';
import {Area} from './area.model';
import {ToastService} from '../../toast.service';
import {AreasRestService} from '../areas-rest.service';
import {ColDef} from 'ag-grid-community';
import {Logger} from '../../consolelog.service';
import {rowSelection} from '../aggrid.utils';
import {ADMIN_ROUTE} from '../admin-routes';

export interface AreaData {
  area: string,
  description: string,
  shortdesc: string,
  owner: string,
}

@Component({
  selector: 'app-areas',
  imports: [AgGridAngular, FormField],
  templateUrl: './areas.html',
  styleUrls: ['./areas.css', '../admin/admin-workspace.css'],
})
export class Areas extends WorkspaceComponent<Area, string> implements OnInit {
  override restService = inject(AreasRestService);
  override toastService = inject(ToastService);
  protected override readonly entityRoute = ADMIN_ROUTE.areas;

  /** Areas are keyed by name, so the raw URL segment is the id (empty is not a valid name). */
  protected override idFromParam(raw: string): string | null {
    return raw === '' ? null : raw;
  }

  override colDefs: ColDef[] = [
    {field: "area", filter: true, width: 150},
    {field: "owner", filter: true, width: 100},
    {field: "creation"},
  ];

  areaModel = signal<AreaData>({
    area: '',
    description: '',
    shortdesc: '',
    owner: '',
  });

  form = form(this.areaModel)

  ngOnInit() {
    this.watchRoute();
  }

  override setItemById(id: string | undefined | null) {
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

  override setForm(): void {
    const area = this.item();
    Logger.logEntering("setForm");
    this.areaModel.set({
      area: area.area ?? "",
      description: area.description ?? "",
      owner: area.owner ?? "",
      shortdesc: area.shortdesc ?? "",
    })
  }

  override getForm(): Area {
    const area = this.item();
    const formModel = this.areaModel();
    area.area = formModel.area;
    area.description = formModel.description == "" ? null : formModel.description;
    area.shortdesc = formModel.shortdesc == "" ? null : formModel.shortdesc;
    area.owner = formModel.owner == "" ? null : formModel.owner;
    return area;
  }

  override makeItem(): Area {
    return new Area();
  }

  protected readonly rowSelection = rowSelection;
}
