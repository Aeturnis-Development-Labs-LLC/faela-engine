
// Base path of the game backend's REST API. It is the game war's context root
// (karchangame/src/main/webapp/WEB-INF/payara-web.xml <context-root>) followed
// by the JAX-RS @ApplicationPath (mmud/MudApplication.java). Changing the
// backend context root or base path is a single edit here, not a 16-site hunt.
const API = '/faela-game/resources';

export const urls = {
  PRIVATE_URL: `${API}/private/[player]`,
  CHARACTERSHEET_URL: `${API}/private/[player]/charactersheet`,
  MAIL_URL: `${API}/private/[player]/mail`,
  SENTMAIL_URL: `${API}/private/[player]/sentmail`,
  HASNEWMAIL_URL: `${API}/private/[player]/newmail`,
  FAMILY_URL: `${API}/private/[player]/charactersheet/familyvalues/`,
  GUILD_URL: `${API}/private/[player]/guild`,
  GUILDHOPEFULS_URL: `${API}/private/[player]/guild/hopefuls`,
  GUILDRANKS_URL: `${API}/private/[player]/guild/ranks`,
  GUILDMEMBERS_URL: `${API}/private/[player]/guild/members`,
  WIKIPAGES_URL: `${API}/wikipages`,
  // Served by the website war (karchan / WikipagePreviewServlet), NOT the game
  // war, so it deliberately does not use API. Do not fold it into the base.
  WIKIPAGES_PREVIEW_URL: '/wiki/preview',
  PICTURES_URL: `${API}/private/[player]/pictures`,
  GAME_URL: `${API}/game/[player]/`,
  WHO_URL: `${API}/public/who`,

  // Administration endpoints — used only by the lazy, deputy-gated admin area
  // (merged in from the former karchanadmin app in M8). Same API base.
  ADMINISTRATORS_URL: `${API}/administration/administrators`,
  BOARDS_URL: `${API}/administration/boards`,
  BLOGS_URL: `${API}/administration/blogs`,
  TEMPLATES_URL: `${API}/administration/templates`,
  SYSTEMLOG_URL: `${API}/administration/systemlog`,
  ROOMS_URL: `${API}/administration/rooms`,
  METHODS_URL: `${API}/administration/methods`,
  COMMANDS_URL: `${API}/administration/commands`,
  AREAS_URL: `${API}/administration/areas`,
  ITEMDEFINITIONS_URL: `${API}/administration/itemdefinitions`,
  ITEMS_URL: `${API}/administration/items`,
  BAN_URL: `${API}/administration/ban`,
  MANPAGES_URL: `${API}/administration/manpages`,
  EVENTS_URL: `${API}/administration/events`,
  WORLDATTRIBUTES_URL: `${API}/administration/worldattributes`,
  CHARACTERS_URL: `${API}/administration/characters`,
  ATTRIBUTES_URL: `${API}/administration/attributes`,
  GUILDS_URL: `${API}/administration/guilds`,
  EMOTIONS_URL: `${API}/administration/emotions`,
  ADVERBS_URL: `${API}/administration/adverbs`,
};
