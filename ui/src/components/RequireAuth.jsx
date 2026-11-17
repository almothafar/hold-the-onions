import PropTypes from 'prop-types'
import React, { useEffect, useState } from 'react'
import { isLoggedIn } from 'src/services/authService'
import { Navigate } from 'react-router'

const RequireAuth = (props) => {
  const { children } = props
  const [userIsLogged, setUserIsLogged] = useState(false)
  const [isChecked, setIsChecked] = useState(false)

  useEffect(() => {
    isLoggedIn()
      .then((loggedIn) => setUserIsLogged(loggedIn))
      .catch((error) => console.error('Error fetching data:', error))
      .finally(() => setIsChecked(true))
  }, [userIsLogged])

  if (isChecked) {
    if (userIsLogged) {
      return children
    }

    return <Navigate to="/login" />
  }
}

RequireAuth.propTypes = {
  children: PropTypes.node,
}

export default React.memo(RequireAuth)
