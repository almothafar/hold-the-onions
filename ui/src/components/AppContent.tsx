import { Suspense } from 'react'
import { Navigate, Route, Routes, useLocation } from 'react-router'
import { Center, Container, Loader } from '@mantine/core'

import ErrorBoundary from 'src/components/ErrorBoundary'
import UnknownRoute from 'src/components/UnknownRoute'
import routes from 'src/routes'

// A page that throws while rendering takes only the page area down: the header and the menu stay, and any navigation, the
// menu link to the same page included, shows the page again.
const AppContent = () => {
  const location = useLocation()

  return (
    <Container size="xl" px={0}>
      <ErrorBoundary resetKey={location.key}>
        <Suspense
          fallback={
            <Center>
              <Loader />
            </Center>
          }
        >
          <Routes>
            {routes.map((route) => (
              <Route key={route.path} path={route.path} element={<route.element />} />
            ))}
            <Route path="/" element={<Navigate to="/recipes/list" replace />} />
            <Route path="*" element={<UnknownRoute />} />
          </Routes>
        </Suspense>
      </ErrorBoundary>
    </Container>
  )
}

export default AppContent
