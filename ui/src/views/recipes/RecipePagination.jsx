import { Box, Group, Pagination } from '@mantine/core'
import PropTypes from 'prop-types'

// Before the first results there is no current page, only a disabled 1.
const noCurrentPage = () => ({ active: false, 'aria-current': undefined })

// The first and the last page, and two either side of the current one, with dots for the pages between.
const RecipePagination = ({ ref, currentPage, total, pageSize, hasResult, disabled, onChange }) => {
  const noOfPages = hasResult && total > 0 && pageSize ? Math.ceil(total / pageSize) : 1

  return (
    <Box ref={ref} component="nav" aria-label="Pages">
      <Pagination.Root
        total={noOfPages}
        value={currentPage}
        onChange={onChange}
        disabled={!hasResult || disabled}
        siblings={2}
        getItemProps={hasResult ? undefined : noCurrentPage}
      >
        <Group gap={5} justify="center">
          <Pagination.Previous aria-label="Previous page" />
          <Pagination.Items />
          <Pagination.Next aria-label="Next page" />
        </Group>
      </Pagination.Root>
    </Box>
  )
}

RecipePagination.propTypes = {
  ref: PropTypes.oneOfType([PropTypes.func, PropTypes.object]),
  hasResult: PropTypes.bool,
  disabled: PropTypes.bool,
  currentPage: PropTypes.number,
  total: PropTypes.number,
  pageSize: PropTypes.number,
  onChange: PropTypes.func,
}

export default RecipePagination
