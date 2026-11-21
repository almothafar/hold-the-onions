import React, { Suspense } from 'react'
import { BrowserRouter, Navigate, Route, Routes } from 'react-router'

import { Center, Loader } from '@mantine/core'
import UnknownRoute from 'src/components/UnknownRoute'
import { LoginPage, NotFoundPage } from 'src/routes'

// Containers
const DefaultLayout = React.lazy(() => import('./layout/DefaultLayout'))

const App = () => {
  return (
    <BrowserRouter>
      <Suspense
        fallback={
          <Center pt="md">
            <Loader />
          </Center>
        }
      >
        <Routes>
          <Route exact path="/login" name="Login Page" element={<LoginPage />} />
          <Route path="/recipes/*" name="Home" element={<DefaultLayout />} />
          <Route path="/404" element={<NotFoundPage />} />
          {/* The recipe list, or the login page it sends you to before you log in. */}
          <Route path="/" element={<Navigate to="/recipes" replace />} />
          <Route path="*" element={<UnknownRoute />} />
        </Routes>
      </Suspense>
    </BrowserRouter>
  )
}

export default App
