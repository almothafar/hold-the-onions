import { useEffect, useState, useSyncExternalStore, type SubmitEvent } from 'react'
import { useNavigate } from 'react-router'
import {
  Alert,
  Anchor,
  Box,
  Button,
  Container,
  Flex,
  Group,
  HoverCard,
  Loader,
  Paper,
  PasswordInput,
  SimpleGrid,
  Stack,
  Text,
  TextInput,
  Title,
} from '@mantine/core'
import {
  IconAlertTriangle,
  IconClock,
  IconInfoCircle,
  IconLock,
  IconUser,
} from '@tabler/icons-react'
import SpoonacularLink from 'src/components/SpoonacularLink'
import { DEMO_PASSWORD, DEMO_USERNAME, isDemo } from 'src/demo/mode'
import { fetchJoke, fetchTrivia } from 'src/services/apiService'
import { hasLoginEnded, subscribe, userLogin } from 'src/services/authService'
import { failureMessage, type FailureWords } from 'src/services/failureMessage'
import classes from './Login.module.css'

// What a failed login says. The gateway answers a wrong username or password with a 401, and says no more, so neither
// does the page; it answers a 429 once this browser has tried to log in too often for now.
const loginFailures: FailureWords = {
  wrongCredentials: 'Wrong username or password.',
  tooMany: (retryTime) => `Too many login attempts for now. Logging in works again ${retryTime}.`,
  otherwise: 'You could not be logged in. Please try again.',
}
// Where a page sends you when your login has ended on its own: the gateway refused to refresh it.
const LOGIN_ENDED = 'Your login has ended. Please log in again.'

const Login = () => {
  // The demo build fills in its own username and password.
  const [username, setUsername] = useState(isDemo ? DEMO_USERNAME : '')
  const [password, setPassword] = useState(isDemo ? DEMO_PASSWORD : '')
  const [loggingIn, setLoggingIn] = useState(false)
  // The failed login, as the message the page shows; null while nothing failed.
  const [failure, setFailure] = useState<string | null>(null)
  const [trivia, setTrivia] = useState('')
  // The joke shown in place of the trivia, or null while the trivia shows. Spoonacular's jokes are for adults, so the
  // page starts on the trivia and only asks for a joke when you do. Nothing is kept: every visit starts on the trivia.
  const [joke, setJoke] = useState<string | null>(null)
  const [askingForJoke, setAskingForJoke] = useState(false)
  const navigate = useNavigate()
  // Read from memory, not from the page's address, whose state a reload keeps: after one, nothing has just ended.
  const loginEnded = useSyncExternalStore(subscribe, hasLoginEnded)

  const showingJoke = joke !== null
  // Third-party text, so it is rendered as text: one paragraph per line, never as markup.
  const lines = (showingJoke ? joke : trivia).split('\n').filter((line) => line.trim())

  // The gateway decides whether they are right; it only needs both.
  const filledIn = username.trim() !== '' && password !== ''

  // The page logs you in itself: left to the browser, the form would also be sent, and that reloads the page.
  const login = async (event: SubmitEvent<HTMLFormElement>) => {
    event.preventDefault()
    setFailure(null)
    setLoggingIn(true)
    try {
      await userLogin(username, password)
      navigate('/recipes', { replace: true })
    } catch (error) {
      const message = failureMessage(error, loginFailures)
      // Anything but the gateway's answers went wrong on the way.
      if (message === loginFailures.otherwise) {
        console.error('Error logging in:', error)
      }
      setFailure(message)
      setLoggingIn(false)
    }
  }

  useEffect(() => {
    fetchTrivia()
      .then((result) => setTrivia(result))
      .catch((error) => console.error('Error fetching data:', error))
  }, [])

  // The button isn't disabled while the joke is on its way, because a disabled button loses focus; a second click
  // meanwhile is ignored instead.
  const tellJoke = () => {
    if (askingForJoke) return
    setAskingForJoke(true)
    fetchJoke()
      .then((result) => setJoke(result))
      .catch((error) => console.error('Error fetching data:', error))
      .finally(() => setAskingForJoke(false))
  }

  return (
    <Flex mih="100dvh" align={{ base: 'flex-start', sm: 'center' }} py="md">
      <Container size="md" w="100%">
        <Paper withBorder radius="md" className={classes.card}>
          <SimpleGrid cols={{ base: 1, sm: 2 }} spacing={0}>
            <Box p="xl">
              <form onSubmit={login}>
                <Title order={1}>Login</Title>
                <Text c="dimmed" mb="lg">
                  Log in to search for recipes
                </Text>
                {isDemo && (
                  <Alert icon={<IconInfoCircle />} title="This is a demo" mb="lg">
                    The recipes are made up, and there is no server: everything answers in this
                    page. Log in as <strong>{DEMO_USERNAME}</strong> with the password{' '}
                    <strong>{DEMO_PASSWORD}</strong>, already filled in for you.
                  </Alert>
                )}
                <Stack gap="md">
                  <TextInput
                    value={username}
                    onChange={(event) => setUsername(event.currentTarget.value)}
                    placeholder="Username"
                    autoComplete="username"
                    leftSection={<IconUser size={16} />}
                    required
                  />
                  <PasswordInput
                    value={password}
                    onChange={(event) => setPassword(event.currentTarget.value)}
                    placeholder="Password"
                    autoComplete="current-password"
                    leftSection={<IconLock size={16} />}
                    required
                  />
                </Stack>
                {failure && (
                  <Alert color="red" icon={<IconAlertTriangle />} title="Login failed" mt="md">
                    {failure}
                  </Alert>
                )}
                {!failure && loginEnded && (
                  <Alert color="yellow" icon={<IconClock />} title="Login ended" mt="md">
                    {LOGIN_ENDED}
                  </Alert>
                )}
                <Group justify="space-between" mt="xl">
                  <Button type="submit" disabled={!filledIn} loading={loggingIn} px="xl">
                    Login
                  </Button>
                  <HoverCard position="top" withArrow>
                    <HoverCard.Target>
                      <Anchor component="button" type="button">
                        Forgot password?
                      </Anchor>
                    </HoverCard.Target>
                    <HoverCard.Dropdown maw={280}>
                      <Text fw={700}>No reset here</Text>
                      <Text size="sm">
                        Users come from the gateway&apos;s configuration, so ask whoever runs this
                        app.
                      </Text>
                    </HoverCard.Dropdown>
                  </HoverCard>
                </Group>
              </form>
            </Box>
            <Box p="xl" className={classes.aside}>
              <Title order={2} size="h4" ta="center" mb="lg">
                {showingJoke ? 'Smile 😊' : 'Did you know? 💡'}
              </Title>
              <Stack gap="md" className={classes.text} aria-live="polite" aria-busy={askingForJoke}>
                {lines.map((line, index) => (
                  <Text key={index}>{line}</Text>
                ))}
              </Stack>
              {/* One button whose label changes, so focus stays on it when the text does. */}
              <Group justify="center" mt="lg">
                <Button
                  variant="white"
                  onClick={showingJoke ? () => setJoke(null) : tellJoke}
                  rightSection={askingForJoke && <Loader size={14} />}
                >
                  {showingJoke ? 'Back to the trivia' : 'Tell me a joke'}
                </Button>
              </Group>
              {!isDemo && (
                <Text size="xs" ta="center" mt="md">
                  Trivia and jokes from <SpoonacularLink inherit c="inherit" underline="always" />
                </Text>
              )}
            </Box>
          </SimpleGrid>
        </Paper>
      </Container>
    </Flex>
  )
}

export default Login
