## YUM UI
Yummy?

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

Run `build` to build the project. The build artifacts will be stored in the `build/` directory.

```bash
# build for production with minification
$ pnpm run build
```

## What's included

Within the download you'll find the following directories and files, logically grouping common assets and providing both compiled and minified variations. You'll see something like this:

```
ui
├── public/          # static files
│   ├── favicon.ico
│   └── manifest.json
│
├── src/             # project root
│   ├── assets/      # images, icons, etc.
│   ├── components/  # common components - header, footer, sidebar, etc.
│   ├── layouts/     # layout containers
│   ├── scss/        # scss styles
│   ├── views/       # application views
│   ├── _nav.js      # sidebar navigation config
│   ├── App.js
│   ├── index.js
│   ├── routes.js    # routes config
│   └── store.js     # template state example 
│
├── index.html       # html template
├── ...
├── package.json
├── ...
└── vite.config.mjs  # vite config
```
