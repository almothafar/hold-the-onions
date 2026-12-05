// The app's mark: a bowl of soup. public/favicon.svg draws the same in the light-mode brand colour, and favicon.ico is made
// from it: change them together.
// The badge is Mantine's primary colour, so it follows the theme's brand colour.
const AppLogo = () => (
  <svg width="32" height="32" viewBox="0 0 32 32" aria-hidden="true">
    <rect width="32" height="32" rx="8" style={{ fill: 'var(--mantine-primary-color-filled)' }} />
    <g fill="none" stroke="#fff" strokeWidth="2" strokeLinecap="round">
      <path d="M12.5 12.5c-1.3-1.1-1.3-2.4 0-3.5s1.3-2.4 0-3.5" />
      <path d="M19.5 12.5c-1.3-1.1-1.3-2.4 0-3.5s1.3-2.4 0-3.5" />
    </g>
    <path fill="#fff" d="M5.5 15.5h21a1 1 0 0 1 1 1v.2a10.5 9 0 0 1-23 0v-.2a1 1 0 0 1 1-1z" />
  </svg>
)

export default AppLogo
