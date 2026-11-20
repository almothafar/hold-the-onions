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
})
