import React from 'react'
import { Link, useLocation } from 'react-router-dom'
import { executionApi, serialPortApi } from '../services/api'
import './Navbar.css'

function Navbar({ userRole, username }) {
  const location = useLocation()

  const isActive = (path) => location.pathname === path

  const handleLogout = async () => {
    // Для пиротехника выполняем очистку перед логаутом
    if (userRole === 'PYROTECH') {
      try {
        // Получаем текущую программу из localStorage (если есть)
        const currentProgramId = localStorage.getItem('currentProgramId')
        const isRunning = localStorage.getItem('isRunning') === 'true'
        
        // Останавливаем текущую программу, если она запущена
        if (currentProgramId && isRunning) {
          try {
            await executionApi.stopProgram(parseInt(currentProgramId), 'operator')
          } catch (error) {
            console.warn('Ошибка при остановке программы при логауте:', error)
          }
        }
        
        // Останавливаем все опросы телеметрии
        try {
          await executionApi.cleanup()
        } catch (error) {
          console.warn('Ошибка при cleanup опросов при логауте:', error)
        }
        
        // Разрываем соединение с мостом
        try {
          await serialPortApi.disconnect()
        } catch (error) {
          console.warn('Ошибка при разрыве соединения с мостом:', error)
        }
        
        // Очищаем localStorage
        localStorage.removeItem('currentProgramId')
        localStorage.removeItem('isRunning')
      } catch (error) {
        console.error('Ошибка при очистке перед логаутом:', error)
        // Продолжаем логаут даже при ошибке очистки
      }
    }
    
    // Выполняем логаут
    fetch('/api/auth/logout', {
      method: 'POST',
      credentials: 'include'
    })
      .then(() => {
        window.location.href = '/login.html?logout=true'
      })
      .catch(error => {
        console.error('Ошибка выхода:', error)
        window.location.href = '/login.html'
      })
  }

  return (
    <nav className="navbar">
      <div className="navbar-container">
        <div className="navbar-brand">
          <h1>Управление пусковыми блоками</h1>
        </div>
        <div className="navbar-links">
          {userRole === 'ENGINEER' && (
            <Link 
              to="/engineer" 
              className={isActive('/engineer') ? 'active' : ''}
            >
              Инженер
            </Link>
          )}
          {userRole === 'ARTIST' && (
            <Link 
              to="/artist" 
              className={isActive('/artist') ? 'active' : ''}
            >
              Художник
            </Link>
          )}
          {userRole === 'PYROTECH' && (
            <Link 
              to="/pyrotech" 
              className={isActive('/pyrotech') ? 'active' : ''}
            >
              Пиротехник
            </Link>
          )}
          {username && (
            <div className="navbar-user">
              <span className="username">{username}</span>
              <button onClick={handleLogout} className="logout-button">
                Выход
              </button>
            </div>
          )}
        </div>
      </div>
    </nav>
  )
}

export default Navbar

