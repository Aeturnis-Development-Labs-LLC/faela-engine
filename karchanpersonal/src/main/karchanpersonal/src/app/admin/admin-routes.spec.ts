import { describe, it, expect } from 'vitest';
import { ADMIN_ROUTE } from './admin-routes';

describe('admin entity routes', () => {
  it('every ADMIN_ROUTE points under /admin/', () => {
    for (const [key, value] of Object.entries(ADMIN_ROUTE)) {
      expect(value, key).toMatch(/^\/admin\/[a-z]+$/);
    }
  });

  // The complementary guard — that grids reference ADMIN_ROUTE.* and never a bare
  // "/rooms"-style prefix (the M8 residue that dead-ends deputies) — is a repo grep in
  // CI (see .github/workflows/ci.yml "admin route residue"), since a browser-bundled
  // vitest spec cannot scan the source tree.
});
