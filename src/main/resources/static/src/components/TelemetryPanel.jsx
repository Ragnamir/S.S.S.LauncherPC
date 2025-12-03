import React from 'react'
import './TelemetryPanel.css'

function TelemetryPanel({ launchers, telemetry }) {
  const getConnectionStatus = (launcherId) => {
    // Ищем телеметрию по ID пускалки (может быть число или строка)
    const tel = telemetry[launcherId] || telemetry[String(launcherId)] || telemetry[Number(launcherId)]
    if (!tel) return { status: 'unknown', text: 'Нет данных' }
    return tel.connectionOk
      ? { status: 'online', text: 'Подключено' }
      : { status: 'offline', text: 'Отключено' }
  }

  const getBatteryStatus = (launcherId) => {
    // Ищем телеметрию по ID пускалки (может быть число или строка)
    const tel = telemetry[launcherId] || telemetry[String(launcherId)] || telemetry[Number(launcherId)]
    if (!tel) return { status: 'unknown', text: 'Нет данных' }
    const batteryLow = (tel.statusFlags & 0x02) !== 0
    return batteryLow
      ? { status: 'low', text: 'Низкий заряд' }
      : { status: 'ok', text: 'ОК' }
  }

  return (
    <div className="telemetry-panel card">
      <h3>Состояние пускалок</h3>
      {launchers.length === 0 ? (
        <p>Нет пускалок</p>
      ) : (
        <div className="launcher-status-list">
          {launchers.map(launcher => {
            const conn = getConnectionStatus(launcher.id)
            const battery = getBatteryStatus(launcher.id)
            return (
              <div key={launcher.id} className="launcher-status">
                <div className="status-header">
                  <span className="launcher-name">{launcher.name}</span>
                  <span className={`status-badge ${conn.status}`}>
                    {conn.text}
                  </span>
                </div>
                <div className="status-details">
                  <span className={`battery-status ${battery.status}`}>
                    АКБ: {battery.text}
                  </span>
                  {(() => {
                    const tel = telemetry[launcher.id] || telemetry[String(launcher.id)] || telemetry[Number(launcher.id)]
                    return tel && tel.channels ? (
                      <span className="channel-count">
                        Каналов: {tel.channels.length * 8}
                      </span>
                    ) : null
                  })()}
                </div>
              </div>
            )
          })}
        </div>
      )}
    </div>
  )
}

export default TelemetryPanel

