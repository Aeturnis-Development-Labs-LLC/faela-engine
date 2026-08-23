import { describe, it, expect, vi, beforeEach } from 'vitest';
import { TestBed } from '@angular/core/testing';
import { Router, UrlTree } from '@angular/router';
import { deputyGuard } from './deputy.guard';
import { PlayerService } from '../player.service';

/**
 * The one purposeful new spec for M8 (we did NOT resurrect the abandoned inherited corpus):
 * a deputy is allowed; a non-deputy is redirected to /settings via a UrlTree, never a bare false.
 */
describe('deputyGuard', () => {
  const tree = {} as UrlTree;
  let isDeputy: boolean;

  beforeEach(() => {
    isDeputy = false;
    TestBed.configureTestingModule({
      providers: [
        { provide: PlayerService, useValue: { isDeputy: () => isDeputy } },
        { provide: Router, useValue: { parseUrl: vi.fn().mockReturnValue(tree) } },
      ],
    });
  });

  const run = () =>
    TestBed.runInInjectionContext(() =>
      deputyGuard({} as any, [] as any),
    );

  it('allows a deputy', () => {
    isDeputy = true;
    expect(run()).toBe(true);
  });

  it('redirects a non-deputy to /settings (UrlTree, not false)', () => {
    isDeputy = false;
    const result = run();
    expect(result).toBe(tree);
    expect(TestBed.inject(Router).parseUrl).toHaveBeenCalledWith('/settings');
  });
});
