import { Suspense } from 'react'
import { Navigate, Route, Routes } from 'react-router'
import { Center, Container, Loader } from '@mantine/core'

import routes from 'src/routes'

const AppContent = () => (
  <Container size="xl" px={0}>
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
      </Routes>
    </Suspense>
  </Container>
)

export default AppContent
