import PropTypes from 'prop-types'
import React, { useEffect, useState, useSyncExternalStore } from 'react'
import { hasLoginEnded, isLoggedIn, subscribe } from 'src/services/authService'
import { Navigate } from 'react-router'

// The page, once logged in; the login page otherwise, in place of the page, so that Back doesn't bring you here again
// only to be sent there again. A login that ends while the page is open, its refresh refused, goes back to the login
// page too, which says why.
const RequireAuth = (props) => {
  const { children } = props
  const [loggedIn, setLoggedIn] = useState(null)
  const loginEnded = useSyncExternalStore(subscribe, hasLoginEnded)

  useEffect(() => {
    isLoggedIn().then(setLoggedIn)
  }, [])

  if (loginEnded) {
    return <Navigate to="/login" replace />
  }
  if (loggedIn === null) {
    return null
  }
  return loggedIn ? children : <Navigate to="/login" replace />
}

RequireAuth.propTypes = {
  children: PropTypes.node,
}

export default React.memo(RequireAuth)
