import PropTypes from 'prop-types'
import React, { useEffect, useState, useSyncExternalStore } from 'react'
import { hasLoginEnded, isLoggedIn, subscribe } from 'src/services/authService'
import { Navigate } from 'react-router'

// The page, once logged in; the login page otherwise. A login that ends while the page is open, its refresh refused, goes
// back to the login page too, which says why.
const RequireAuth = (props) => {
  const { children } = props
  const [loggedIn, setLoggedIn] = useState(null)
  const loginEnded = useSyncExternalStore(subscribe, hasLoginEnded)

  useEffect(() => {
    isLoggedIn().then(setLoggedIn)
  }, [])

  if (loginEnded) {
    return <Navigate to="/login" replace state={{ loginEnded: true }} />
  }
  if (loggedIn === null) {
    return null
  }
  return loggedIn ? children : <Navigate to="/login" />
}

RequireAuth.propTypes = {
  children: PropTypes.node,
}

export default React.memo(RequireAuth)
