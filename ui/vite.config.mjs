import {defineConfig} from 'vite'
import react from '@vitejs/plugin-react'
import path from 'node:path'
import autoprefixer from 'autoprefixer'
import postcssPresetMantine from 'postcss-preset-mantine'
import postcssSimpleVars from 'postcss-simple-vars'

export default defineConfig(() => {
  const env = process.env;
  const API_URL = `${env.GATEWAY_API_URL ?? 'http://127.0.0.1:9000'}`;

  return {
    base: './',
    build: {
      outDir: 'build',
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
        {
          find: 'src/',
          replacement: `${path.resolve(import.meta.dirname, 'src')}/`,
        },
      ],
      extensions: ['.mjs', '.js', '.ts', '.jsx', '.tsx', '.json', '.scss'],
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
      setupFiles: ['src/test/setup.js'],
      // Each test sets the responses it needs; none leak into the next.
      mockReset: true,
    },
  }
})
