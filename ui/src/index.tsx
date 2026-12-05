import { createRoot } from 'react-dom/client'
import { createTheme, MantineProvider } from '@mantine/core'

import '@mantine/core/styles.css'
// After Mantine's styles, which it overrides.
import './index.css'

import App from './App'

// The brand colour: grape, a red onion's. At Mantine's default shade, 6, white text on a filled button falls below 4.5:1
// (WCAG AA); 7 in light mode and 8 in dark keep it above.
const theme = createTheme({ primaryColor: 'grape', primaryShade: { light: 7, dark: 8 } })

// index.html always has the root element.
createRoot(document.getElementById('root')!).render(
  <MantineProvider theme={theme}>
    <App />
  </MantineProvider>,
)
