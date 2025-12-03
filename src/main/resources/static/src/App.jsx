import React, { useEffect, useState } from 'react'
import { BrowserRouter as Router, Routes, Route, Navigate } from 'react-router-dom'
import Navbar from './components/Navbar'
import EngineerPage from './pages/EngineerPage'
import ArtistPage from './pages/ArtistPage'
import PyrotechPage from './pages/PyrotechPage'
import { ToastProvider } from './context/ToastContext'

function App() {
  const [user, setUser] = useState(null)
  const [loading, setLoading] = useState(true)

  // Проверяем, не находимся ли мы уже на странице логина
  const currentPath = window.location.pathname
  const isLoginPage = currentPath === '/login.html' || currentPath === '/login' || currentPath.startsWith('/login.html')

  useEffect(() => {
    // Если мы на странице логина, не загружаем приложение
    if (isLoginPage) {
      setLoading(false)
      // Не выполняем проверку авторизации для страницы логина
      return
    }

    // Проверяем авторизацию при загрузке приложения
    fetch('/api/auth/user', {
      credentials: 'include'
    })
      .then(response => {
        if (response.ok) {
          return response.json()
        }
        // Если получили 401 или другую ошибку, значит не авторизован
        if (response.status === 401 || response.status === 403) {
          return { authenticated: false }
        }
        throw new Error('Not authenticated')
      })
      .then(data => {
        if (data && data.authenticated) {
          setUser(data)
        } else {
          // Перенаправляем на страницу логина, если не авторизован
          // Используем replace вместо href, чтобы избежать циклов и не добавлять в историю
          if (!isLoginPage) {
            window.location.replace('/login.html')
          }
        }
      })
      .catch(error => {
        console.error('Ошибка проверки авторизации:', error)
        // Используем replace вместо href, чтобы избежать циклов
        if (!isLoginPage) {
          window.location.replace('/login.html')
        } else {
          setLoading(false)
        }
      })
      .finally(() => {
        // Не меняем loading, если мы на странице логина
        if (!isLoginPage) {
          setLoading(false)
        }
      })
  }, [isLoginPage])

  // Определяем роль пользователя из authorities
  const getUserRole = () => {
    if (!user || !user.authorities) return null
    const authorities = user.authorities || []
    if (authorities.some(a => a === 'ROLE_ENGINEER')) return 'ENGINEER'
    if (authorities.some(a => a === 'ROLE_ARTIST')) return 'ARTIST'
    if (authorities.some(a => a === 'ROLE_PYROTECH')) return 'PYROTECH'
    return null
  }

  const userRole = getUserRole()

  // Если мы на странице логина, не рендерим приложение
  if (isLoginPage) {
    return null // Страница логина отображается напрямую через login.html
  }

  if (loading) {
    return (
      <div style={{ display: 'flex', justifyContent: 'center', alignItems: 'center', height: '100vh' }}>
        <p>Загрузка...</p>
      </div>
    )
  }

  if (!user || !userRole) {
    return null // Редирект на логин уже выполнен или выполняется
  }

  // Определяем дефолтный маршрут в зависимости от роли
  const getDefaultRoute = () => {
    if (userRole === 'ENGINEER') return '/engineer'
    if (userRole === 'ARTIST') return '/artist'
    if (userRole === 'PYROTECH') return '/pyrotech'
    return '/login.html'
  }

  return (
    <ToastProvider>
      <Router>
        <div className="App">
          <Navbar userRole={userRole} username={user.username} />
          <Routes>
            <Route path="/" element={<Navigate to={getDefaultRoute()} replace />} />
            <Route path="/engineer" element={userRole === 'ENGINEER' ? <EngineerPage /> : <Navigate to={getDefaultRoute()} replace />} />
            <Route path="/artist" element={userRole === 'ARTIST' ? <ArtistPage /> : <Navigate to={getDefaultRoute()} replace />} />
            <Route path="/pyrotech" element={userRole === 'PYROTECH' ? <PyrotechPage /> : <Navigate to={getDefaultRoute()} replace />} />
          </Routes>
        </div>
      </Router>
    </ToastProvider>
  )
}

export default App

