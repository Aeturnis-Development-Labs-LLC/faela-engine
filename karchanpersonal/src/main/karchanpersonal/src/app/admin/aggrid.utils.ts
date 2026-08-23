import {RowSelectionOptions, themeBalham, colorSchemeDark} from 'ag-grid-community';

export var rowSelection: RowSelectionOptions = {
  mode: "singleRow",
  checkboxes: false,
  enableClickSelection: true,
};

// Faela "Wayfarer's Codex" grid params. The values mirror the tokens in
// faela-theme.css (the Theming API takes literal colours, not CSS vars, and the
// active theme is already chosen by mode below — so no var() indirection).
const faelaLightParams = {
  backgroundColor: '#F2EBDD',        // paper
  foregroundColor: '#292824',        // ink
  chromeBackgroundColor: '#E7DECB',  // surface (toolbars, menus)
  headerBackgroundColor: '#DED3BF',  // panel
  oddRowBackgroundColor: '#EAE1CE',  // faint stripe
  borderColor: '#C8B78A',            // rule
  accentColor: '#35483A',            // forest (selection, focus, checkboxes)
  headerFontWeight: 600 as const,
  fontFamily:
    'system-ui, -apple-system, "Segoe UI", Roboto, Helvetica, Arial, sans-serif',
};

const faelaDarkParams = {
  backgroundColor: '#17140F',        // paper (dark)
  foregroundColor: '#E7DCC4',        // ink (dark)
  chromeBackgroundColor: '#211C15',  // surface (dark)
  headerBackgroundColor: '#2A241B',  // panel (dark)
  oddRowBackgroundColor: '#1D1913',
  borderColor: '#463D2D',            // rule (dark)
  accentColor: '#8FAA83',            // moss
  headerFontWeight: 600 as const,
  fontFamily:
    'system-ui, -apple-system, "Segoe UI", Roboto, Helvetica, Arial, sans-serif',
};

// Two stable theme instances, so ag-grid only re-themes when the mode actually flips
// (calling withParams() on every change-detection pass would hand ag-grid a new object each time).
const faelaLight = themeBalham.withParams(faelaLightParams);
const faelaDark = themeBalham.withPart(colorSchemeDark).withParams(faelaDarkParams);

/**
 * The ag-grid theme (Balham tinted to the Faela "Wayfarer's Codex" palette),
 * matching the app's light/dark mode.
 *
 * ag-grid themes are independent of the Bootstrap/Faela stylesheet driven by
 * data-bs-theme, so grids must be themed explicitly or they stay light while the
 * rest of the page goes dark (issue #313).
 */
export function balhamThemeFor(dark: boolean) {
  return dark ? faelaDark : faelaLight;
}
