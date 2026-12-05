import React, { useEffect, useState, useSyncExternalStore, type ReactNode } from 'react'
import { Alert } from '@mantine/core'
import { IconAlertTriangle } from '@tabler/icons-react'
import { hasLoginEnded, isLoggedIn, subscribe } from 'src/services/authService'
import { failureMessage, type FailureWords } from 'src/services/failureMessage'
import { Navigate } from 'react-router'

// What the page says in its place when the refresh that restores your login after a reload fails without the gateway
// refusing it: the login is still there, so the login page would only make another. Reloads count against the gateway's
// limit on refreshes, since each refreshes.
const restoreFailures: FailureWords = {
  tooMany: (retryTime) => `Too many reloads for now. Reloading works again ${retryTime}.`,
  otherwise: 'Your login could not be checked. Please reload the page.',
}

// The page, once logged in; the login page otherwise, in place of the page, so that Back doesn't bring you here again
// only to be sent there again. A login that ends while the page is open, its refresh refused, goes back to the login
// page too, which says why.
const RequireAuth = ({ children }: { children?: ReactNode }) => {
  const [loggedIn, setLoggedIn] = useState<boolean | null>(null)
  // The failed refresh, as the message the page shows in its place; null while nothing failed.
  const [failure, setFailure] = useState<string | null>(null)
  const loginEnded = useSyncExternalStore(subscribe, hasLoginEnded)

  useEffect(() => {
    isLoggedIn().then(setLoggedIn, (error) => setFailure(failureMessage(error, restoreFailures)))
  }, [])

  if (loginEnded) {
    return <Navigate to="/login" replace />
  }
  if (failure) {
    return (
      <Alert color="red" icon={<IconAlertTriangle />} title="Login check failed">
        {failure}
      </Alert>
    )
  }
  if (loggedIn === null) {
    return null
  }
  return loggedIn ? children : <Navigate to="/login" replace />
}

export default React.memo(RequireAuth)
