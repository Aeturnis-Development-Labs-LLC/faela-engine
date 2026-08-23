import { AdminObject } from '../admin/admin-object.model';

/** An adverb in the world vocabulary (ADR-0003 Phase 1) — just a name (the manner of a gesture). */
export class Adverb implements AdminObject<string> {
  name: string | null;

  constructor(object?: any) {
    if (object === undefined) {
      this.name = null;
      return;
    }
    this.name = object.name;
  }

  getIdentifier(): string | null {
    return this.name;
  }

  setIdentifier(name: string): void {
    this.name = name;
  }

  getType(): string {
    return 'Adverb';
  }
}
