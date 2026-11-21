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
  Paper,
  PasswordInput,
  SimpleGrid,
  Stack,
  Text,
  TextInput,
  Title,
} from '@mantine/core'
import { IconLock, IconUser } from '@tabler/icons-react'
import { fetchJoke } from 'src/services/apiService'
import { userLogin } from 'src/services/authService'
import classes from './Login.module.css'

const MIN_LENGTH = 6

const Login = () => {
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  // A field's hint waits until you leave it, so it doesn't interrupt typing.
  const [leftField, setLeftField] = useState({ username: false, password: false })
  const [joke, setJoke] = useState('')
  const navigate = useNavigate()

  // Third-party text, so it is rendered as text: one paragraph per line, never as markup.
  const jokeLines = joke.split('\n').filter((line) => line.trim())

  const validUsername = username.length >= MIN_LENGTH
  const validPassword = password.length >= MIN_LENGTH

  // The page logs you in itself: left to the browser, the form would also be sent, and that reloads the page.
  const login = async (event) => {
    event.preventDefault()
    await userLogin(username, password)
    navigate('/recipes', { replace: true })
  }

  useEffect(() => {
    fetchJoke()
      .then((result) => setJoke(result))
      .catch((error) => console.error('Error fetching data:', error))
  }, [])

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
            <Box p="xl" className={classes.joke}>
              <Title order={2} size="h4" ta="center" mb="lg">
                Smile 😊
              </Title>
              <Stack gap="md">
                {jokeLines.map((line, index) => (
                  <Text key={index}>{line}</Text>
                ))}
              </Stack>
            </Box>
          </SimpleGrid>
        </Paper>
      </Container>
    </Flex>
  )
}

export default Login
