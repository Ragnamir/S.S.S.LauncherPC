import React, { useState, useEffect } from 'react'
import { serialPortApi } from '../services/api'
import { useToast } from '../context/ToastContext'
import './SerialPortStatus.css'

function SerialPortStatus() {
  const [ports, setPorts] = useState([])
  const [status, setStatus] = useState(null)
  const [selectedPort, setSelectedPort] = useState('')
  const [isLoading, setIsLoading] = useState(false)
  const [isRefreshing, setIsRefreshing] = useState(false)
  const { showToast } = useToast()

  useEffect(() => {
    loadStatus()
    loadPorts()
    // Обновляем статус каждые 2 секунды
    const interval = setInterval(() => {
      loadStatus()
    }, 2000)
    return () => clearInterval(interval)
  }, [])

  const loadStatus = async () => {
    try {
      const data = await serialPortApi.getStatus()
      setStatus(data)
      // Обновляем selectedPort в зависимости от состояния подключения
      if (data.connected && data.portName) {
        // Если подключен, устанавливаем selectedPort на подключенный порт
        if (!selectedPort || data.portName !== selectedPort) {
          setSelectedPort(data.portName)
        }
      }
      // Если отключен, не изменяем selectedPort автоматически - он будет очищен при явном отключении
    } catch (error) {
      console.error('Ошибка загрузки статуса порта:', error)
      // Устанавливаем статус как отключенный при ошибке
      setStatus({ connected: false, portName: '', baudRate: 0, isRunning: false })
    }
  }

  const loadPorts = async () => {
    try {
      setIsRefreshing(true)
      const data = await serialPortApi.getAvailablePorts()
      setPorts(data)
    } catch (error) {
      showToast(`Ошибка загрузки портов: ${error.message}`, 'error')
    } finally {
      setIsRefreshing(false)
    }
  }

  const handleConnect = async () => {
    if (!selectedPort) {
      showToast('Выберите порт', 'error')
      return
    }

    setIsLoading(true)
    try {
      const newStatus = await serialPortApi.connect(selectedPort, null)
      setStatus(newStatus)
      if (newStatus.connected) {
        showToast(`Подключено к порту ${selectedPort}`, 'success')
      } else {
        showToast(`Не удалось подключиться к порту ${selectedPort}`, 'error')
      }
    } catch (error) {
      const errorMessage = error.message || 'Неизвестная ошибка'
      showToast(`Ошибка подключения: ${errorMessage}`, 'error')
      // Обновляем статус после ошибки
      await loadStatus()
    } finally {
      setIsLoading(false)
    }
  }

  const handleDisconnect = async () => {
    setIsLoading(true)
    try {
      const newStatus = await serialPortApi.disconnect()
      setStatus(newStatus)
      setSelectedPort('')
      if (!newStatus.connected) {
        showToast('Отключено от порта', 'success')
      } else {
        showToast('Не удалось отключиться от порта', 'error')
      }
    } catch (error) {
      const errorMessage = error.message || 'Неизвестная ошибка'
      showToast(`Ошибка отключения: ${errorMessage}`, 'error')
      // Обновляем статус после ошибки
      await loadStatus()
    } finally {
      setIsLoading(false)
    }
  }

  const getStatusColor = () => {
    if (!status) return 'gray'
    return status.connected ? 'green' : 'red'
  }

  const getStatusText = () => {
    if (!status) return 'Неизвестно'
    return status.connected ? 'Подключено' : 'Отключено'
  }

  return (
    <div className="serial-port-status">
      <div className="serial-port-header">
        <h3>Состояние моста</h3>
        <button 
          className="refresh-btn" 
          onClick={loadPorts}
          disabled={isRefreshing}
          title="Обновить список портов"
        >
          ↻
        </button>
      </div>
      
      <div className="serial-port-info">
        <div className="status-indicator">
          <span 
            className={`status-dot status-${getStatusColor()}`}
            title={status ? `Порт: ${status.portName || 'не выбран'}, Скорость: ${status.baudRate}` : ''}
          ></span>
          <span className="status-text">{getStatusText()}</span>
        </div>
        
        {status && status.portName && (
          <div className="port-details">
            <div className="port-detail-item">
              <span className="port-label">Порт:</span>
              <span className="port-value">{status.portName}</span>
            </div>
            <div className="port-detail-item">
              <span className="port-label">Скорость:</span>
              <span className="port-value">{status.baudRate} бод</span>
            </div>
          </div>
        )}
      </div>

      <div className="serial-port-controls">
        <select
          className="port-select"
          value={selectedPort}
          onChange={(e) => setSelectedPort(e.target.value)}
          disabled={isLoading || (status && status.connected)}
        >
          <option value="">Выберите порт</option>
          {ports.map((port) => (
            <option key={port.portName} value={port.portName}>
              {port.portName} {port.description ? `- ${port.description}` : ''}
              {port.isOpen ? ' (используется)' : ''}
            </option>
          ))}
        </select>
        
        {status && status.connected ? (
          <button
            className="disconnect-btn"
            onClick={handleDisconnect}
            disabled={isLoading}
          >
            {isLoading ? 'Отключение...' : 'Отключиться'}
          </button>
        ) : (
          <button
            className="connect-btn"
            onClick={handleConnect}
            disabled={isLoading || !selectedPort}
          >
            {isLoading ? 'Подключение...' : 'Подключиться'}
          </button>
        )}
      </div>
    </div>
  )
}

export default SerialPortStatus

