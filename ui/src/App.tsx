import React, { Suspense } from 'react'
import { BrowserRouter, HashRouter, Navigate, Route, Routes } from 'react-router'

import { Center, Loader } from '@mantine/core'
import UnknownRoute from 'src/components/UnknownRoute'
import { isDemo } from 'src/demo/mode'
import { LoginPage, NotFoundPage } from 'src/routes'

// Containers
const DefaultLayout = React.lazy(() => import('./layout/DefaultLayout'))

// The demo routes by the address's hash, so that a static host such as Pages, which can't send every path to the app,
// serves every page of it from its one index.html, reloads included.
const Router = isDemo ? HashRouter : BrowserRouter

const App = () => {
  return (
    <Router>
      <Suspense
        fallback={
          <Center pt="md">
            <Loader />
          </Center>
        }
      >
        <Routes>
          <Route path="/login" element={<LoginPage />} />
          <Route path="/recipes/*" element={<DefaultLayout />} />
          <Route path="/404" element={<NotFoundPage />} />
          {/* The recipe list, or the login page it sends you to before you log in. */}
          <Route path="/" element={<Navigate to="/recipes" replace />} />
          <Route path="*" element={<UnknownRoute />} />
        </Routes>
      </Suspense>
    </Router>
  )
}

export default App
