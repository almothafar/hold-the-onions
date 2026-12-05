import type { AxiosAdapter } from 'axios'

// What every build but the demo build reads in place of transport.ts (vite.config.mjs), so it never reads the demo's
// recipes and photos: Vite would emit the photos whether or not anything used them.
export const demoTransport: AxiosAdapter | undefined = undefined
