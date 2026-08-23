import { Injectable, computed, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { urls } from '../urls';
import { environment } from '../../environments/environment';

/**
 * The scripting engine's contract, fetched from the server (`GET .../methods/contract`). This is a
 * typed *view* of the server's single source of truth (mmud.scripting.ScriptContract) — the client
 * never hand-mirrors the engine's binding/entry-point vocabulary. Falls back to the known-good defaults
 * until the fetch resolves, so validation still works offline/first-paint.
 */
export interface BehaviorContract {
  apiVersion: number;
  bindings: string[];
  entryPoints: Record<string, unknown>;
}

const FALLBACK: BehaviorContract = {
  apiVersion: 1,
  bindings: ['persons', 'rooms', 'items', 'world'],
  entryPoints: { command: { args: ['person', 'command'] }, event: { variants: [[], ['person'], ['room']] } },
};

@Injectable({ providedIn: 'root' })
export class BehaviorContractService {
  private readonly http = inject(HttpClient);
  private readonly contract = signal<BehaviorContract>(FALLBACK);
  private loaded = false;

  /** Fetch the contract once (idempotent). Safe to call from every Behaviors screen init. */
  load(): void {
    if (this.loaded) {
      return;
    }
    this.loaded = true;
    this.http.get<BehaviorContract>(urls.METHODS_URL + '/contract' + environment.postfix).subscribe({
      next: c => { if (c && c.bindings && c.entryPoints) { this.contract.set(c); } },
      error: () => { /* keep the fallback; validation degrades gracefully */ },
    });
  }

  /** The entry-function names the engine recognises (e.g. command, event). */
  readonly entryFunctions = computed<string[]>(() => Object.keys(this.contract().entryPoints));

  /** The global bindings a running script may use (never at top level). */
  readonly bindings = computed<string[]>(() => this.contract().bindings);
}
