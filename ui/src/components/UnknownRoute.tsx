import { useEffect, useState } from 'react'
import { Navigate } from 'react-router'
import { isLoggedIn } from 'src/services/authService'

// Where a path that matches no page goes: the 404 page once logged in, the login page before, or when the login can't
// be checked. It waits for the login check, because until it answers everyone looks logged out.
const UnknownRoute = () => {
  const [loggedIn, setLoggedIn] = useState<boolean | null>(null)

  useEffect(() => {
    isLoggedIn().then(setLoggedIn, () => setLoggedIn(false))
  }, [])

  if (loggedIn === null) {
    return null
  }

  return <Navigate to={loggedIn ? '/404' : '/login'} replace />
}

export default UnknownRoute
