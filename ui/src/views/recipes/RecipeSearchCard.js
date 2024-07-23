import React from 'react'
import {
  CButton,
  CCard,
  CCardBody,
  CCardFooter,
  CCardImage,
  CCardTitle,
  CProgress,
  CProgressBar,
  CTable,
  CTableBody,
  CTableDataCell,
  CTableHeaderCell,
  CTableRow,
} from '@coreui/react'
import PropTypes from 'prop-types'

const RecipeSearchCard = (props) => {
  const { imgSrc, title, model, ...rest } = props
  const ratingColor = (rating) => {
    if (rating <= 25) {
      return 'danger'
    } else if (rating <= 50) {
      return 'warning'
    } else if (rating <= 75) {
      return 'info'
    } else {
      return 'success'
    }
  }

  return (
    <CCard>
      <CCardImage orientation="top" src={imgSrc} />
      <CCardBody className="pb-0">
        <CCardTitle className="text-truncate-2" style={{ height: '2lh' }} as="h6">
          {title}
        </CCardTitle>
      </CCardBody>
      <CTable className="mb-0">
        <CTableBody>
          <CTableRow>
            <CTableHeaderCell scope="row">ID</CTableHeaderCell>
            <CTableDataCell colSpan={2}>{model.id}</CTableDataCell>
          </CTableRow>
          <CTableRow>
            <CTableHeaderCell scope="row">Calories</CTableHeaderCell>
            <CTableDataCell>{model.calories}</CTableDataCell>
            <CTableDataCell>kcal</CTableDataCell>
          </CTableRow>
          <CTableRow>
            <CTableHeaderCell scope="row">Rating</CTableHeaderCell>
            <CTableDataCell colSpan={2}>
              {model.rating > 0 ? (
                <CProgress color={ratingColor(model.rating)} value={model.rating}>
                  <CProgressBar>{Math.round(model.rating)}%</CProgressBar>
                </CProgress>
              ) : (
                'N/A'
              )}
            </CTableDataCell>
          </CTableRow>
        </CTableBody>
      </CTable>
      <CCardFooter className="d-grid">
        <CButton color="primary" variant="ghost" className="fw-medium">
          Recipe Details
        </CButton>
      </CCardFooter>
    </CCard>
  )
}

RecipeSearchCard.propTypes = {
  imgSrc: PropTypes.string,
  title: PropTypes.string,
  model: PropTypes.shape({
    id: PropTypes.number,
    calories: PropTypes.number,
    rating: PropTypes.number,
  }),
}

export default RecipeSearchCard
