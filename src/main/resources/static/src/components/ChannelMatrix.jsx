import React, { useState, useMemo } from 'react'
import './ChannelMatrix.css'

function ChannelMatrix({ launchers, program, telemetry }) {
  const [hoveredChannel, setHoveredChannel] = useState(null)

  // Создаем карту каналов программы
  const programChannels = useMemo(() => {
    if (!program?.steps) return new Map()
    const map = new Map()
    program.steps.forEach(step => {
      const key = `${step.launcherId}-${step.channelIndex}`
      map.set(key, step)
    })
    return map
  }, [program])

  // Получаем состояние канала
  const getChannelState = (launcherId, channelIndex) => {
    // Ищем телеметрию по ID пускалки (может быть число или строка)
    const tel = telemetry[launcherId] || telemetry[String(launcherId)] || telemetry[Number(launcherId)]
    if (!tel) return 'unknown'

    const key = `${launcherId}-${channelIndex}`
    const programStep = programChannels.get(key)
    
    // Проверяем прозвонку (бит в массиве channels)
    // tel.channels это массив чисел (Integer), нужно правильно обработать биты
    const byteIndex = Math.floor(channelIndex / 8)
    const bitIndex = channelIndex % 8
    
    // Проверяем, что channels существует и содержит нужный байт
    let hasProbe = false
    if (tel.channels && Array.isArray(tel.channels) && tel.channels[byteIndex] !== undefined) {
      const channelByte = tel.channels[byteIndex]
      hasProbe = ((channelByte >> bitIndex) & 1) !== 0
    }

    if (programStep) {
      // Канал в программе
      return hasProbe ? 'ready' : 'error'
    } else {
      // Канал не в программе
      return hasProbe ? 'available' : 'inactive'
    }
  }

  const getChannelColor = (state) => {
    switch (state) {
      case 'ready': return '#28a745' // Зеленый
      case 'error': return '#dc3545' // Красный
      case 'available': return '#ffc107' // Оранжевый
      case 'inactive': return '#6c757d' // Серый
      default: return '#e9ecef' // Светло-серый для unknown
    }
  }

  const formatTime = (millis) => {
    const totalSeconds = Math.floor(millis / 1000)
    const minutes = Math.floor(totalSeconds / 60)
    const seconds = totalSeconds % 60
    return `${minutes}:${seconds.toString().padStart(2, '0')}`
  }

  return (
    <div className="channel-matrix card">
      <h3>Матрица каналов</h3>
      {launchers.length === 0 ? (
        <p>Нет пускалок</p>
      ) : (
        <div className="matrix-container">
          {launchers.map(launcher => {
            const totalChannels = launcher.bankDepth * 8
            return (
              <div key={launcher.id} className="launcher-matrix">
                <h4>{launcher.name} (плат: {launcher.bankDepth})</h4>
                <div className="channels-grid">
                  {Array.from({ length: totalChannels }, (_, i) => {
                    const state = getChannelState(launcher.id, i)
                    const key = `${launcher.id}-${i}`
                    const programStep = programChannels.get(key)
                    
                    return (
                      <div
                        key={i}
                        className="channel-cell"
                        style={{ backgroundColor: getChannelColor(state) }}
                        onMouseEnter={() => setHoveredChannel({ launcher, channelIndex: i, state, programStep })}
                        onMouseLeave={() => setHoveredChannel(null)}
                      >
                        {i}
                      </div>
                    )
                  })}
                </div>
              </div>
            )
          })}
        </div>
      )}

      {hoveredChannel && (
        <div className="channel-tooltip">
          <div className="tooltip-content">
            <p><strong>Пускалка:</strong> {hoveredChannel.launcher.name}</p>
            <p><strong>Канал:</strong> {hoveredChannel.channelIndex}</p>
            <p><strong>Состояние:</strong> {
              hoveredChannel.state === 'ready' ? 'Готов (в программе, есть прозвонка)' :
              hoveredChannel.state === 'error' ? 'Ошибка (в программе, нет прозвонки)' :
              hoveredChannel.state === 'available' ? 'Доступен (не в программе, есть прозвонка)' :
              'Неактивен (не в программе, нет прозвонки)'
            }</p>
            {hoveredChannel.programStep && (
              <>
                <p><strong>Время запуска:</strong> {formatTime(hoveredChannel.programStep.offsetMillis)}</p>
                {hoveredChannel.programStep.label && (
                  <p><strong>Описание:</strong> {hoveredChannel.programStep.label}</p>
                )}
              </>
            )}
          </div>
        </div>
      )}
    </div>
  )
}

export default ChannelMatrix

