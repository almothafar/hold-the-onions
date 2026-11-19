import '@testing-library/jest-dom/vitest'
import { cleanup } from '@testing-library/react'
import { afterEach } from 'vitest'

// Testing Library only cleans up on its own when the test framework exposes afterEach as a global, and these tests import it instead.
afterEach(() => {
  cleanup()
  localStorage.clear()
})
