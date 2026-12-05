import { Component, type ReactNode } from 'react'
import { Alert, Button, Text } from '@mantine/core'
import { IconAlertTriangle } from '@tabler/icons-react'

interface ErrorBoundaryProps {
  children?: ReactNode
  // Changing it shows the children again after an error.
  resetKey?: string
}

// Without it, an error thrown while rendering unmounts the whole UI and leaves an empty page. React still logs the error to
// the console.
class ErrorBoundary extends Component<ErrorBoundaryProps, { failed: boolean }> {
  state = { failed: false }

  static getDerivedStateFromError() {
    return { failed: true }
  }

  // Only a failed page starts over when the key changes: one that works keeps its state, as it would without the boundary.
  componentDidUpdate(previousProps: ErrorBoundaryProps) {
    if (this.state.failed && previousProps.resetKey !== this.props.resetKey) {
      this.setState({ failed: false })
    }
  }

  render() {
    if (!this.state.failed) {
      return this.props.children
    }

    return (
      <Alert color="red" icon={<IconAlertTriangle />} title="Something went wrong">
        <Text size="sm">
          This page could not be shown. Reload it, or choose a page from the menu.
        </Text>
        <Button
          mt="sm"
          size="xs"
          variant="outline"
          color="red"
          onClick={() => window.location.reload()}
        >
          Reload the page
        </Button>
      </Alert>
    )
  }
}

export default ErrorBoundary
