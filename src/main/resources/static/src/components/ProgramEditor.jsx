import React, { useState, useEffect } from 'react'
import { programApi } from '../services/api'
import { useToast } from '../context/ToastContext'
import ProgramImport from './ProgramImport'
import './ProgramEditor.css'

function ProgramEditor({ program, launchers, onClose }) {
  const [steps, setSteps] = useState([])
  const [editingStep, setEditingStep] = useState(null)
  const [showImport, setShowImport] = useState(false)
  const { showToast } = useToast()

  useEffect(() => {
    if (program?.steps) {
      setSteps(program.steps)
    }
  }, [program])

  const handleAddStep = () => {
    setEditingStep({
      id: null,
      launcherId: launchers[0]?.id || null,
      channelIndex: 0,
      offsetMillis: 0,
      label: '',
    })
  }

  const handleEditStep = (step) => {
    setEditingStep({ ...step })
  }

  const handleDeleteStep = async (stepId) => {
    if (!window.confirm('Удалить этот шаг?')) {
      return
    }
    setSteps(prev => prev.filter(s => s.id !== stepId))
  }

  const handleSaveStep = () => {
    if (!editingStep.launcherId || editingStep.channelIndex < 0) {
      showToast('Заполните все обязательные поля', 'error')
      return
    }

    if (editingStep.id) {
      setSteps(prev => prev.map(s => s.id === editingStep.id ? editingStep : s))
    } else {
      setSteps(prev => [...prev, { ...editingStep, id: Date.now() }])
    }
    setEditingStep(null)
  }

  const handleSaveAll = async () => {
    try {
      const programData = {
        name: program.name,
        description: program.description,
        createdBy: program.createdBy,
        steps: steps.map(s => ({
          launcherId: s.launcherId,
          channelIndex: s.channelIndex,
          offsetMillis: s.offsetMillis,
          label: s.label,
        })),
      }
      await programApi.update(program.id, programData)
      showToast('Шаги сохранены', 'success')
      onClose()
    } catch (error) {
      showToast(`Ошибка сохранения: ${error.message}`, 'error')
    }
  }

  const handleImport = (importedSteps) => {
    setSteps(importedSteps)
    setShowImport(false)
    showToast('Программа импортирована', 'success')
  }

  const getLauncherName = (launcherId) => {
    const launcher = launchers.find(l => l.id === launcherId)
    return launcher ? launcher.name : `ID: ${launcherId}`
  }

  const formatTime = (millis) => {
    const totalSeconds = Math.floor(millis / 1000)
    const minutes = Math.floor(totalSeconds / 60)
    const seconds = totalSeconds % 60
    return `${minutes}:${seconds.toString().padStart(2, '0')}`
  }

  return (
    <div className="modal-overlay">
      <div className="modal-content program-editor">
        <div className="editor-header">
          <h3>Редактор программы: {program.name}</h3>
          <div className="editor-actions">
            <button className="btn btn-primary" onClick={() => setShowImport(true)}>
              Импорт
            </button>
            <button className="btn btn-primary" onClick={handleAddStep}>
              Добавить шаг
            </button>
            <button className="btn btn-success" onClick={handleSaveAll}>
              Сохранить все
            </button>
            <button className="btn" onClick={onClose}>
              Закрыть
            </button>
          </div>
        </div>

        {showImport && (
          <ProgramImport
            launchers={launchers}
            onImport={handleImport}
            onCancel={() => setShowImport(false)}
          />
        )}

        {editingStep && (
          <div className="step-form">
            <h4>{editingStep.id ? 'Редактировать шаг' : 'Новый шаг'}</h4>
            <div className="form-group">
              <label>Пускалка *</label>
              <select
                value={editingStep.launcherId || ''}
                onChange={(e) => setEditingStep({ ...editingStep, launcherId: parseInt(e.target.value) })}
              >
                <option value="">Выберите пускалку</option>
                {launchers.map(l => (
                  <option key={l.id} value={l.id}>{l.name}</option>
                ))}
              </select>
            </div>
            <div className="form-group">
              <label>Канал *</label>
              <input
                type="number"
                min="0"
                value={editingStep.channelIndex}
                onChange={(e) => setEditingStep({ ...editingStep, channelIndex: parseInt(e.target.value) || 0 })}
              />
            </div>
            <div className="form-group">
              <label>Время (мс) *</label>
              <input
                type="number"
                min="0"
                value={editingStep.offsetMillis}
                onChange={(e) => setEditingStep({ ...editingStep, offsetMillis: parseInt(e.target.value) || 0 })}
              />
            </div>
            <div className="form-group">
              <label>Описание</label>
              <input
                type="text"
                value={editingStep.label}
                onChange={(e) => setEditingStep({ ...editingStep, label: e.target.value })}
              />
            </div>
            <div className="form-actions">
              <button type="button" className="btn btn-primary" onClick={handleSaveStep}>
                Сохранить
              </button>
              <button type="button" className="btn" onClick={() => setEditingStep(null)}>
                Отмена
              </button>
            </div>
          </div>
        )}

        <div className="steps-list">
          <table className="table">
            <thead>
              <tr>
                <th>Пускалка</th>
                <th>Канал</th>
                <th>Время</th>
                <th>Описание</th>
                <th>Действия</th>
              </tr>
            </thead>
            <tbody>
              {steps
                .sort((a, b) => a.offsetMillis - b.offsetMillis)
                .map(step => (
                  <tr key={step.id}>
                    <td>{getLauncherName(step.launcherId)}</td>
                    <td>{step.channelIndex}</td>
                    <td>{formatTime(step.offsetMillis)}</td>
                    <td>{step.label || '-'}</td>
                    <td>
                      <button
                        className="btn btn-primary"
                        onClick={() => handleEditStep(step)}
                        style={{ marginRight: '8px' }}
                      >
                        Редактировать
                      </button>
                      <button
                        className="btn btn-danger"
                        onClick={() => handleDeleteStep(step.id)}
                      >
                        Удалить
                      </button>
                    </td>
                  </tr>
                ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  )
}

export default ProgramEditor

