import React, { useState } from 'react'
import { useToast } from '../context/ToastContext'
import './ProgramImport.css'

function ProgramImport({ launchers, onImport, onCancel }) {
  const [fileContent, setFileContent] = useState('')
  const [mapping, setMapping] = useState({})
  const { showToast } = useToast()

  const handleFileChange = (e) => {
    const file = e.target.files[0]
    if (file) {
      const reader = new FileReader()
      reader.onload = (event) => {
        setFileContent(event.target.result)
        parseFile(event.target.result)
      }
      reader.readAsText(file)
    }
  }

  const parseFile = (content) => {
    // Формат: время launcherId channelIndex описание
    // Пример: 0:00:00.35	18	68	50мм красный шар
    const lines = content.split('\n').filter(line => line.trim())
    const initialMapping = {}
    
    lines.forEach(line => {
      const parts = line.split('\t')
      if (parts.length >= 3) {
        const launcherId = parseInt(parts[1])
        if (launcherId && !initialMapping[launcherId]) {
          // Найти соответствующую пускалку по ID или создать маппинг
          const launcher = launchers.find(l => l.id === launcherId)
          if (launcher) {
            initialMapping[launcherId] = launcher.id
          } else {
            // Если пускалка не найдена, используем первую доступную
            initialMapping[launcherId] = launchers[0]?.id || null
          }
        }
      }
    })
    
    setMapping(initialMapping)
  }

  const handleImport = () => {
    try {
      const lines = fileContent.split('\n').filter(line => line.trim())
      const steps = []

      lines.forEach(line => {
        const parts = line.split('\t')
        if (parts.length >= 3) {
          const timeStr = parts[0].trim()
          const launcherId = parseInt(parts[1])
          const channelIndex = parseInt(parts[2])
          const label = parts.slice(3).join(' ').trim()

          // Парсинг времени (формат: MM:SS.mmm или HH:MM:SS.mmm)
          const timeParts = timeStr.split(':')
          let totalMillis = 0
          
          if (timeParts.length === 3) {
            // HH:MM:SS.mmm
            const hours = parseInt(timeParts[0]) || 0
            const minutes = parseInt(timeParts[1]) || 0
            const secondsParts = timeParts[2].split('.')
            const seconds = parseInt(secondsParts[0]) || 0
            const millis = parseInt(secondsParts[1]) || 0
            totalMillis = (hours * 3600 + minutes * 60 + seconds) * 1000 + millis
          } else if (timeParts.length === 2) {
            // MM:SS.mmm
            const minutes = parseInt(timeParts[0]) || 0
            const secondsParts = timeParts[1].split('.')
            const seconds = parseInt(secondsParts[0]) || 0
            const millis = parseInt(secondsParts[1]) || 0
            totalMillis = (minutes * 60 + seconds) * 1000 + millis
          }

          const mappedLauncherId = mapping[launcherId] || launchers[0]?.id

          if (mappedLauncherId && !isNaN(channelIndex) && !isNaN(totalMillis)) {
            steps.push({
              id: Date.now() + Math.random(),
              launcherId: mappedLauncherId,
              channelIndex,
              offsetMillis: totalMillis,
              label,
            })
          }
        }
      })

      if (steps.length === 0) {
        showToast('Не удалось распарсить файл', 'error')
        return
      }

      onImport(steps)
    } catch (error) {
      showToast(`Ошибка импорта: ${error.message}`, 'error')
    }
  }

  return (
    <div className="import-dialog">
      <h4>Импорт программы</h4>
      <div className="form-group">
        <label>Файл программы</label>
        <input type="file" accept=".txt" onChange={handleFileChange} />
      </div>
      
      {fileContent && (
        <div className="import-preview">
          <p>Найдено строк: {fileContent.split('\n').filter(l => l.trim()).length}</p>
          <div className="mapping-section">
            <h5>Маппинг пускалок:</h5>
            {Object.keys(mapping).map(oldId => (
              <div key={oldId} className="mapping-item">
                <span>ID {oldId} →</span>
                <select
                  value={mapping[oldId] || ''}
                  onChange={(e) => setMapping({ ...mapping, [oldId]: parseInt(e.target.value) })}
                >
                  {launchers.map(l => (
                    <option key={l.id} value={l.id}>{l.name}</option>
                  ))}
                </select>
              </div>
            ))}
          </div>
        </div>
      )}

      <div className="form-actions">
        <button className="btn btn-primary" onClick={handleImport} disabled={!fileContent}>
          Импортировать
        </button>
        <button className="btn" onClick={onCancel}>
          Отмена
        </button>
      </div>
    </div>
  )
}

export default ProgramImport






