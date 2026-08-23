import {Component, computed, inject, OnInit, signal} from '@angular/core';
import { ADMIN_ROUTE } from '../admin-routes';
import {form, FormField} from '@angular/forms/signals';
import {RouterLink} from '@angular/router';
import {Method} from './method.model';
import {WorkspaceComponent} from '../admin/workspace.component';
import {ToastService} from '../../toast.service';
import {MethodsRestService, BehaviorRevision, BehaviorValidation, SandboxTestResult} from '../methods-rest.service';
import {EventsRestService} from '../events-rest.service';
import {ColDef, SelectionChangedEvent} from 'ag-grid-community';
import {Command} from '../commands/command.model';
import {MudEvent} from '../events/event.model';
import {LinkRenderer} from '../link-renderer/link-renderer';
import {AgGridAngular} from 'ag-grid-angular';
import {rowSelection} from '../aggrid.utils';
import {CodeEditor} from '../code-editor/code-editor';
import {BehaviorContractService} from '../behavior-contract';
import {missingEntryPoints, syntaxDiagnostics} from '../behavior-validation';
import {UnifiedDiffComponent} from 'ngx-diff';

export interface MethodData {
  name: string;
  src: string;
  owner: string;
  apiVersion: number;
}

/** Starter source for a new v2 Behavior (ADR-0001): the single execute(ctx) entry point. */
const V2_SCAFFOLD = `function execute(ctx) {
  // ctx.trigger.kind is 'COMMAND' or 'SCHEDULE'.
  // ctx.actor / ctx.subject / ctx.room may be null — see the contract.
  // World access: ctx.persons, ctx.rooms, ctx.items, ctx.world.
  return null;
}
`;

/** Starter source for a legacy (v1) Behavior: command(person, command) and/or event(...). */
const V1_SCAFFOLD = `// Legacy (v1) Behavior. Define command(person, command) for a command,
// and/or one of event(person) / event(room) / event() for a schedule.
function command(person, command) {
  return null;
}
`;

@Component({
  selector: 'app-methods',
  imports: [AgGridAngular, FormField, RouterLink, CodeEditor, UnifiedDiffComponent],
  templateUrl: './methods.html',
  styleUrls: ['./methods.css', '../admin/admin-workspace.css'],
})
export class Methods extends WorkspaceComponent<Method, string> implements OnInit {

  override restService = inject(MethodsRestService);
  private eventsRestService = inject(EventsRestService);
  private contractService = inject(BehaviorContractService);
  override toastService = inject(ToastService);
  protected override readonly entityRoute = ADMIN_ROUTE.methods;
  protected readonly eventsRoute = ADMIN_ROUTE.events;

  /** Methods (Behaviors) are keyed by name; the raw URL segment is the id. */
  protected override idFromParam(raw: string): string | null {
    return raw === '' ? null : raw;
  }

  override colDefs: ColDef[] = [
    {field: "name", filter: true, width: 150},
    {field: "owner", filter: true, width: 100},
    {field: "creation"},
  ];

  commandsColDefs: ColDef[] = [
    {field: "id", filter: true, width: 100, cellRenderer: LinkRenderer, cellRendererParams: {prefix: ADMIN_ROUTE.commands}},
    {field: "command", filter: true, width: 150},
  ];

  methodModel = signal<MethodData>({
    name: "",
    src: "",
    owner: "",
    apiVersion: 1
  });

  form = form(this.methodModel);

  /** Bindings that reference this Behavior — its "Used by", and the source of its required entry points. */
  commands = signal<Command[]>([]);
  schedules = signal<MudEvent[]>([]);

  /** Immutable revision history (newest first) + the currently-selected revision for the diff. */
  history = signal<BehaviorRevision[]>([]);
  historyItem = signal<BehaviorRevision | null>(null);
  protected readonly diffOld = signal<string>('');
  protected readonly diffNew = signal<string>('');

  historyColDefs: ColDef[] = [
    {field: "version", width: 90},
    {field: "author", filter: true, width: 150},
    {field: "createdAt", width: 200},
  ];

