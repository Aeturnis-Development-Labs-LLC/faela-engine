/**
 * Canonical routes for admin entities.
 *
 * Since the M8 merge the deputy/admin area lives under `/admin/*`; the pre-merge
 * root routes (`/rooms`, `/commands`, ...) no longer exist. Every deputy grid or
 * relation link that points at another admin entity MUST use one of these values,
 * never a bare root prefix — a bare prefix routes nowhere and dumps the deputy out
 * of the admin area. Centralising it here means the base path is defined once;
 * admin-routes.spec.ts checks these values, and a CI grep ("admin route residue")
 * forbids raw `prefix:` string literals in the admin tree.
 */
export const ADMIN_BASE = '/admin';

export const ADMIN_ROUTE = {
  areas: `${ADMIN_BASE}/areas`,
  attributes: `${ADMIN_BASE}/attributes`,
  characters: `${ADMIN_BASE}/characters`,
  commands: `${ADMIN_BASE}/commands`,
  events: `${ADMIN_BASE}/events`,
  guilds: `${ADMIN_BASE}/guilds`,
  items: `${ADMIN_BASE}/items`,
  methods: `${ADMIN_BASE}/methods`,
  rooms: `${ADMIN_BASE}/rooms`,
} as const;

export type AdminEntity = keyof typeof ADMIN_ROUTE;
