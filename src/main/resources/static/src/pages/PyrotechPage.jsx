import React, { useState, useEffect, useMemo, useRef } from 'react'
import { programApi, launcherApi, executionApi, telemetryApi, serialPortApi } from '../services/api'
import { useToast } from '../context/ToastContext'
import ChannelMatrix from '../components/ChannelMatrix'
import ProgramControl from '../components/ProgramControl'
import TelemetryPanel from '../components/TelemetryPanel'
import EmergencyStop from '../components/EmergencyStop'
import SerialPortStatus from '../components/SerialPortStatus'
import './PyrotechPage.css'

const hasProbe = (channels, channelIndex) => {
  if (!channels || !Array.isArray(channels)) return false
  const byteIndex = Math.floor(channelIndex / 8)
  const bitIndex = channelIndex % 8
  if (channels[byteIndex] === undefined || channels[byteIndex] === null) return false
  return ((channels[byteIndex] >> bitIndex) & 1) !== 0
}

const formatOffsetTime = (offsetMillis) => {
  if (offsetMillis === null || offsetMillis === undefined) return '—'
  const minutes = Math.floor(offsetMillis / 60000)
  const seconds = Math.floor((offsetMillis % 60000) / 1000)
  const milliseconds = offsetMillis % 1000
  const mm = minutes.toString().padStart(2, '0')
  const ss = seconds.toString().padStart(2, '0')
  const mmm = milliseconds.toString().padStart(3, '0')
  return `${mm}:${ss}.${mmm}`
}

