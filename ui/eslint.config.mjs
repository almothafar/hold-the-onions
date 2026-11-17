import js from '@eslint/js'
import globals from 'globals'
import reactHooks from 'eslint-plugin-react-hooks'
import prettierRecommended from 'eslint-plugin-prettier/recommended'
import { defineConfig } from 'eslint/config'

// ESLint's recommended rules plus React's official preset (Rules of Hooks and the React Compiler rules), formatted by Prettier.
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
    rules: {
      // Still an error; only allows the "destructure to leave it out of ...rest" idiom (AppSidebarNav).
      'no-unused-vars': ['error', { ignoreRestSiblings: true }],
    },
  },
  // Must stay last: turns off formatting rules that clash with Prettier and reports Prettier diffs as lint errors.
  prettierRecommended,
])
