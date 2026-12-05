## Hold the Onions — UI
The React app: the login page, recipe search and recipe details.

### Installation

Needs pnpm, which Node 26 no longer ships. Install it once and it switches itself to the version `packageManager` in `package.json` pins.

``` bash
$ npm install --global --allow-scripts=pnpm pnpm
$ pnpm install
```

### Basic usage

``` bash
# dev server with hot reload at http://localhost:3000
$ pnpm start
```


Navigate to [http://localhost:3000](http://localhost:3000). The app will automatically reload if you change any of the source files.

#### Test

```bash
# run the tests once with Vitest; `pnpm vitest` keeps watching
$ pnpm test
```

#### Build

Run `build` to build the project. `tsc` checks the types first, since Vite strips them without checking them, so a type error fails the build. The build artifacts will be stored in the `build/` directory.

```bash
# build for production with minification
$ pnpm run build
```

#### Demo

The demo build needs no gateway, api or Spoonacular key: in it, `apiService`'s calls are answered in the page, from made-up recipes in `src/demo/`, and the username and password are filled in. Its answers are the gateway's and the api's, so when theirs change, the demo's change with them. It builds to `build-demo/`, loads its files relative to its page and routes by hash, so it works under any path: Pages publishes it at https://almothafar.github.io/hold-the-onions/demo/. Every recipe has salt in it, so a search for salt shows the pages.

```bash
# build the demo, then serve it at http://localhost:3000
$ pnpm run build:demo
$ pnpm run serve:demo
```

## Layout

```
ui
├── public/            # served as they are: the favicon (the bowl mark, as SVG and ICO), manifest.json
├── src/
│   ├── assets/        # images bundled by Vite
│   ├── components/    # the shell: header, sidebar, footer, error boundary, route guards
│   ├── demo/          # the demo build's stand-in for the gateway and the api (transport), its made-up recipes, and their photos with CREDITS.md
│   ├── layout/        # DefaultLayout, the shell around every page after login
│   ├── services/      # apiService (the axios instance, every call to the gateway, and one refresh and retry after a 401), authService (logging in and out, and the access token, kept in memory), paths (the gateway's paths, which the demo's transport answers too) and types (what the api answers, and the search options sent to it)
│   ├── test/          # Vitest setup (stubs for the browser APIs Mantine needs) and the helpers tests share: failedWith, held
│   ├── views/         # pages: login, recipes, 404
│   ├── _nav.tsx       # the sidebar's links
│   ├── App.tsx        # the router
│   ├── index.tsx      # entry point: Mantine's provider and styles
│   └── routes.ts      # the pages under /recipes, behind the login
├── index.html
├── eslint.config.mjs
├── tsconfig.json          # type checks only: tsc emits nothing, Vite builds
├── vite.config.mjs        # build, dev server, the /api proxy to the gateway, Vitest
└── vite.config.test.mjs   # the build test: assets load from /assets/ on a nested page, and only the demo build carries the demo
```
