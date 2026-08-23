import { ADMIN_ROUTE } from '../admin-routes';

export interface AdminNavLink {
  label: string;
  route: string;
  /** Underlying entity name, shown as a subtitle where the label uses product language
   *  (e.g. "Behaviors" for the Methods table). */
  aka?: string;
}

export interface AdminNavGroup {
  title: string;
  links: AdminNavLink[];
}

/**
 * Single source of truth for the deputy admin information architecture — the surface grouped by
 * what a deputy is doing (UX brief §5) rather than as a flat list of storage tables. Both the
 * `/admin` home dashboard and the workspace shell's sidebar render from this, so the two always
 * agree. Product language (Behaviors, Scheduled Events, World State) sits over the unchanged
 * underlying routes; entity routes come from ADMIN_ROUTE, the rest are literal `/admin/*` paths.
 */
export const ADMIN_NAV: AdminNavGroup[] = [
  {
    title: 'World',
    links: [
      { label: 'Rooms', route: ADMIN_ROUTE.rooms },
      { label: 'Areas', route: ADMIN_ROUTE.areas },
      { label: 'Items', route: ADMIN_ROUTE.items },
      { label: 'Characters', route: ADMIN_ROUTE.characters },
      { label: 'Guilds', route: ADMIN_ROUTE.guilds },
    ],
  },
  {
    title: 'Behavior',
    links: [
      { label: 'Behaviors', route: ADMIN_ROUTE.methods, aka: 'Methods' },
      { label: 'Commands', route: ADMIN_ROUTE.commands },
      { label: 'Scheduled Events', route: ADMIN_ROUTE.events, aka: 'Events' },
      { label: 'Attributes', route: ADMIN_ROUTE.attributes },
      { label: 'World State', route: '/admin/worldattributes', aka: 'Worldattributes' },
    ],
  },
  {
    title: 'Content',
    links: [
      { label: 'Templates', route: '/admin/templates' },
      { label: 'Manpages', route: '/admin/manpages' },
      { label: 'Boards', route: '/admin/boards' },
      { label: 'Blogs', route: '/admin/blogs' },
    ],
  },
  {
    title: 'Vocabulary',
    links: [
      { label: 'Emotions', route: '/admin/emotions' },
      { label: 'Adverbs', route: '/admin/adverbs' },
    ],
  },
  {
    title: 'Operations',
    links: [
      { label: 'System Log', route: '/admin/systemlog' },
    ],
  },
  {
    title: 'Moderation',
    links: [
      { label: 'Banishment', route: '/admin/ban' },
    ],
  },
];
