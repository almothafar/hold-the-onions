import type { Mock } from 'vitest'

// Has the gateway hold its next answer to the call until the test calls the function this returns.
export const held = (call: Mock<() => Promise<void>>) => {
  let release = () => {}
  call.mockImplementationOnce(() => new Promise((resolve) => (release = resolve)))
  return () => release()
}
