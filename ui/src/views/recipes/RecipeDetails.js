import React, { useState } from 'react'
import {
  CCard,
  CCardBody,
  CCardHeader,
  CCardImage,
  CCardTitle,
  CTable,
  CTableBody,
  CTableDataCell,
  CTableHeaderCell,
  CTableRow,
  CTooltip,
} from '@coreui/react'
import RecipeModel from 'src/views/recipes/RecipeModel'
import NoImageSrc from 'src/assets/recipe-no-image.png'
import CIcon from '@coreui/icons-react'
import { cilCheckCircle, cilInfo, cilXCircle } from '@coreui/icons'

const RecipeDetails = (props) => {
  const [imageError, setImageError] = useState(false)
  const { model, ...rest } = props

  const sortedNutrition = (arr) => {
    arr.sort((n1, n2) => n1.name.localeCompare(n2.name))
    return arr
  }

  return (
    <>
      <CCard>
        {imageError ? (
          <CCardImage orientation="top" src={NoImageSrc} />
        ) : (
          <CCardImage orientation="top" src={model.image} onError={() => setImageError(true)} />
        )}
        <CCardBody className="pb-0">
          <CCardTitle>{model.title}</CCardTitle>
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
              <CTableDataCell colSpan={2}>{Math.round(model.rating)}%</CTableDataCell>
            </CTableRow>
            <CTableRow>
              <CTableHeaderCell scope="row">Preparation Time</CTableHeaderCell>
              <CTableDataCell>{model.preparationMinutes ?? '-'}</CTableDataCell>
              <CTableDataCell>Minutes</CTableDataCell>
            </CTableRow>
            <CTableRow>
              <CTableHeaderCell scope="row">Cooking Time</CTableHeaderCell>
              <CTableDataCell>{model.cookingMinutes ?? '-'}</CTableDataCell>
              <CTableDataCell>Minutes</CTableDataCell>
            </CTableRow>
            <CTableRow>
              <CTableHeaderCell scope="row">Ready In</CTableHeaderCell>
              <CTableDataCell>{model.readyInMinutes ?? '-'}</CTableDataCell>
              <CTableDataCell>Minutes</CTableDataCell>
            </CTableRow>
            <CTableRow>
              <CTableHeaderCell scope="row">Gluten Free</CTableHeaderCell>
              <CTableDataCell colSpan={2}>
                {model.glutenFree ? (
                  <CIcon icon={cilCheckCircle} className="text-success" size="xl" />
                ) : (
                  <CIcon icon={cilXCircle} className="text-danger" size="xl" />
                )}
              </CTableDataCell>
            </CTableRow>
          </CTableBody>
        </CTable>
        <CCardHeader as="h6">Ingredients</CCardHeader>
        <CTable className="mb-0">
          <CTableBody>
            {sortedNutrition(model.nutrition.ingredients).map((ingredient, index) => {
              return (
                <CTableRow key={index} className="text-capitalize">
                  <CTableHeaderCell scope="row">{ingredient.name}</CTableHeaderCell>
                  <CTableDataCell colSpan={ingredient.unit ? 1 : 2}>
                    {ingredient.amount}
                  </CTableDataCell>
                  <CTableDataCell>{ingredient.unit}</CTableDataCell>
                </CTableRow>
              )
            })}
          </CTableBody>
        </CTable>
        <CCardHeader as="h6">Nutrient</CCardHeader>
        <CTable className="mb-0">
          <CTableBody>
            {sortedNutrition(model.nutrition.nutrients).map((nutrient, index) => {
              return (
                <CTableRow key={index} className="text-capitalize">
                  <CTableHeaderCell scope="row">{nutrient.name}</CTableHeaderCell>
                  <CTableDataCell colSpan={nutrient.unit ? 1 : 2}>{nutrient.amount}</CTableDataCell>
                  <CTableDataCell>{nutrient.unit}</CTableDataCell>
                </CTableRow>
              )
            })}
          </CTableBody>
        </CTable>
      </CCard>
    </>
  )
}

RecipeDetails.propTypes = {
  model: RecipeModel,
}

export default RecipeDetails
