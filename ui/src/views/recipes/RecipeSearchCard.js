import React, { useState } from 'react'
import {
  CButton,
  CCard,
  CCardBody,
  CCardFooter,
  CCardImage,
  CCardTitle,
  CCloseButton,
  COffcanvas,
  COffcanvasBody,
  COffcanvasHeader,
  COffcanvasTitle,
  CProgress,
  CProgressBar,
  CTable,
  CTableBody,
  CTableDataCell,
  CTableHeaderCell,
  CTableRow,
  CTooltip,
} from '@coreui/react'
import CIcon from '@coreui/icons-react'
import { cilInfo } from '@coreui/icons'
import RecipeDetails from 'src/views/recipes/RecipeDetails'
import RecipeModel from 'src/views/recipes/RecipeModel'
import NoImageSrc from 'src/assets/recipe-no-image.png'

const RecipeSearchCard = (props) => {
  const [visibleDetails, setVisibleDetails] = useState(false)
  const [imageError, setImageError] = useState(false)
  const { model, ...rest } = props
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
      {imageError ? (
        <CCardImage orientation="top" src={NoImageSrc} />
      ) : (
        <CCardImage orientation="top" src={model.image} onError={() => setImageError(true)} />
      )}
      <CCardBody className="pb-0">
        <CCardTitle className="text-truncate-2" style={{ height: '2lh' }} as="h6">
          {model.title}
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
            <CTableHeaderCell scope="row">
              <span className="me-1">Calculated</span>
              <CTooltip content="Calculated Calories: per assigmnent should show calories summing calories from ingredients">
                <CIcon icon={cilInfo} className="text-info" />
              </CTooltip>
            </CTableHeaderCell>
            <CTableDataCell>{model.calculatedCalories}</CTableDataCell>
            <CTableDataCell>kcal</CTableDataCell>
          </CTableRow>
          <CTableRow>
            <CTableHeaderCell scope="row">Rating</CTableHeaderCell>
            <CTableDataCell colSpan={2}>
              {model.rating > 5 ? (
                <CProgress
                  color={ratingColor(model.rating)}
                  value={model.rating}
                  progressBarClassName="overflow-visible"
                >
                  <CProgressBar>{Math.round(model.rating)}%</CProgressBar>
                </CProgress>
              ) : (
                '---'
              )}
            </CTableDataCell>
          </CTableRow>
        </CTableBody>
      </CTable>
      <CCardFooter className="d-grid">
        <CButton
          color="primary"
          variant="ghost"
          className="fw-medium"
          onClick={() => setVisibleDetails(true)}
        >
          Recipe Details
        </CButton>
        <COffcanvas
          placement="start"
          visible={visibleDetails}
          onHide={() => setVisibleDetails(false)}
        >
          <COffcanvasHeader>
            <COffcanvasTitle>Recipe Details</COffcanvasTitle>
            <CCloseButton className="text-reset" onClick={() => setVisibleDetails(false)} />
          </COffcanvasHeader>
          <COffcanvasBody>
            <RecipeDetails model={model}></RecipeDetails>
          </COffcanvasBody>
        </COffcanvas>{' '}
      </CCardFooter>
    </CCard>
  )
}

RecipeSearchCard.propTypes = {
  model: RecipeModel,
}

export default RecipeSearchCard
