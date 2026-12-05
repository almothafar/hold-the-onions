import { ActionIcon, Group, Tooltip } from '@mantine/core'
import { IconInfoCircle } from '@tabler/icons-react'

// The "Calculated" row header and what calculated calories are. The hint sits on a button, so it opens on keyboard
// focus as well as on hover, and screen readers read it as the button's description.
const CalculatedCaloriesLabel = () => (
  <Group gap={4} wrap="nowrap">
    Calculated
    <Tooltip
      label="Calculated Calories: per assigmnent should show calories summing calories from ingredients"
      multiline
      w={240}
      withArrow
      events={{ hover: true, focus: true, touch: false }}
    >
      <ActionIcon variant="transparent" size="xs" aria-label="About calculated calories">
        {/* The link colour: the brand's, lighter in dark mode, where the filled shade is too dark for the card. */}
        <IconInfoCircle size={16} color="var(--mantine-color-anchor)" />
      </ActionIcon>
    </Tooltip>
  </Group>
)

export default CalculatedCaloriesLabel
