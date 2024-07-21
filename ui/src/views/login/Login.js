import React, { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import {
  CButton,
  CCard,
  CCardBody,
  CCardGroup,
  CCol,
  CContainer,
  CForm,
  CFormInput,
  CInputGroup,
  CInputGroupText,
  CPopover,
  CRow,
} from '@coreui/react'
import CIcon from '@coreui/icons-react'
import { cilLockLocked, cilUser } from '@coreui/icons'
import { fetchJoke } from 'src/services/apiService'
import { userLogin } from 'src/services/authService'

const Login = () => {
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [smileMessage, setSmileMessage] = useState({ __html: '' })
  const navigate = useNavigate()

  const validPassword = () => !!password && password.length >= 6
  const validUsername = () => !!username && username.length >= 6
  const isValid = () => {
    return validPassword() && validUsername()
  }

  const login = async () => {
    const user = await userLogin(username, password)
    console.info('User logged-in YAY', user)
    navigate('/recipes', { replace: true })
  }

  const fetchJokeMessage = async () => {
    try {
      const result = await fetchJoke()
      setSmileMessage({ __html: result.replaceAll('\n', '<br /><br />') })
    } catch (error) {
      console.error('Error fetching data:', error)
    }
  }

  useEffect(() => {
    fetchJokeMessage()
  }, [])

  return (
    <div className="bg-body-tertiary min-vh-100 d-flex flex-row align-items-start align-items-sm-center">
      <CContainer sm={true}>
        <CRow className="justify-content-center">
          <CCol sm={12} lg={10}>
            <CCardGroup>
              <CCard className="p-4 flex-row align-items-center">
                <CCardBody>
                  <CForm onSubmit={login}>
                    <h1>Login</h1>
                    <p className="text-body-secondary">Sign In to your account</p>
                    <CInputGroup className="mb-3">
                      <CInputGroupText>
                        <CIcon icon={cilUser} />
                      </CInputGroupText>
                      <CFormInput
                        value={username}
                        onChange={(e) => setUsername(e.target.value)}
                        placeholder="Username"
                        autoComplete="username"
                        minLength={6}
                        feedbackInvalid="Please provide a valid username (demo hint: it should be at least 6 characters long)."
                        required
                      />
                    </CInputGroup>
                    <CInputGroup className="mb-4">
                      <CInputGroupText>
                        <CIcon icon={cilLockLocked} />
                      </CInputGroupText>
                      <CFormInput
                        value={password}
                        onChange={(e) => setPassword(e.target.value)}
                        type="password"
                        placeholder="Password"
                        autoComplete="current-password"
                        minLength={6}
                        feedbackInvalid="Please provide a valid password (demo hint: it should be at least 6 characters long)."
                        required
                      />
                    </CInputGroup>
                    <CRow>
                      <CCol xs={6}>
                        <CButton
                          color="primary"
                          className="px-4"
                          disabled={!isValid()}
                          type="submit"
                        >
                          Login
                        </CButton>
                      </CCol>
                      <CCol xs={6} className="text-right">
                        <CPopover
                          trigger="hover"
                          title="Guess what!"
                          content="There is no need to provide any username/password, this is just a mock, just type anything :)"
                          placement="top"
                        >
                          <CButton color="link" className="px-0">
                            Forgot password?
                          </CButton>
                        </CPopover>
                      </CCol>
                    </CRow>
                  </CForm>
                </CCardBody>
              </CCard>
              <CCard className="text-white bg-primary py-5 navbar-nav-scroll">
                <CCardBody className="text-center">
                  <div>
                    <h4>Smile 😊</h4>
                    <br />
                    <p dangerouslySetInnerHTML={smileMessage} className="text-start mb-0"></p>
                  </div>
                </CCardBody>
              </CCard>
            </CCardGroup>
          </CCol>
        </CRow>
      </CContainer>
    </div>
  )
}

export default Login