  onHistorySelectionChanged = (event: SelectionChangedEvent) => {
    this.historyItem.set(event.api.getSelectedRows()[0] ?? null);
  };

  /** Diff the selected revision (old) against the current saved source (new). */
  protected compareWithCurrent(): void {
    const revision = this.historyItem();
    if (!revision) {
      return;
    }
    this.diffOld.set(revision.source ?? '');
    this.diffNew.set(this.item().src ?? '');
  }

  /** Runtime health of the current Behavior (A4.3), derived from its consecutive-failure state. */
  protected readonly healthStatus = computed<'Healthy' | 'Degraded' | 'Quarantined'>(() => {
    const method = this.item();
    if (method.quarantined) {
      return 'Quarantined';
    }
    return (method.failureCount ?? 0) > 0 ? 'Degraded' : 'Healthy';
  });

  /** Release the current Behavior from quarantine, then refresh its health from the server response. */
  protected releaseBehavior(): void {
    const name = this.item().name;
    if (!name) {
      return;
    }
    this.restService.release(name).subscribe({
      next: (data) => {
        if (data !== undefined && data.name) {
          this.item.set(data);
          this.toastService.showMessage(`Behavior '${name}' released from quarantine.`, 'Released');
        }
      }
    });
  }

  // ---- Sandbox Test tab (ADR-0002): a context builder that runs the current editor buffer ----
  protected readonly testTrigger = signal<'COMMAND' | 'SCHEDULE'>('COMMAND');
  protected readonly testFocusType = signal<'PERSON' | 'ROOM' | 'NONE'>('PERSON');
  protected readonly testFocusId = signal<string>('');
  protected readonly testCommand = signal<string>('');
  protected readonly testNow = signal<string>('');
  protected readonly testResult = signal<SandboxTestResult | null>(null);
  protected readonly testError = signal<string | null>(null);
  protected readonly testRunning = signal<boolean>(false);

  /** Switch trigger; COMMAND forces PERSON focus (the only valid row) and clears any prior result. */
  protected setTestTrigger(trigger: 'COMMAND' | 'SCHEDULE'): void {
    this.testTrigger.set(trigger);
    if (trigger === 'COMMAND') {
      this.testFocusType.set('PERSON');
    }
    this.clearTestOutput();
  }

  private clearTestOutput(): void {
    this.testResult.set(null);
    this.testError.set(null);
  }

  /** Run the current editor buffer in the sandbox with the chosen trigger/focus/command/clock. The source
   *  sent is the buffer, not the persisted Behavior; the run has zero effect on the live world. */
  protected runTest(): void {
    const name = this.item().name;
    if (!name) {
      return;
    }
    const trigger = this.testTrigger();
    const focusType = trigger === 'COMMAND' ? 'PERSON' : this.testFocusType();
    this.testRunning.set(true);
    this.clearTestOutput();
    this.restService.test(name, {
      source: this.methodModel().src ?? '',
      triggerKind: trigger,
      focusType,
      focusId: focusType === 'NONE' ? null : (this.testFocusId() || null),
      command: trigger === 'COMMAND' ? this.testCommand() : null,
      now: this.testNow() || null,
    }).subscribe({
      next: (result) => {
        this.testResult.set(result);
        this.testRunning.set(false);
      },
      error: (err) => {
        this.testError.set(err?.error?.message ?? err?.message ?? 'The test could not run.');
        this.testRunning.set(false);
      },
    });
  }

  /** Render a side-effect's detail map as a compact "key = value" string for the journal list. */
  protected detailText(detail: { [key: string]: any }): string {
    return Object.entries(detail ?? {})
      .map(([key, value]) => `${key} = ${value === null ? '∅' : value}`)
      .join(', ');
  }

  /** Advisory client-side syntax diagnostics for the editor's lint gutter (server is authoritative). */
  protected readonly srcDiagnostics = computed(() => syntaxDiagnostics(this.methodModel().src));

