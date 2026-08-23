import {AdminObject} from './admin-object.model';
import {AdminRestService} from './admin-rest.service';
import {ToastService} from '../../toast.service';
import {ColDef, GridApi, GridReadyEvent, SelectionChangedEvent} from 'ag-grid-community';
import {inject, signal} from '@angular/core';
import {Logger} from '../../consolelog.service';
import {ThemeService} from '../../theme.service';
import {balhamThemeFor} from '../aggrid.utils';

/**
 * The idea here is to contain common functionality in this class,
 * which can be used in all administration pages, by extending
 * this class.
 */
export abstract class AdminComponent<T extends AdminObject<U>, U> {

  protected gridApi!: GridApi;

  item = signal<T>(this.makeItem());

  rowData: T[] = [];

  protected readonly themeService = inject(ThemeService);

  /** ag-grid theme that follows the app's dark/light mode (#313). Reactive via the signal read. */
  protected get themeBalham() {
    return balhamThemeFor(this.themeService.isDarkThemeActive());
  }

  /** Dark-mode flag for theming non-ag-grid admin widgets (e.g. the ngx-diff view). */
  protected get isDark(): boolean {
    return this.themeService.isDarkThemeActive();
  }

  // abstract ngOnInit(): void;

  onGridReady(params: GridReadyEvent): void {
    Logger.logEntering("onGridReady");
    this.gridApi = params.api;
    this.getItems();
  }

  abstract colDefs: ColDef[];

  abstract restService: AdminRestService<T, U>;

  abstract setForm(): void;

  abstract makeItem(): T;

  getItems(): void {
    this.restService.getAll()
      .subscribe({
        next: data => {
          this.rowData = data;
          // The app runs zoneless, so assigning `rowData` inside this async callback does not
          // trigger change detection and the [rowData] binding is never re-read — the grid stays
          // empty until some later user event (e.g. clicking Refresh) forces a CD pass. Push the
          // rows into the grid imperatively so they appear as soon as the request resolves.
          this.gridApi.setGridOption('rowData', data);
        }
      });
  }

  abstract toastService: ToastService;

  abstract onSelectionChanged(event: SelectionChangedEvent): void;

  /**
   * Reflect an in-memory `rowData` change into the browser list after a create/delete/update.
   * The app runs zoneless, so reassigning `this.rowData` does not re-read the `[rowData]` binding —
   * the grid keeps showing the pre-mutation list until some later event forces change detection (which
   * is why the row lingered until the user hit Refresh). Push it imperatively, and drop the rest cache
   * so a later navigation refetches instead of serving the now-stale list.
   */
  protected syncRows(): void {
    if (this.gridApi) {
      this.gridApi.setGridOption('rowData', this.rowData);
    }
    this.restService.clearCache();
  }

  public cancel(event: Event): void {
    event.preventDefault();
    this.setForm();
  }

  public isSelected() {
    return this.item !== undefined && this.item !== null;
  }

  public isActive(item: T) {
    if (item === undefined) {
      return '';
    }
    if (!this.isSelected()) {
      return '';
    }
    return (this.item().getIdentifier() === item?.getIdentifier()) ? 'table-active' : '';
  }

  refresh() {
    this.restService.clearCache();
    this.getItems();
  }

  public deleteItem(): void {
    if (this.item === null) {
      return;
    }
    // A0 correctness: deleting a MUD object is an irreversible server-side write, and
    // the Delete control is (until the A1 shell lands) visually indistinguishable from
    // Cancel. Guard the destructive call with an explicit confirmation naming what will
    // be removed, so a mis-click on the wrong button cannot silently drop world data.
    const target = this.item().getType() + " " + this.item().getIdentifier();
    if (!this.confirmDelete(target)) {
      return;
    }
    Logger.log("delete item " + this.item().getIdentifier());
    this.restService.delete(this.item()).subscribe({
        next: (result: any) => { // on success
          this.rowData = this.rowData
            .filter((bl) => bl === undefined ||
              bl.getIdentifier() !== this.item().getIdentifier());
          this.rowData = [...this.rowData];
          this.syncRows();
          this.toastService.showMessage(this.item().getType() + " " + this.item().getIdentifier() + " successfully deleted.", "Deleted...");
          this.afterDelete();
        },
        error: (err: any) => { // error
          // console.log('error', err);
        },
        complete: () => { // on completion
        }
      }
    );

  }

  /**
   * Confirmation seam for the destructive delete. A blocking `confirm()` is deliberate
   * for A0: it is universal, needs no per-screen markup, and cannot be dismissed by an
   * accidental focus change the way an inline two-step button could. The A1 workspace
   * shell replaces this with a themed danger dialog by overriding this one method — the
   * call site in `deleteItem()` does not change.
   */
  protected confirmDelete(target: string): boolean {
    return window.confirm("Delete " + target + "? This cannot be undone.");
  }

  /**
   * Lifecycle seam invoked after a successful delete. Default is a no-op so existing
   * screens are unaffected; a workspace screen (Rooms) overrides it to return the editor
   * to its neutral "no record selected" state instead of leaving the just-deleted record
   * dressed in the form. Kept minimal on purpose — this is the explicit-state hook the
   * admin UX brief asks for, not a general component framework.
   */
  protected afterDelete(): void {}

  abstract getForm(): T;

  abstract setItemById(id: U | undefined | null): boolean;

  public createItem(event: Event): void {
    event.preventDefault();
    const itemFromForm = this.getForm();
    this.restService.create(itemFromForm).subscribe(
      (result: U) => { // on success
        // Number-keyed entities' create returns the assigned id; name-keyed entities' create returns
        // no body (result null/empty), so fall back to the identifier already on the form (the typed
        // name) rather than clobbering it to null — which showed as "Method null successfully created".
        const effectiveId = (result !== null && result !== undefined && (result as unknown) !== '')
          ? result : itemFromForm.getIdentifier();
        if (effectiveId !== null && effectiveId !== undefined) {
          itemFromForm.setIdentifier(effectiveId);
        }
        this.rowData.push(itemFromForm);
        this.rowData = [...this.rowData];
        this.syncRows();
        this.setItemById(effectiveId);
        this.toastService.showMessage(itemFromForm.getType() + " " + itemFromForm.getIdentifier() + " successfully created.",
          "Created...");
      },
      (err: any) => { // error
        // console.log('error', err);
      },
      () => { // on completion
      }
    );
    return;
  }

  public updateItem(event: Event): void {
    event.preventDefault();
    const itemFromForm = this.getForm();
    const index = this.rowData.findIndex(rm => rm !== null && rm.getIdentifier() === itemFromForm.getIdentifier());
    this.restService.update(itemFromForm).subscribe(
      (result: any) => { // on success
        this.rowData[index] = itemFromForm;
        this.rowData = [...this.rowData];
        this.syncRows();
        this.toastService.showMessage(itemFromForm.getType() + " " + itemFromForm.getIdentifier() + " successfully updated.",
          "Updated...");
      },
      (err: any) => { // error
        // console.log('error', err);
      },
      () => { // on completion
      }
    );
  }

}
