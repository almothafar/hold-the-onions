import PropTypes from 'prop-types'
import React, { useEffect, useState } from 'react'
import { isLoggedIn } from 'src/services/authService'
import { Navigate } from 'react-router-dom'

const RequireAuth = (props) => {
  const { children } = props
  const [userIsLogged, setUserIsLogged] = useState(false)
  const [isChecked, setIsChecked] = useState(false)

  const fetchUser = async () => {
    try {
      setUserIsLogged(await isLoggedIn())
      setIsChecked(true)
    } catch (error) {
      console.error('Error fetching data:', error)
      setIsChecked(true)
    }
  }

  useEffect(() => {
    fetchUser()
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
