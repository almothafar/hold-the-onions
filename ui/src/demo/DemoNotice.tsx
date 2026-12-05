import { Anchor, Text } from '@mantine/core'
import { DEMO_PHOTO_CREDITS } from 'src/demo/mode'

// What the demo build says on every page after the login page: that it is a demo, and where its photos are credited.
const DemoNotice = () => (
  <Text size="xs">
    Demo: made-up recipes, no server ·{' '}
    <Anchor href={DEMO_PHOTO_CREDITS} target="_blank" rel="noreferrer" inherit>
      Photo credits
    </Anchor>
  </Text>
)

export default DemoNotice
