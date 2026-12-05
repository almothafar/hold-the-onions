import { readdirSync } from 'node:fs'
import { join } from 'node:path'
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

  it('loads the demo assets from beside its page, so it works under any path, such as /demo/ on Pages', async () => {
    const { output } = await build({
      root: import.meta.dirname,
      logLevel: 'silent',
      mode: 'demo',
      build: { write: false },
    })
    const html = output.find((file) => file.fileName === 'index.html').source

    const paths = assetPathsSeenFrom('/hold-the-onions/demo/', html)

    expect(paths).not.toEqual([])
    expect(paths.filter((path) => !path.startsWith('/hold-the-onions/demo/assets/'))).toEqual([])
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
    // A recipe's title, the transport's stand-in for the refresh cookie, the notice on every page, and the login page's.
    const demoOnly = [
      'Mango Lassi',
      'hold-the-onions-demo-login',
      'made-up recipes, no server',
      'This is a demo',
    ]
    const photos = readdirSync(join(import.meta.dirname, 'src/demo/photos')).filter((name) =>
      name.endsWith('.webp'),
    )
    const markersIn = (output) => {
      const code = output
        .map((file) => file.code ?? (typeof file.source === 'string' ? file.source : ''))
        .join('\n')
      return demoOnly.filter((marker) => code.includes(marker))
    }
    const photosIn = (output) =>
      output.map((file) => file.fileName).filter((name) => name.endsWith('.webp'))

    const production = await built('production')
    expect(markersIn(production)).toEqual([])
    expect(photosIn(production)).toEqual([])

    const demo = await built('demo')
    expect(markersIn(demo)).toEqual(demoOnly)
    expect(photosIn(demo)).toHaveLength(photos.length)
  })
})
