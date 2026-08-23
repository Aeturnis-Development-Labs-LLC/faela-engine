import {Component, computed, inject, OnInit, signal} from '@angular/core';
import { ADMIN_ROUTE } from '../admin-routes';
import {form, FormField} from '@angular/forms/signals';
import {RouterLink} from '@angular/router';
import {MudEvent} from './event.model';
import {WorkspaceComponent} from '../admin/workspace.component';
import {ToastService} from '../../toast.service';
import {ColDef} from 'ag-grid-community';
import {LinkRenderer} from '../link-renderer/link-renderer';
import {EventsRestService} from '../events-rest.service';
import {AgGridAngular} from 'ag-grid-angular';
import {rowSelection} from '../aggrid.utils';
import {SCHEDULE_PRESETS, SchedulePreset, describeSchedule, nextRuns} from '../schedule-util';

export interface EventData {
  eventid: number | null;
  name: string;
  month: number | null;
  dayofmonth: number | null;
  hour: number | null;
  minute: number | null;
  dayofweek: number | null;
  callable: boolean;
  methodname: string;
  room: number | null;
  owner: string;
}

@Component({
  selector: 'app-events',
  imports: [FormField, AgGridAngular, RouterLink],
  templateUrl: './events.html',
  styleUrls: ['./events.css', '../admin/admin-workspace.css'],
})
export class Events extends WorkspaceComponent<MudEvent, number> implements OnInit {

  override restService = inject(EventsRestService);
  override toastService = inject(ToastService);
  protected override readonly entityRoute = ADMIN_ROUTE.events;

  /** Admin routes for the relation Open links (name → character, methodname → method, room → room). */
  protected readonly charactersRoute = ADMIN_ROUTE.characters;
  protected readonly methodsRoute = ADMIN_ROUTE.methods;
  protected readonly roomsRoute = ADMIN_ROUTE.rooms;

  protected override idFromParam(raw: string): number | null {
    const n = Number(raw);
    return isNaN(n) ? null : n;
  }

  override colDefs: ColDef[] = [
    {field: "eventid", filter: true, width: 150},
    {field: "name", filter: true, width: 100, cellRenderer: LinkRenderer, cellRendererParams: {prefix: ADMIN_ROUTE.characters}},
    {
      field: "methodname",
      filter: true,
      width: 100,
      cellRenderer: LinkRenderer,
      cellRendererParams: {prefix: ADMIN_ROUTE.methods}
    },
    {field: "room", filter: true, width: 100, cellRenderer: LinkRenderer, cellRendererParams: {prefix: ADMIN_ROUTE.rooms}},
    {field: "owner", filter: true, width: 100},
    {field: "creation", filter: true, width: 100},
  ];

  eventModel = signal<EventData>({
    callable: false,
    dayofmonth: null,
    dayofweek: null,
    eventid: null,
    hour: null,
    methodname: "",
    minute: null,
    month: null,
    name: "",
    owner: "",
    room: null
  });

  form = form(this.eventModel);

  /** Human schedule authoring over the raw cron fields (doc §15); the raw fields stay authoritative. */
  protected readonly presets = SCHEDULE_PRESETS;
  protected readonly scheduleSummary = computed(() => describeSchedule(this.eventModel()));
  protected readonly nextFireTimes = computed(() => nextRuns(this.eventModel(), 5));

  protected applyPreset(preset: SchedulePreset): void {
    this.eventModel.update(m => ({...m, ...preset.fields}));
  }

  ngOnInit(): void {
    this.watchRoute();
  }

  override setForm(): void {
    const event = this.item();
    this.eventModel.set({
      eventid: event.eventid ?? null,
      callable: event.callable ?? false,
      dayofmonth: event.dayofmonth ?? null,
      dayofweek: event.dayofweek ?? null,
      hour: event.hour ?? null,
      methodname: event.methodname ?? "",
      minute: event.minute ?? null,
      month: event.month ?? null,
      name: event.name ?? "",
      owner: event.owner ?? "",
      room: event.room ?? null,
    });
  }

  override makeItem(): MudEvent {
    return new MudEvent();
  }

  override getForm(): MudEvent {
    const method = this.item();
    const formModel = this.eventModel();
    method.eventid = formModel.eventid;
    method.name = formModel.name == "" ? null : formModel.name;
    method.month = formModel.month;
    method.dayofmonth = formModel.dayofmonth;
    method.hour = formModel.hour;
    method.minute = formModel.minute;
    method.dayofweek = formModel.dayofweek;
    method.callable = formModel.callable;
    method.methodname = formModel.methodname == "" ? null : formModel.methodname;
    method.room = formModel.room;
    method.owner = formModel.owner == "" ? null : formModel.owner;
    return method;
  }

  override setItemById(id: number | null | undefined): boolean {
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
