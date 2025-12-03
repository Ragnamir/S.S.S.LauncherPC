import React from 'react'
import './EmergencyStop.css'

function EmergencyStop({ onEmergencyStop }) {
  return (
    <button
      className="emergency-stop"
      onClick={onEmergencyStop}
      title="Экстренная остановка"
    >
      СТОП
    </button>
  )
}

export default EmergencyStop






