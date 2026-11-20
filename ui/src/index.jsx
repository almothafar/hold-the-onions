import { createRoot } from 'react-dom/client'
import { Provider } from 'react-redux'
import { MantineProvider } from '@mantine/core'
import 'core-js'

// Before App, which imports CoreUI's stylesheet: while both libraries are loaded, CoreUI's page-wide styles (body font, colours)
// win where the two overlap, and Mantine's component styles still apply through their classes. See docs/adr/0001-ui-library.md.
import '@mantine/core/styles.css'

import App from './App'
import store from './store'

createRoot(document.getElementById('root')).render(
  <MantineProvider>
    <Provider store={store}>
      <App />
    </Provider>
  </MantineProvider>,
)
