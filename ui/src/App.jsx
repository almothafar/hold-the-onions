import React, { Suspense, useEffect, useLayoutEffect, useState } from 'react'
import { BrowserRouter, Navigate, Route, Routes } from 'react-router'

import { Center, Loader, useComputedColorScheme } from '@mantine/core'
import { LoginPage, NotFoundPage } from 'src/routes'

import './scss/style.scss'
import { isLoggedIn } from 'src/services/authService'

// Containers
const DefaultLayout = React.lazy(() => import('./layout/DefaultLayout'))

const App = () => {
  const [userIsLogged, setUserIsLogged] = useState(false)
  const colorScheme = useComputedColorScheme('light', { getInitialValueInEffect: false })

  useEffect(() => {
    isLoggedIn().then((loggedIn) => setUserIsLogged(loggedIn))
  }, [])

  // The pages still built with CoreUI follow its data-coreui-theme attribute: keep it in step with Mantine's colour scheme
  // until CoreUI is removed (#56). A layout effect, like Mantine's own, so the two never differ on screen.
  useLayoutEffect(() => {
    document.documentElement.setAttribute('data-coreui-theme', colorScheme)
  }, [colorScheme])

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
