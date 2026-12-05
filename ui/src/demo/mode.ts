// Whether this is the demo build (pnpm run build:demo). Vite writes the mode in as a constant, so every other build
// drops what only the demo uses.
export const isDemo = import.meta.env.MODE === 'demo'

// The demo's username and password, which the login page fills in and names.
export const DEMO_USERNAME = 'demo'
export const DEMO_PASSWORD = 'demo'

// The demo's photos are shared under licences that ask for credit, which this page gives; the demo's notice links to
// it on every page after the login page.
export const DEMO_PHOTO_CREDITS =
  'https://github.com/almothafar/hold-the-onions/blob/main/ui/src/demo/photos/CREDITS.md'