  /** Entry points this Behavior is obliged to define, derived from its bindings AND its contract version
   *  (ADR-0001): a v2 Behavior needs `execute` for any binding; a v1 Behavior needs command/event. */
  protected readonly requiredEntryPoints = computed<string[]>(() => {
    const bound = this.commands().length > 0 || this.schedules().length > 0;
    if (this.methodModel().apiVersion >= 2) {
      return bound ? ['execute'] : [];
    }
    const required: string[] = [];
    if (this.commands().length > 0) {
      required.push('command');
    }
    if (this.schedules().length > 0) {
      required.push('event');
    }
    return required;
  });

  /** Short label for the contract-version badge (ADR-0001). */
  protected readonly contractLabel = computed(() =>
    this.methodModel().apiVersion >= 2 ? 'v2 · execute(ctx)' : 'Legacy v1 · command/event');

  /** Required entry points the current source fails to define (advisory). */
  protected readonly missingEntries = computed(() =>
    missingEntryPoints(this.methodModel().src, this.requiredEntryPoints()));

  ngOnInit() {
    this.contractService.load();
    this.watchRoute();
  }

  /** The last server-authoritative verdict (A4.4a), or null when none has been requested for the current
   *  source. Distinct from the always-on advisory client diagnostics: this is the exact answer. */
  protected readonly serverValidation = signal<BehaviorValidation | null>(null);

  protected setSrc(value: string): void {
    this.methodModel.update(m => ({...m, src: value}));
    // The prior server verdict was for the old source; drop it so a stale "valid" can't mislead.
    this.serverValidation.set(null);
  }

  /** Ask the server to validate the current source (the authoritative gate, run on demand). */
  protected validateSource(): void {
    const model = this.methodModel();
    this.restService.validate(model.name || null, model.src ?? '').subscribe({
      next: (verdict) => this.serverValidation.set(verdict)
    });
  }

  override setForm(): void {
    const method = this.item();
    this.methodModel.set({
      name: method.name ?? "",
      src: method.src ?? "",
      owner: method.owner ?? "",
      apiVersion: method.apiVersion ?? 1
    });
    // A fresh record (or a revert) invalidates any verdict shown for the previous source.
    this.serverValidation.set(null);
  }

  override makeItem(): Method {
    return new Method();
  }

  /** New Behaviors default to v2 with an execute(ctx) scaffold (ADR-0001 v2.1). */
  protected override newRecord(): void {
    super.newRecord();
    this.methodModel.update(m => ({...m, apiVersion: 2, src: V2_SCAFFOLD}));
    this.serverValidation.set(null);
  }

  /** Create-mode contract-version choice. Swaps the scaffold when the source is still pristine (empty or
   *  the other version's scaffold), so switching versions before typing gives the right starting point;
   *  never clobbers source the deputy has edited. `apiVersion` is immutable once created (ADR §4). */
  protected setApiVersionChoice(version: number): void {
    const current = this.methodModel().src ?? '';
    const pristine = current.trim() === '' || current === V2_SCAFFOLD || current === V1_SCAFFOLD;
    this.methodModel.update(m => ({
      ...m,
      apiVersion: version,
      src: pristine ? (version >= 2 ? V2_SCAFFOLD : V1_SCAFFOLD) : m.src
    }));
    this.serverValidation.set(null);
  }

  override getForm(): Method {
    const method = this.item();
    const formModel = this.methodModel();
    method.name = formModel.name;
    method.src = formModel.src;
    method.owner = formModel.owner == "" ? null : formModel.owner;
    method.apiVersion = formModel.apiVersion;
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
    this.restService.getCommands(id).subscribe({
      next: (data) => {
        if (data !== undefined) {
          this.commands.set(data);
        }
      }
    });
    // Schedules that fire this Behavior — client-filter the (cached) events list by method name.
    this.eventsRestService.getAll().subscribe({
      next: (events) => {
        if (events !== undefined) {
          this.schedules.set(events.filter(e => e.methodname === id));
        }
      }
    });
    this.restService.getHistory(id).subscribe({
      next: (revisions) => {
        if (revisions !== undefined) {
          this.history.set(revisions);
        }
      }
    });
    this.historyItem.set(null);
    this.diffOld.set('');
    this.diffNew.set('');
    this.clearTestOutput();
    return false;
  }

  protected readonly rowSelection = rowSelection;
}