function PyrotechPage() {
  const [programs, setPrograms] = useState([])
  const [launchers, setLaunchers] = useState([])
  const [selectedProgram, setSelectedProgram] = useState(null)
  const [programLauncherIds, setProgramLauncherIds] = useState(new Set())
  const [telemetry, setTelemetry] = useState({})
  const [isRunning, setIsRunning] = useState(false)
  const [currentProgramId, setCurrentProgramId] = useState(null)
  const [isReadyConfirmed, setIsReadyConfirmed] = useState(false)
  const [isBridgeConnected, setIsBridgeConnected] = useState(false)
  const [programStartTime, setProgramStartTime] = useState(null)
  const [currentTime, setCurrentTime] = useState(Date.now())
  const launchQueueListRef = useRef(null)
  const { showToast } = useToast()

  useEffect(() => {
    loadPrograms()
    loadLaunchers()
    const unsubscribe = subscribeTelemetry()
    checkBridgeStatus()
    // Проверяем статус моста каждые 2 секунды
    const statusInterval = setInterval(() => {
      checkBridgeStatus()
    }, 2000)
    return () => {
      if (typeof unsubscribe === 'function') {
        unsubscribe()
      }
      clearInterval(statusInterval)
    }
  }, [])
  
  // Cleanup при размонтировании компонента
  useEffect(() => {
    return () => {
      const cleanupOnUnmount = async () => {
        try {
          // Получаем текущую программу из localStorage
          const savedProgramId = localStorage.getItem('currentProgramId')
          const savedIsRunning = localStorage.getItem('isRunning') === 'true'

          // Останавливаем текущую программу, если она запущена
          if (savedProgramId && savedIsRunning) {
            try {
              await executionApi.stopProgram(parseInt(savedProgramId, 10), 'operator')
            } catch (error) {
              console.error('Ошибка при остановке программы при cleanup:', error)
            }
          }

          // Останавливаем опрос телеметрии для выбранной программы
          if (selectedProgram?.id) {
            try {
              await stopTelemetryPollingForProgram(selectedProgram.id)
            } catch (error) {
              console.error('Ошибка при остановке опроса телеметрии при cleanup:', error)
            }
          }

          // Останавливаем все опросы телеметрии
          try {
            await executionApi.cleanup()
          } catch (error) {
            console.error('Ошибка при cleanup опросов:', error)
          }

          // Разрываем соединение с мостом
          try {
            await serialPortApi.disconnect()
          } catch (error) {
            console.error('Ошибка при разрыве соединения с мостом при cleanup:', error)
          }
        } catch (error) {
          console.error('Ошибка при cleanup:', error)
        }
      }
      cleanupOnUnmount()
    }
  }, [])

  useEffect(() => {
    if (!isBridgeConnected) {
      const resetStateOnDisconnect = async () => {
        if (isReadyConfirmed) {
          setIsReadyConfirmed(false)
        }

        if (isRunning || currentProgramId) {
          setIsRunning(false)
          setCurrentProgramId(null)
          setProgramStartTime(null)
          localStorage.removeItem('currentProgramId')
          localStorage.removeItem('isRunning')
        }

        if (selectedProgram?.id) {
          try {
            await stopTelemetryPollingForProgram(selectedProgram.id)
          } catch (error) {
            console.error('Ошибка остановки опроса при отключении моста:', error)
          }
        }

        setSelectedProgram(null)
        setProgramLauncherIds(new Set())
        setTelemetry({})
        setProgramStartTime(null)
      }

      resetStateOnDisconnect()
    }
  }, [isBridgeConnected, currentProgramId, isRunning, isReadyConfirmed, selectedProgram])

  // Фильтруем пускалки по выбранной программе
  const programLaunchers = useMemo(() => {
    if (!selectedProgram || programLauncherIds.size === 0) {
      return []
    }
    return launchers.filter(launcher => programLauncherIds.has(launcher.id))
  }, [launchers, selectedProgram, programLauncherIds])

  // Загружаем программу с шагами при выборе
  useEffect(() => {
    if (!selectedProgram) {
      setProgramLauncherIds(new Set())
      return
    }
    
    const programId = selectedProgram.id
    let cancelled = false
    
    // Загружаем полную информацию о программе и список ID пускалок, затем запускаем опрос
    const initProgram = async () => {
      try {
        // Загружаем полную информацию о программе (со шагами)
        const program = await programApi.getById(programId)
        if (cancelled) return
        
        // Загружаем список ID пускалок программы
        const launcherIds = await executionApi.getProgramLaunchers(programId)
        if (cancelled) return
        
        setSelectedProgram(program)
        setProgramLauncherIds(new Set(launcherIds))
        await startTelemetryPollingForProgram(programId)
      } catch (error) {
        if (!cancelled) {
          showToast(`Ошибка инициализации программы: ${error.message}`, 'error')
        }
      }
    }
    
    initProgram()
    
    return () => {
      cancelled = true
      // Cleanup: останавливаем опрос при изменении или размонтировании
      stopTelemetryPollingForProgram(programId).catch(err => {
        console.error('Ошибка при остановке опроса телеметрии:', err)
      })
    }
  }, [selectedProgram?.id])

  const loadPrograms = async () => {
    try {
      const data = await programApi.getAll()
      setPrograms(data)
    } catch (error) {
      showToast(`Ошибка загрузки программ: ${error.message}`, 'error')
    }
  }

  const loadLaunchers = async () => {
    try {
      const data = await launcherApi.getAll()
      setLaunchers(data)
    } catch (error) {
      showToast(`Ошибка загрузки пускалок: ${error.message}`, 'error')
    }
  }

  const checkBridgeStatus = async () => {
    try {
      const status = await serialPortApi.getStatus()
      setIsBridgeConnected(status?.connected || false)
    } catch (error) {
      console.error('Ошибка проверки статуса моста:', error)
      setIsBridgeConnected(false)
    }
  }

  const subscribeTelemetry = () => {
    const unsubscribe = telemetryApi.subscribe((data) => {
      setTelemetry(prev => ({
        ...prev,
        [data.launcherId]: data,
      }))
    })
    return unsubscribe
  }

  const startTelemetryPollingForProgram = async (programId) => {
    try {
      await executionApi.startTelemetryPolling(programId)
    } catch (error) {
      showToast(`Ошибка запуска опроса телеметрии: ${error.message}`, 'error')
    }
  }

  const stopTelemetryPollingForProgram = async (programId) => {
    if (!programId) return
    try {
      await executionApi.stopTelemetryPolling(programId)
    } catch (error) {
      showToast(`Ошибка остановки опроса телеметрии: ${error.message}`, 'error')
    }
  }

  const readinessInfo = useMemo(() => {
    if (!selectedProgram) {
      return { status: 'idle', message: 'Выберите программу для оценки прозвонки', issues: [] }
    }

    if (!selectedProgram.steps || selectedProgram.steps.length === 0) {
      return { status: 'idle', message: 'В программе нет шагов', issues: [] }
    }

    const launcherNameCache = new Map()
    const issuesByLauncher = new Map()

    const getLauncherName = (launcherId) => {
      if (launcherNameCache.has(launcherId)) {
        return launcherNameCache.get(launcherId)
      }
      const launcher = launchers.find(l => l.id === launcherId)
      const name = launcher ? launcher.name : `Пускалка ${launcherId}`
      launcherNameCache.set(launcherId, name)
      return name
    }

    const ensureIssueEntry = (launcherId) => {
      if (!issuesByLauncher.has(launcherId)) {
        issuesByLauncher.set(launcherId, {
          launcherId,
          launcherName: getLauncherName(launcherId),
          missingChannels: new Set(),
          connectionLost: false,
        })
      }
      return issuesByLauncher.get(launcherId)
    }

    selectedProgram.steps.forEach(step => {
      const tel = telemetry[step.launcherId] || telemetry[String(step.launcherId)] || telemetry[Number(step.launcherId)]
      const issue = ensureIssueEntry(step.launcherId)

      if (!tel || !tel.connectionOk) {
        issue.connectionLost = true
        return
      }

      if (!hasProbe(tel.channels, step.channelIndex)) {
        issue.missingChannels.add(step.channelIndex)
      }
    })

    const issues = Array.from(issuesByLauncher.values())
      .map(issue => ({
        ...issue,
        missingChannels: Array.from(issue.missingChannels).sort((a, b) => a - b),
      }))
      .filter(issue => issue.connectionLost || issue.missingChannels.length > 0)

    if (issues.length === 0) {
      return { status: 'ok', message: 'Все каналы в программе прозваниваются', issues: [] }
    }

    return {
      status: 'error',
      message: 'Обнаружены проблемы прозвонки',
      issues,
    }
  }, [selectedProgram, telemetry, launchers])

  const launchQueue = useMemo(() => {
    if (!selectedProgram?.steps || selectedProgram.steps.length === 0) {
      return []
    }

    const sortedSteps = [...selectedProgram.steps].sort((a, b) => (a.offsetMillis ?? 0) - (b.offsetMillis ?? 0))
    return sortedSteps.map(step => {
      const launcher = launchers.find(l => l.id === step.launcherId)
      return {
        id: step.id ?? `${step.launcherId}-${step.channelIndex}-${step.offsetMillis}`,
        stepId: step.id,
        offsetMillis: step.offsetMillis ?? 0,
        time: formatOffsetTime(step.offsetMillis),
        launcherId: step.launcherId,
        launcherName: launcher?.name || `Пускалка ${step.launcherId}`,
        channelIndex: step.channelIndex,
        comment: step.label?.trim(),
      }
    })
  }, [selectedProgram?.steps, launchers])

  // Вычисляем следующий пункт для запуска
  const nextLaunchItemIndex = useMemo(() => {
    if (!launchQueue.length || !selectedProgram) {
      return null
    }

    // Если программа не запущена, но выбрана, выделяем первый пункт
    if (!isRunning || !programStartTime) {
      return 0
    }

    const elapsedTime = currentTime - programStartTime

    // Находим первый пункт, который еще не был выполнен
    for (let i = 0; i < launchQueue.length; i++) {
      if (launchQueue[i].offsetMillis > elapsedTime) {
        return i
      }
    }

    // Если все пункты прошли, возвращаем null
    return null
  }, [isRunning, programStartTime, currentTime, launchQueue, selectedProgram])

  // Прокручиваем к следующему пункту при его изменении
  useEffect(() => {
    if (nextLaunchItemIndex === null || !launchQueueListRef.current) {
      return
    }

    const listElement = launchQueueListRef.current
    const items = listElement.querySelectorAll('.launch-queue-item')
    if (items[nextLaunchItemIndex]) {
      items[nextLaunchItemIndex].scrollIntoView({
        behavior: 'smooth',
        block: 'nearest',
      })
    }
  }, [nextLaunchItemIndex, launchQueue])

  // Обновляем текущее время во время выполнения программы
  useEffect(() => {
    if (!isRunning || !programStartTime) {
      return
    }

    const interval = setInterval(() => {
      setCurrentTime(Date.now())
    }, 100) // Обновляем каждые 100мс для плавности

    return () => {
      clearInterval(interval)
    }
  }, [isRunning, programStartTime])

  useEffect(() => {
    setIsReadyConfirmed(false)
    // Сбрасываем состояние времени при смене программы
    if (!isRunning) {
      setProgramStartTime(null)
    }
  }, [selectedProgram?.id, isRunning])

  const formatIssues = (issues) => {
    if (!issues.length) return 'Нет данных по прозвонке'
    return issues.map(issue => {
      const parts = []
      if (issue.connectionLost) {
        parts.push('нет связи')
      }
      if (issue.missingChannels.length) {
        parts.push(`каналы: ${issue.missingChannels.join(', ')}`)
      }
      return `${issue.launcherName} (${parts.join(', ')})`
    }).join('; ')
  }

  const handleReadyProgram = () => {
    if (!selectedProgram || isRunning) {
      return
    }

    const nextReadyState = !isReadyConfirmed
    setIsReadyConfirmed(nextReadyState)
    
    if (nextReadyState) {
      if (readinessInfo.status === 'ok') {
        showToast('Все каналы подтверждены, можно запускать', 'success')
      } else {
        showToast(`ВНИМАНИЕ: Неполная прозвонка: ${formatIssues(readinessInfo.issues)}`, 'warning')
      }
    } else {
      showToast('Готовность снята. Выбор программы снова доступен.', 'info')
    }
  }

  const handleStartProgram = async (programId) => {
    if (!isReadyConfirmed) {
      showToast('Нажмите "Готов" после проверки прозвонки', 'warning')
      return
    }

    try {
      await executionApi.startProgram(programId, 'operator')
      const startTime = Date.now()
      setCurrentProgramId(programId)
      setIsRunning(true)
      setProgramStartTime(startTime)
      setCurrentTime(startTime)
      setIsReadyConfirmed(false)
      // Сохраняем в localStorage для cleanup при логауте
      localStorage.setItem('currentProgramId', programId.toString())
      localStorage.setItem('isRunning', 'true')
      showToast('Программа запущена', 'success')
    } catch (error) {
      showToast(`Ошибка запуска: ${error.message}`, 'error')
    }
  }

  const handleStopProgram = async () => {
    if (!currentProgramId) return
    
    try {
      await executionApi.stopProgram(currentProgramId, 'operator')
      setIsRunning(false)
      setCurrentProgramId(null)
      setProgramStartTime(null)
      setIsReadyConfirmed(false)
      // Очищаем localStorage
      localStorage.removeItem('currentProgramId')
      localStorage.removeItem('isRunning')
      showToast('Программа остановлена', 'success')
    } catch (error) {
      showToast(`Ошибка остановки: ${error.message}`, 'error')
    }
  }

  const handleEmergencyStop = async () => {
    if (!currentProgramId) return
    
    try {
      await executionApi.emergencyStop(currentProgramId, 'operator')
      setIsRunning(false)
      setCurrentProgramId(null)
      setProgramStartTime(null)
      setIsReadyConfirmed(false)
      // Очищаем localStorage
      localStorage.removeItem('currentProgramId')
      localStorage.removeItem('isRunning')
      showToast('ЭКСТРЕННАЯ ОСТАНОВКА!', 'error')
    } catch (error) {
      showToast(`Ошибка экстренной остановки: ${error.message}`, 'error')
    }
  }

  return (
    <div className="pyrotech-page">
      <div className="container">
        <SerialPortStatus />
        
        <div className="pyrotech-header">
          <h2>Панель управления</h2>
          <ProgramControl
            programs={programs}
            selectedProgram={selectedProgram}
            isRunning={isRunning}
            isReadyConfirmed={isReadyConfirmed}
            isBridgeConnected={isBridgeConnected}
            onSelectProgram={setSelectedProgram}
            onReadyProgram={handleReadyProgram}
            onStartProgram={handleStartProgram}
            onStopProgram={handleStopProgram}
          />
        </div>

        <div className={`readiness-indicator card ${readinessInfo.status}`}>
          <div className="indicator-text">{readinessInfo.message}</div>
          {readinessInfo.status === 'error' && (
            <div className="indicator-details">
              {readinessInfo.issues.map(issue => (
                <div key={issue.launcherId}>
                  <strong>{issue.launcherName}:</strong>{' '}
                  {issue.connectionLost ? 'нет связи' : null}
                  {issue.connectionLost && issue.missingChannels.length ? ', ' : ''}
                  {issue.missingChannels.length ? `каналы ${issue.missingChannels.join(', ')}` : null}
                </div>
              ))}
            </div>
          )}
        </div>

        {selectedProgram ? (
          <div className="pyrotech-content">
            <div className="left-panel">
              <TelemetryPanel
                launchers={programLaunchers}
                telemetry={telemetry}
              />
            </div>

            <div className="right-panel">
              <div className="channel-matrix-container card">
                <ChannelMatrix
                  launchers={programLaunchers}
                  program={selectedProgram}
                  telemetry={telemetry}
                />
              </div>

              <div className="launch-queue card">
                <div className="launch-queue-header">
                  <h3>Очередь запусков</h3>
                  <span>{launchQueue.length} шагов</span>
                </div>
                {launchQueue.length > 0 ? (
                  <ul className="launch-queue-list" ref={launchQueueListRef}>
                    {launchQueue.map((item, index) => {
                      const isNext = nextLaunchItemIndex === index
                      const isPast = nextLaunchItemIndex !== null && index < nextLaunchItemIndex
                      return (
                        <li 
                          key={item.id} 
                          className={`launch-queue-item ${isNext ? 'next-launch' : ''} ${isPast ? 'past-launch' : ''}`}
                        >
                          <div className="launch-queue-time">{item.time}</div>
                          <div className="launch-queue-details">
                            <div className="launch-queue-launcher">
                              {item.launcherName} · канал {item.channelIndex}
                            </div>
                            {item.comment ? (
                              <div className="launch-queue-comment">{item.comment}</div>
                            ) : null}
                          </div>
                        </li>
                      )
                    })}
                  </ul>
                ) : (
                  <div className="launch-queue-empty">
                    Шаги программы отсутствуют
                  </div>
                )}
              </div>
            </div>
          </div>
        ) : (
          <div className="pyrotech-content">
            <div className="no-program-message">
              <p>Выберите программу для отображения пускалок и начала опроса телеметрии</p>
            </div>
          </div>
        )}
      </div>

      {isRunning && (
        <EmergencyStop onEmergencyStop={handleEmergencyStop} />
      )}
    </div>
  )
}

export default PyrotechPage

