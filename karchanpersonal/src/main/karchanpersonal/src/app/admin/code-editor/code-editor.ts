import { Component, ElementRef, OnDestroy, afterNextRender, effect, input, output, viewChild } from '@angular/core';
import { EditorState } from '@codemirror/state';
import { EditorView, highlightActiveLine, highlightActiveLineGutter, keymap, lineNumbers } from '@codemirror/view';
import { defaultKeymap, history, historyKeymap, indentWithTab } from '@codemirror/commands';
import { javascript } from '@codemirror/lang-javascript';
import { bracketMatching, defaultHighlightStyle, indentOnInput, syntaxHighlighting } from '@codemirror/language';
import { Diagnostic, forceLinting, linter, lintGutter } from '@codemirror/lint';
import { SourceDiagnostic } from '../behavior-validation';

/**
 * A CodeMirror 6 source editor for Behavior JavaScript. Deliberately a **controlled component**
 * (one-way `[value]`, `(valueChange)` out) — like {@link AdminEntityPicker}, it never receives a
 * signal-forms `Field`, so the parent owns the value in its model signal and `getForm()` reads it
 * unchanged. Diagnostics from the client validator are rendered as lint-gutter markers.
 *
 * Zoneless-safe: external value changes are pushed into the view imperatively (a dispatched
 * transaction), and the view is created in `afterNextRender` once the host element exists. The theme
 * is transparent so the editor inherits the page's light/dark colours.
 */
@Component({
  selector: 'app-code-editor',
  template: `<div #host class="code-editor__host"></div>`,
  styleUrl: './code-editor.css',
})
export class CodeEditor implements OnDestroy {
  readonly value = input<string>('');
  readonly diagnostics = input<SourceDiagnostic[]>([]);

  readonly valueChange = output<string>();

  private readonly host = viewChild.required<ElementRef<HTMLDivElement>>('host');
  private view?: EditorView;
  /** Latest diagnostics, read by the linter source (kept off the signal to avoid re-creating it). */
  private currentDiagnostics: SourceDiagnostic[] = [];

  constructor() {
    afterNextRender(() => this.createView());

    // Reflect an external value change (e.g. loading a different Behavior) into the editor. The
    // `!==` guard means a user edit — which flows out via valueChange and back into value() — does
    // not re-dispatch and fight the cursor.
    effect(() => {
      const next = this.value();
      const view = this.view;
      if (view && next !== view.state.doc.toString()) {
        view.dispatch({ changes: { from: 0, to: view.state.doc.length, insert: next } });
      }
    });

    // Refresh the lint gutter whenever diagnostics change (async results drive a signal — zoneless).
    effect(() => {
      this.currentDiagnostics = this.diagnostics();
      if (this.view) {
        forceLinting(this.view);
      }
    });
  }

  private createView(): void {
    const updateListener = EditorView.updateListener.of(update => {
      if (update.docChanged) {
        this.valueChange.emit(update.state.doc.toString());
      }
    });
    const lintSource = linter(() => this.currentDiagnostics.map<Diagnostic>(d => ({
      from: d.from,
      to: d.to,
      severity: 'error',
      message: d.message,
    })));
    const theme = EditorView.theme({
      '&': { backgroundColor: 'transparent', color: 'inherit', fontSize: '0.85rem' },
      '.cm-content': { fontFamily: 'var(--bs-font-monospace, ui-monospace, SFMono-Regular, Menlo, Consolas, monospace)' },
      '.cm-gutters': { backgroundColor: 'transparent', color: 'var(--bs-secondary-color)', border: 'none' },
      '&.cm-focused': { outline: 'none' },
    });

    this.view = new EditorView({
      parent: this.host().nativeElement,
      state: EditorState.create({
        doc: this.value(),
        extensions: [
          lineNumbers(),
          highlightActiveLine(),
          highlightActiveLineGutter(),
          history(),
          bracketMatching(),
          indentOnInput(),
          syntaxHighlighting(defaultHighlightStyle),
          javascript(),
          lintGutter(),
          lintSource,
          EditorView.lineWrapping,
          keymap.of([...defaultKeymap, ...historyKeymap, indentWithTab]),
          updateListener,
          theme,
        ],
      }),
    });
  }

  ngOnDestroy(): void {
    this.view?.destroy();
  }
}
