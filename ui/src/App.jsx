import React, { Suspense, useEffect, useState } from 'react'
import { BrowserRouter, Navigate, Route, Routes } from 'react-router'

import { Center, Loader } from '@mantine/core'
import { LoginPage, NotFoundPage } from 'src/routes'

import { isLoggedIn } from 'src/services/authService'

// Containers
const DefaultLayout = React.lazy(() => import('./layout/DefaultLayout'))

const App = () => {
  const [userIsLogged, setUserIsLogged] = useState(false)

  useEffect(() => {
    isLoggedIn().then((loggedIn) => setUserIsLogged(loggedIn))
  }, [])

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
          <Route path="*" element={<Navigate to={userIsLogged ? '/404' : '/login'} replace />} />
        </Routes>
      </Suspense>
    </BrowserRouter>
  )
}

export default App
