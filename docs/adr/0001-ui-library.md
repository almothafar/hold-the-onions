---
status: accepted
---

# Mantine replaces CoreUI as the UI library

The UI was built on the CoreUI free React admin template. CoreUI's free tier lacks the components a recipe search form is most likely to need next (multi-select, autocomplete, range slider are Pro), and the project is effectively one maintainer putting Pro first. We are moving to Mantine 9: everything the app needs, including those components, an app shell and dark mode, is free under MIT, it styles with CSS modules rather than runtime CSS-in-JS, and it is far more active. Decided by the maintainer in [#33](https://github.com/almothafar/hold-the-onions/issues/33#issuecomment-6991735279), from [the research there](https://github.com/almothafar/hold-the-onions/issues/33#issuecomment-6990471923); the migration is [#57](https://github.com/almothafar/hold-the-onions/issues/57).

## Considered options

- **Keep CoreUI** and trim it: cheapest, but the paywall and the bus factor of one stay, and a CoreUI 6 / Bootstrap 6 migration is coming anyway.
- **MUI**: the broadest team, but Emotion at runtime and a strong Material look.
- **shadcn/ui** with Tailwind: you own the copied components, at the cost of the biggest restyle and maintaining them yourself.
- **Chakra UI**: viable, but no app-shell component and less momentum than Mantine or MUI.
- **React-Bootstrap**: closest to CoreUI's API, and fills none of its gaps.

## Consequences

- The move goes one area at a time, with both libraries loaded until CoreUI is removed. While they coexist, `@mantine/core/styles.css` is imported in `ui/src/index.jsx`, before `App` brings in CoreUI's stylesheet. Both set page-wide `body` styles, and the later one wins, so CoreUI keeps the page looking as it did. Imported the other way round, Mantine's `body` line height (1.55, against CoreUI's 1.5) shifts every page. Mantine's layered `styles.layer.css` doesn't help here. Unlayered styles beat layered ones, so CoreUI's resets, such as `button { border-radius: 0 }`, would override Mantine's component styles.
- Mantine's colour scheme is the only one the user picks. Until CoreUI is removed (#56), `ui/src/App.jsx` copies it into CoreUI's `data-coreui-theme` attribute, so the pages still built with CoreUI follow it.
- Icons come from `@tabler/icons-react`, as in Mantine's docs.
- TypeScript (#32) waits for the migration, so no view is rewritten twice.
