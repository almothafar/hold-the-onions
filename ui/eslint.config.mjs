import js from '@eslint/js'
import globals from 'globals'
import reactHooks from 'eslint-plugin-react-hooks'
import prettierRecommended from 'eslint-plugin-prettier/recommended'
import { defineConfig } from 'eslint/config'
import tseslint from 'typescript-eslint'

// ESLint's recommended rules plus React's official preset (Rules of Hooks and the React Compiler rules), formatted by Prettier, and
// typescript-eslint's recommended rules on the TypeScript files.
export default defineConfig([
  { ignores: ['build/'] },
  {
    files: ['src/**/*.{js,jsx}'],
    extends: [js.configs.recommended, reactHooks.configs.flat.recommended],
    languageOptions: {
      ecmaVersion: 'latest',
      sourceType: 'module',
      globals: globals.browser,
      parserOptions: { ecmaFeatures: { jsx: true } },
    },
  },
  {
    files: ['src/**/*.{ts,tsx}'],
    extends: [
      js.configs.recommended,
      tseslint.configs.recommended,
      reactHooks.configs.flat.recommended,
    ],
    languageOptions: {
      globals: globals.browser,
    },
  },
  // The config files at the root of ui/, which run in Node.
  {
    files: ['*.{js,mjs}'],
    extends: [js.configs.recommended],
    languageOptions: {
      ecmaVersion: 'latest',
      globals: globals.node,
    },
  },
  // Prettier reads .prettierrc.js as CommonJS: package.json doesn't say "type": "module".
  {
    files: ['.prettierrc.js'],
    languageOptions: { sourceType: 'commonjs' },
  },
  // Must stay last: turns off formatting rules that clash with Prettier and reports Prettier diffs as lint errors.
  prettierRecommended,
])
