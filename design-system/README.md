# Design system

Tokens and components extracted from the "Decodifica SDOCX" tool: a quiet, dense
utility look with IBM Plex type, cool grey-blue neutrals and one blue accent,
in light and dark themes.

Open `index.html` in a browser to see every token and component.

## Files

| File | What it holds |
| --- | --- |
| `tokens.css` | CSS custom properties: color (light and dark), type, spacing, radius, focus, shadow |
| `components.css` | `ds-` prefixed component classes built on the tokens |
| `index.html` | Living style guide and demo |

## Use

```html
<link rel="preconnect" href="https://fonts.googleapis.com">
<link href="https://fonts.googleapis.com/css2?family=IBM+Plex+Sans:wght@400;500;600&family=IBM+Plex+Mono:wght@400;500&display=swap" rel="stylesheet">
<link rel="stylesheet" href="design-system/tokens.css">
<link rel="stylesheet" href="design-system/components.css">

<body class="ds">
  <button class="ds-btn ds-btn--primary">Save</button>
</body>
```

The theme follows the OS. Set `data-theme="light"` or `data-theme="dark"` on
`<html>` to force one.

## Tokens

**Color**

| Token | Light | Dark | Use |
| --- | --- | --- | --- |
| `--color-paper` | `#f3f5f9` | `#12161d` | Page background |
| `--color-surface` | `#ffffff` | `#1a202a` | Bars, panels, cards |
| `--color-sheet` | `#e7ebf2` | `#0c1016` | Canvas behind documents |
| `--color-line` | `#d5dbe6` | `#2c3545` | Borders, dividers |
| `--color-ink` | `#18202e` | `#e8ecf3` | Primary text |
| `--color-muted` | `#5d6878` | `#9aa6b8` | Secondary text |
| `--color-accent` | `#1f4fd8` | `#7ea2ff` | Primary actions, selection, focus |
| `--color-accent-ink` | `#ffffff` | `#0c1220` | Text on accent |
| `--color-good` | `#1c7a4a` | `#5fcf95` | Success |
| `--color-warn` | `#a15c00` | `#f0b35a` | Warning |
| `--color-bad` | `#b3261e` | `#ff8a80` | Error |

**Type:** `--font-body` (IBM Plex Sans) for UI text, `--font-mono` (IBM Plex Mono)
for numbers, file names, meta and chips. Sizes `--text-xs` 11, `-sm` 12.5,
`-md` 13, `-base` 15, `-lg` 18, `-stat` 22. Line height 1.45. Weights 400, 500, 600.

**Spacing:** `--space-1` to `--space-7` = 4, 8, 10, 12, 16, 22, 26 px.

**Radius:** `--radius-sm` 4, `-md` 6, `-lg` 8, `-xl` 10, `-pill` 999.

## Components

| Class | Component |
| --- | --- |
| `ds-btn`, `ds-btn--primary` | Button |
| `ds-input`, `ds-option` | Text field, checkbox label |
| `ds-header`, `ds-header__title`, `ds-header__status` | App header |
| `ds-tabs`, `ds-tab` | Tabs (selected via `aria-selected="true"`) |
| `ds-bar`, `ds-bar__title`, `ds-bar__meta` | Section toolbar |
| `ds-list`, `ds-list__item` | Sidebar list (current via `aria-current="true"`) |
| `ds-chip` + `--accent` / `--good` / `--warn` / `--bad` | Status chip |
| `ds-tiles`, `ds-tile` | Stat tiles |
| `ds-table-wrap`, `ds-table`, `ds-num` | Data table |
| `ds-card` | Empty state / onboarding card |
| `ds-sheet`, `ds-page`, `ds-page__badge` | Document canvas and page |
| `ds-placeholder` | Missing content box |

## Principles

- One accent color. Status colors only carry status.
- Borders over shadows; the only shadow lifts document pages off the canvas.
- Numbers and identifiers in mono with tabular figures.
- Every interactive element shows a 2px accent focus ring.
