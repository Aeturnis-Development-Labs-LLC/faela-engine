import { parse } from 'acorn';

/**
 * Client-side, advisory Behavior source checks (Contract #9: instant local feedback; the server is the
 * exact last word). Uses acorn to report syntax errors with line/column and to discover the top-level
 * entry functions a Behavior defines, so the editor can flag a missing *required* entry point (per the
 * Behavior's command/event bindings). Offsets are character positions for the CodeMirror lint gutter.
 */
export interface SourceDiagnostic {
  /** Character offset (inclusive) for the editor marker. */
  from: number;
  /** Character offset (exclusive). */
  to: number;
  line: number;
  column: number;
  message: string;
}

/** Syntax errors from a client-side parse. Empty for valid or empty source. */
export function syntaxDiagnostics(source: string): SourceDiagnostic[] {
  if (!source || source.trim() === '') {
    return [];
  }
  try {
    parse(source, { ecmaVersion: 'latest' });
    return [];
  } catch (e: unknown) {
    const err = e as { pos?: number; loc?: { line: number; column: number }; message?: string };
    const pos = typeof err.pos === 'number' ? err.pos : 0;
    return [{
      from: pos,
      to: Math.min(pos + 1, source.length),
      line: err.loc?.line ?? 1,
      column: (err.loc?.column ?? 0) + 1,
      // acorn appends "(line:col)"; drop it — the editor shows position itself.
      message: (err.message ?? 'Syntax error').replace(/\s*\(\d+:\d+\)\s*$/, ''),
    }];
  }
}

/** Names of the top-level `function foo() {}` declarations, or [] if the source doesn't parse. */
export function definedTopLevelFunctions(source: string): string[] {
  try {
    const ast = parse(source, { ecmaVersion: 'latest' }) as unknown as { body: Array<{ type: string; id?: { name: string } }> };
    return ast.body
      .filter(n => n.type === 'FunctionDeclaration' && !!n.id)
      .map(n => n.id!.name);
  } catch {
    return [];
  }
}

/** Required entry-point functions the source fails to define (only meaningful when it parses). */
export function missingEntryPoints(source: string, required: string[]): string[] {
  if (!required || required.length === 0) {
    return [];
  }
  const defined = new Set(definedTopLevelFunctions(source));
  return required.filter(r => !defined.has(r));
}
