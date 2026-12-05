import '@testing-library/jest-dom/vitest'
import { cleanup } from '@testing-library/react'
import { afterEach } from 'vitest'

// Testing Library only cleans up on its own when the test framework exposes afterEach as a global, and these tests import it instead.
afterEach(() => {
  cleanup()
  localStorage.clear()
})

// Browser APIs Mantine needs and jsdom lacks, from https://mantine.dev/guides/vitest/. Plain functions, not vi.fn():
// mockReset would empty a mock before each test.
const { getComputedStyle } = window
window.getComputedStyle = (element) => getComputedStyle(element)
window.HTMLElement.prototype.scrollIntoView = () => {}
window.matchMedia = (query) => ({
  matches: false,
  media: query,
  onchange: null,
  addListener: () => {},
  removeListener: () => {},
  addEventListener: () => {},
  removeEventListener: () => {},
  dispatchEvent: () => false,
})
window.ResizeObserver = class {
  observe() {}
  unobserve() {}
  disconnect() {}
}
