import { createRoot } from 'react-dom/client'
import { MantineProvider } from '@mantine/core'

import '@mantine/core/styles.css'
// After Mantine's styles, which it overrides.
import './index.css'

import App from './App'

// index.html always has the root element.
createRoot(document.getElementById('root')!).render(
  <MantineProvider>
    <App />
  </MantineProvider>,
)
