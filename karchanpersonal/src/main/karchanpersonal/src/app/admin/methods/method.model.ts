import { AdminObject } from '../admin/admin-object.model';

export class Method implements AdminObject<string> {
    name: string | null = null;
    src: string | null = null;
    creation: string | null = null;
    owner: string | null = null;
    version: number | null = null;
    modified: string | null = null;
    editor: string | null = null;
    // ADR-0001 — Behavior contract version (1 = command/event, 2 = execute(ctx)). Set at create; the UI
    // control and badge land in v2.1.
    apiVersion: number = 1;
    // A4.3 — runtime health (read-only).
    quarantined: boolean = false;
    failureCount: number = 0;
    lastFailure: string | null = null;
    lastError: string | null = null;

    constructor(object?: any) {
        if (object === undefined) {
            return;
        }
        this.name = object.name;
        this.src = object.src;
        this.creation = object.creation;
        this.owner = object.owner;
        this.version = object.version;
        this.modified = object.modified;
        this.editor = object.editor;
        this.apiVersion = object.apiVersion ?? 1;
        this.quarantined = object.quarantined ?? false;
        this.failureCount = object.failureCount ?? 0;
        this.lastFailure = object.lastFailure ?? null;
        this.lastError = object.lastError ?? null;
    }

    getIdentifier(): string | null {
        return this.name;
    }

    setIdentifier(name: string): void {
        this.name = name;
    }

    getType(): string {
        return 'Method';
    }
}
