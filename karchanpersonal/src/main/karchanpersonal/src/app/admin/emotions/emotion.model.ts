import { AdminObject } from '../admin/admin-object.model';

/** An emote gesture in the world vocabulary (ADR-0003 Phase 1). `name` is the typed verb (the key);
 *  firstPersonPhrase/thirdPersonPhrase are the rendered language ("drop a curtsey" / "drops a curtsey"). */
export class Emotion implements AdminObject<string> {
  name: string | null;
  firstPersonPhrase: string | null;
  thirdPersonPhrase: string | null;
  targeted: boolean;

  constructor(object?: any) {
    if (object === undefined) {
      this.name = null;
      this.firstPersonPhrase = null;
      this.thirdPersonPhrase = null;
      this.targeted = false;
      return;
    }
    this.name = object.name;
    this.firstPersonPhrase = object.firstPersonPhrase;
    this.thirdPersonPhrase = object.thirdPersonPhrase;
    // The list projection returns a JSON boolean; be tolerant of 0/1 too.
    this.targeted = object.targeted === true || object.targeted === 1;
  }

  getIdentifier(): string | null {
    return this.name;
  }

  setIdentifier(name: string): void {
    this.name = name;
  }

  getType(): string {
    return 'Emotion';
  }
}
