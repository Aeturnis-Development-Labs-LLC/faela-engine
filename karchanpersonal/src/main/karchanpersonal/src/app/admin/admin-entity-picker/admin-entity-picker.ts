import { Component, computed, input, output } from '@angular/core';
import { RouterLink } from '@angular/router';

export interface EntityOption {
  id: number;
  label: string;
}

let pickerSeq = 0;

/**
 * A relation field that references another admin entity by id. Replaces a bare numeric input
 * for a foreign key (admin UX brief §14): the deputy can type an id or a name (a native
 * <datalist> supplies id+name typeahead), the id stays visible, the resolved name is shown for
 * confirmation, and an Open link jumps to the related record.
 *
 * Deliberately a *controlled* component — one-way `[value]`, `(valueChange)` back out — rather
 * than an @angular/forms/signals control. The parent owns the value in its model signal, so this
 * avoids coupling the picker to signal-forms Field objects (a binding subtlety that has bitten the
 * Rooms exits) and keeps it reusable by any screen regardless of how that screen manages its form.
 */
@Component({
  selector: 'app-admin-entity-picker',
  imports: [RouterLink],
  templateUrl: './admin-entity-picker.html',
  styleUrl: './admin-entity-picker.css',
})
export class AdminEntityPicker {
  label = input<string>('');
  options = input<EntityOption[]>([]);
  value = input<number | null>(null);
  placeholder = input<string>('Type an id or name…');
  /** Base admin route for the Open link, e.g. ADMIN_ROUTE.rooms. Null hides the link. */
  openRoute = input<string | null>(null);

  valueChange = output<number | null>();

  /** Unique per instance so multiple pickers on one screen don't share a <datalist>. */
  protected readonly listId = `entity-picker-${pickerSeq++}`;

  protected readonly resolved = computed(() => {
    const v = this.value();
    if (v === null) {
      return null;
    }
    return this.options().find(o => o.id === v)?.label ?? null;
  });

  protected onInput(event: Event): void {
    const raw = (event.target as HTMLInputElement).value.trim();
    if (raw === '') {
      this.valueChange.emit(null);
      return;
    }
    // A datalist option's value is its id, so a picked option arrives as a clean integer; a
    // hand-typed "12 — Brass Key" still yields 12 from the leading digits.
    const match = raw.match(/\d+/);
    this.valueChange.emit(match ? Number(match[0]) : null);
  }
}
