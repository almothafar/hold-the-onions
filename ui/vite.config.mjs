import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import path from 'node:path'
import autoprefixer from 'autoprefixer'
import postcssPresetMantine from 'postcss-preset-mantine'
import postcssSimpleVars from 'postcss-simple-vars'

export default defineConfig(({ command, mode }) => {
  const env = process.env
  const API_URL = `${env.GATEWAY_API_URL ?? 'http://127.0.0.1:9000'}`

  return {
    // The demo loads its files relative to its page, so it works wherever it is put, such as under /demo/ on Pages; it
    // routes by hash, so its page is always the one index.html.
    base: mode === 'demo' ? './' : '/',
    build: {
      // The demo build (pnpm run build:demo) goes beside the others, so neither replaces the other.
      outDir: mode === 'demo' ? 'build-demo' : 'build',
    },
    css: {
      postcss: {
        // Mantine's preset and breakpoint variables, as in its Vite guide (https://mantine.dev/guides/vite/).
        plugins: [
          postcssPresetMantine(),
          postcssSimpleVars({
            variables: {
              'mantine-breakpoint-xs': '36em',
              'mantine-breakpoint-sm': '48em',
              'mantine-breakpoint-md': '62em',
              'mantine-breakpoint-lg': '75em',
              'mantine-breakpoint-xl': '88em',
            },
          }),
          autoprefixer({}), // add options if needed
        ],
      },
    },
    optimizeDeps: {
      force: true,
    },
    plugins: [react()],
    resolve: {
      alias: [
        // Every build but the demo build reads a transport that isn't there, so it never reads the demo's recipes and
        // photos (src/demo/noTransport.ts).
        ...(command === 'build' && mode !== 'demo'
          ? [
              {
                find: /^src\/demo\/transport$/,
                replacement: path.resolve(import.meta.dirname, 'src/demo/noTransport.ts'),
              },
            ]
          : []),
        {
          find: 'src/',
          replacement: `${path.resolve(import.meta.dirname, 'src')}/`,
        },
      ],
      extensions: ['.mjs', '.js', '.ts', '.jsx', '.tsx', '.json'],
    },
    preview: {
      port: 3000,
      strictPort: true,
      host: true,
    },
    server: {
      port: 3000,
      host: true,
      proxy: {
        '/api': {
          target: API_URL,
          changeOrigin: true,
        },
      },
    },
    test: {
      environment: 'jsdom',
      setupFiles: ['src/test/setup.ts'],
      // Each test sets the responses it needs; none leak into the next.
      mockReset: true,
    },
  }
})
