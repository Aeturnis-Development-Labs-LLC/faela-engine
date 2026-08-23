import { DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router } from '@angular/router';
import { SelectionChangedEvent } from 'ag-grid-community';
import { AdminComponent } from './admin.component';
import { AdminObject } from './admin-object.model';

export type WorkspaceMode = 'browse' | 'edit' | 'create';

/**
 * Shared behaviour for the deputy "workspace" screens (Rooms, Items, and the World entities to
 * follow). Extends the CRUD base with the state machine that was proven on the first two vertical
 * slices and is identical across them, so a new workspace screen only has to supply its
 * entity-specific form mapping and relation loads:
 *
 *  - an explicit {@link mode} (browse / edit / create) instead of every button showing at once (§9);
 *  - a {@link tab} for contextual organisation;
 *  - URL-owned selection: {@link watchRoute} makes `/admin/<entity>/:id` the single source of which
 *    record is loaded (a `paramMap` subscription, so `/5 -> /6` reloads), plus a `?new` entry point;
 *  - {@link open}/{@link onSelectionChanged} that route through the URL (shareable, back-button-able)
 *    with a same-id direct-load guard;
 *  - {@link cancel} and {@link afterDelete} that move the editor between states correctly.
 *
 * Works for both numeric-id entities (Rooms, Items) and string-keyed ones (Areas keyed by name):
 * each subclass declares how to turn a raw URL segment into its id type via {@link idFromParam}.
 */
export abstract class WorkspaceComponent<T extends AdminObject<U>, U> extends AdminComponent<T, U> {
  protected readonly route = inject(ActivatedRoute);
  protected readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);

  readonly mode = signal<WorkspaceMode>('browse');
  readonly tab = signal<string>('overview');

  /** Base admin route for this entity, e.g. `ADMIN_ROUTE.rooms`. */
  protected abstract readonly entityRoute: string;

  /** Convert a raw `:id` URL segment to this entity's id type. Return null to ignore the segment
   *  (e.g. a non-numeric id for a numeric entity). Numeric entities parse; string-keyed entities
   *  pass the segment through. */
  protected abstract idFromParam(raw: string): U | null;

  /**
   * Wire URL-owned selection. Call once from the subclass `ngOnInit`. Subscribes (not a one-shot
   * snapshot) because `<entity>/:id` is reused across `/5 -> /6` navigations — the component is not
   * recreated, so only a live subscription sees the id change.
   */
  protected watchRoute(): void {
    this.route.paramMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe(params => {
      const raw = params.get('id');
      if (raw === null) {
        return;
      }
      const id = this.idFromParam(raw);
      if (id === null) {
        return;
      }
      this.setItemById(id);
    });
    // The /admin home's "+ New <entity>" quick action lands here as ?new=1 with no id.
    this.route.queryParamMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe(params => {
      if (params.get('new') !== null && this.route.snapshot.paramMap.get('id') === null) {
        this.newRecord();
      }
    });
  }

  /**
   * Load a record by routing to its URL, so the selection is shareable and the back button works.
   * If the target is already the record in the URL, load directly — `router.navigate` to the same
   * URL is a no-op and the `paramMap` loader would never fire.
   */
  protected open(id: U | null | undefined): void {
    if (id === undefined || id === null) {
      return;
    }
    const current = this.route.snapshot.paramMap.get('id');
    if (current !== null && current === String(id)) {
      this.setItemById(id);
      return;
    }
    this.router.navigate([this.entityRoute, id]);
  }

  override onSelectionChanged = (event: SelectionChangedEvent) => {
    const rows = event.api.getSelectedRows();
    if (!rows || rows.length === 0) {
      return;
    }
    // Grid rows are entity instances (each REST getAll maps to `new Entity(...)`), so the id comes
    // straight off the row regardless of whether it is a number or a name.
    this.open((rows[0] as AdminObject<U>).getIdentifier());
  };

  /** Enter create mode with a blank record. Does not touch the URL — an unsaved draft is transient
   *  authoring state, not a shareable selection. */
  protected newRecord(): void {
    this.item.set(this.makeItem());
    this.setForm();
    this.tab.set('overview');
    this.mode.set('create');
  }

  /** Cancel discards a create draft (back to browse) or reverts an edit to the loaded record. */
  override cancel(event: Event): void {
    event.preventDefault();
    if (this.mode() === 'create') {
      this.mode.set('browse');
      return;
    }
    this.setForm();
  }

  /** After a delete the loaded record no longer exists — return to the neutral state and clear the
   *  dead id from the URL so a reload does not try to load it. */
  protected override afterDelete(): void {
    this.mode.set('browse');
    if (this.route.snapshot.paramMap.get('id') !== null) {
      this.router.navigate([this.entityRoute]);
    }
  }
}
