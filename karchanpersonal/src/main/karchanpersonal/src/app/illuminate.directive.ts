import { Directive, ElementRef, OnDestroy, OnInit, inject } from '@angular/core';

/**
 * Illuminated initial for room prose (M10). Swaps the first letter of the host's
 * text for the procedural SVG initial (from assets/brand/initials-sprite.svg) — the
 * same treatment as the website drop-caps. Progressive enhancement over the CSS
 * ::first-letter drop-cap in play.css; works by DOM manipulation (not innerHTML), so
 * it never trips Angular's sanitizer, and re-runs when the room body changes.
 */
@Directive({
  selector: '[appIlluminate]',
})
export class IlluminateDirective implements OnInit, OnDestroy {
  private readonly host = inject(ElementRef).nativeElement as HTMLElement;
  private observer?: MutationObserver;

  // One shared, lazily-fetched sprite injection for the whole app.
  private static spritePromise: Promise<boolean> | null = null;
  private static ensureSprite(): Promise<boolean> {
    if (IlluminateDirective.spritePromise) {
      return IlluminateDirective.spritePromise;
    }
    IlluminateDirective.spritePromise = fetch('assets/brand/initials-sprite.svg')
      .then(r => r.text())
      .then(svg => {
        const holder = document.createElement('div');
        holder.setAttribute('aria-hidden', 'true');
        holder.style.display = 'none';
        holder.innerHTML = svg;
        document.body.insertBefore(holder, document.body.firstChild);
        return true;
      })
      .catch(() => false);
    return IlluminateDirective.spritePromise;
  }

  ngOnInit(): void {
    IlluminateDirective.ensureSprite().then(ok => {
      if (!ok) {
        return;
      }
      this.illuminate();
      // Room prose is re-rendered (via [innerHTML]) on every command; re-illuminate.
      this.observer = new MutationObserver(() => this.illuminate());
      this.observer.observe(this.host, { childList: true, subtree: true });
    });
  }

  ngOnDestroy(): void {
    this.observer?.disconnect();
  }

  private illuminate(): void {
    if (this.host.querySelector('.faela-initial-cap')) {
      return; // already illuminated for this content
    }
    const node = this.firstTextNode(this.host);
    if (!node || !node.nodeValue) {
      return;
    }
    const match = node.nodeValue.match(/[A-Za-z]/);
    if (!match) {
      return;
    }
    const ch = match[0].toUpperCase();
    const idx = node.nodeValue.indexOf(match[0]);
    node.nodeValue = node.nodeValue.slice(0, idx) + node.nodeValue.slice(idx + 1);
    const svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
    svg.setAttribute('class', 'faela-initial-cap');
    svg.setAttribute('viewBox', '0 0 100 100');
    svg.setAttribute('aria-hidden', 'true');
    const use = document.createElementNS('http://www.w3.org/2000/svg', 'use');
    use.setAttribute('href', '#init-' + ch);
    svg.appendChild(use);
    node.parentNode?.insertBefore(svg, node);
    this.host.classList.add('is-illuminated');
  }

  private firstTextNode(el: Node): Text | null {
    for (const c of Array.from(el.childNodes)) {
      if (c.nodeType === Node.TEXT_NODE && c.nodeValue && c.nodeValue.trim() !== '') {
        return c as Text;
      }
      if (c.nodeType === Node.ELEMENT_NODE) {
        const r = this.firstTextNode(c);
        if (r) {
          return r;
        }
      }
    }
    return null;
  }
}
