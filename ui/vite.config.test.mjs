import { build } from 'vite'
import { describe, expect, it } from 'vitest'

// The server answers every route with the same built index.html, so its asset URLs must not depend on the page's path.
const assetPathsSeenFrom = (pagePath, html) =>
  [...html.matchAll(/(?:src|href)="([^"]+)"/g)]
    .map((match) => new URL(match[1], `http://localhost${pagePath}`).pathname)
    .filter((path) => path.includes('/assets/'))

// A real build takes a couple of seconds here, but can pass Vitest's 5-second default on a busy CI runner.
describe('the built UI', { timeout: 30_000 }, () => {
  it('loads its assets from /assets/ on a nested page, so the page can be reloaded', async () => {
    // In memory: nothing is written to build/.
    const { output } = await build({
      root: import.meta.dirname,
      logLevel: 'silent',
      build: { write: false },
    })
    const html = output.find((file) => file.fileName === 'index.html').source

    const paths = assetPathsSeenFrom('/recipes/list', html)

    expect(paths).not.toEqual([])
    expect(paths.filter((path) => !path.startsWith('/assets/'))).toEqual([])
  })

  it('carries the demo, its made-up recipes and their photos only in the demo build', async () => {
    const built = async (mode) =>
      (
        await build({
          root: import.meta.dirname,
          logLevel: 'silent',
          mode,
          build: { write: false },
        })
      ).output
    // A recipe's title, the transport's stand-in for the refresh cookie, and the header's words.
    const demoOnly = ['Mango Lassi', 'hold-the-onions-demo-login', 'made-up recipes, no server']
    const demoIn = (output) =>
      [
        ...output.map((file) => file.code ?? String(file.source)),
        ...output.map((file) => file.fileName),
      ].filter((text) => demoOnly.some((marker) => text.includes(marker)) || text.endsWith('.webp'))

    expect(demoIn(await built('production'))).toEqual([])
    expect(demoIn(await built('demo'))).not.toEqual([])
  })
})
