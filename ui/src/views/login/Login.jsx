import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router'
import {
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
import { IconLock, IconUser } from '@tabler/icons-react'
import { fetchJoke, fetchTrivia } from 'src/services/apiService'
import { userLogin } from 'src/services/authService'
import classes from './Login.module.css'

const MIN_LENGTH = 6

const Login = () => {
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  // A field's hint waits until you leave it, so it doesn't interrupt typing.
  const [leftField, setLeftField] = useState({ username: false, password: false })
  const [trivia, setTrivia] = useState('')
  // The joke shown in place of the trivia, or null while the trivia shows. Spoonacular's jokes are for adults, so the
  // page starts on the trivia and only asks for a joke when you do. Nothing is kept: every visit starts on the trivia.
  const [joke, setJoke] = useState(null)
  const [askingForJoke, setAskingForJoke] = useState(false)
  const navigate = useNavigate()

  const showingJoke = joke !== null
  // Third-party text, so it is rendered as text: one paragraph per line, never as markup.
  const lines = (showingJoke ? joke : trivia).split('\n').filter((line) => line.trim())

  const validUsername = username.length >= MIN_LENGTH
  const validPassword = password.length >= MIN_LENGTH

  // The page logs you in itself: left to the browser, the form would also be sent, and that reloads the page.
  const login = async (event) => {
    event.preventDefault()
    await userLogin(username, password)
    navigate('/recipes', { replace: true })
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
                  Sign In to your account
                </Text>
                <Stack gap="md">
                  <TextInput
                    value={username}
                    onChange={(event) => setUsername(event.currentTarget.value)}
                    onBlur={() => setLeftField((left) => ({ ...left, username: true }))}
                    placeholder="Username"
                    autoComplete="username"
                    leftSection={<IconUser size={16} />}
                    minLength={MIN_LENGTH}
                    error={
                      leftField.username &&
                      !validUsername &&
                      'Please provide a valid username (demo hint: it should be at least 6 characters long).'
                    }
                    required
                  />
                  <PasswordInput
                    value={password}
                    onChange={(event) => setPassword(event.currentTarget.value)}
                    onBlur={() => setLeftField((left) => ({ ...left, password: true }))}
                    placeholder="Password"
                    autoComplete="current-password"
                    leftSection={<IconLock size={16} />}
                    minLength={MIN_LENGTH}
                    error={
                      leftField.password &&
                      !validPassword &&
                      'Please provide a valid password (demo hint: it should be at least 6 characters long).'
                    }
                    required
                  />
                </Stack>
                <Group justify="space-between" mt="xl">
                  <Button type="submit" disabled={!(validUsername && validPassword)} px="xl">
                    Login
                  </Button>
                  <HoverCard position="top" withArrow>
                    <HoverCard.Target>
                      <Anchor component="button" type="button">
                        Forgot password?
                      </Anchor>
                    </HoverCard.Target>
                    <HoverCard.Dropdown maw={280}>
                      <Text fw={700}>Guess what!</Text>
                      <Text size="sm">
                        There is no need to provide any username/password, this is just a mock, just
                        type anything :)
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
                  {showingJoke ? 'Back to the trivia' : 'Tell me a joke (adult humour)'}
                </Button>
              </Group>
            </Box>
          </SimpleGrid>
        </Paper>
      </Container>
    </Flex>
  )
}

export default Login
