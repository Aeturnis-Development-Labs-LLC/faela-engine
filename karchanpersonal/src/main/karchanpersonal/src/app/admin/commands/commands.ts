import {Component, computed, inject, OnInit, signal} from '@angular/core';
import {form, FormField} from '@angular/forms/signals';
import {RouterLink} from '@angular/router';
import {ToastService} from '../../toast.service';
import {CommandsRestService} from '../commands-rest.service';
import {WorkspaceComponent} from '../admin/workspace.component';
import {Command} from './command.model';
import {ColDef} from "ag-grid-community";
import {AgGridAngular} from 'ag-grid-angular';
import {rowSelection} from '../aggrid.utils';
import {ADMIN_ROUTE} from '../admin-routes';

export interface CommandData {
  command: string;
  methodName: string;
  room: number | null;
  callable: boolean;
  owner: string;
}

@Component({
  selector: 'app-commands',
  imports: [FormField, AgGridAngular, RouterLink],
  templateUrl: './commands.html',
  styleUrls: ['./commands.css', '../admin/admin-workspace.css'],
})
export class Commands extends WorkspaceComponent<Command, number> implements OnInit {
  override restService = inject(CommandsRestService);
  override toastService = inject(ToastService);
  protected override readonly entityRoute = ADMIN_ROUTE.commands;

  /** Admin routes for the Method/Room relation links (were bare pre-merge `/methods`,`/rooms`). */
  protected readonly methodsRoute = ADMIN_ROUTE.methods;
  protected readonly roomsRoute = ADMIN_ROUTE.rooms;

  protected override idFromParam(raw: string): number | null {
    const n = Number(raw);
    return isNaN(n) ? null : n;
  }

  /** Authoritative (Java-engine) pattern error from the server, set on blur; cleared while typing. */
  private readonly serverPatternError = signal<string | null>(null);

  /** Instant advisory check as the deputy types (JS regex ≈ but not identical to Java's). */
  private readonly clientPatternError = computed<string | null>(() => {
    const pattern = this.commandModel().command;
    if (!pattern) {
      return null;
    }
    try {
      new RegExp(pattern);
      return null;
    } catch (e) {
      return (e as Error).message;
    }
  });

  /** The message to show under the Command field — server answer wins, client hint fills in. */
  protected readonly patternError = computed<string | null>(() =>
    this.serverPatternError() ?? this.clientPatternError());

  /** Clear a stale server verdict as soon as the deputy edits the pattern (the client hint is instant). */
  protected onPatternInput(): void {
    this.serverPatternError.set(null);
  }

  /** Confirm the pattern with the server's Java regex engine (on blur). Advisory only — the save
   *  endpoint is the actual gate. A failed round-trip falls back silently to the client hint. */
  protected checkPattern(): void {
    const pattern = this.commandModel().command;
    if (!pattern) {
      this.serverPatternError.set(null);
      return;
    }
    this.restService.validatePattern(pattern).subscribe({
      next: r => this.serverPatternError.set(r.ok ? null : (r.message ?? 'Invalid pattern.')),
      error: () => this.serverPatternError.set(null),
    });
  }

  override colDefs: ColDef<any, any>[] = [
    {field: "id", filter: true, width: 150},
    {field: "command", filter: true, width: 100},
    {field: "methodName", filter: true, width: 100},
    {field: "room", filter: true, width: 100},
    {field: "owner", filter: true, width: 100},
    {field: "creation"}
  ];

  commandModel = signal<CommandData>({
    callable: false,
    command: "",
    methodName: "",
    owner: "",
    room: null
  });

  form = form(this.commandModel);

  ngOnInit(): void {
    this.watchRoute();
  }

  override setForm(): void {
    const command = this.item();
    this.commandModel.set({
      command: command.command ?? "",
      callable: command.callable ?? false,
      methodName: command.methodName ?? "",
      owner: command.owner ?? "",
      room: command.room ?? null,
    });
  }

  override makeItem(): Command {
    return new Command();
  }

  override getForm(): Command {
    const command = this.item();
    const formModel = this.commandModel();
    command.command = formModel.command;
    command.callable = formModel.callable;
    command.methodName = formModel.methodName;
    command.owner = formModel.owner == "" ? null : formModel.owner;
    command.room = formModel.room;
    return command;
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
