import React, { useState, useEffect } from 'react'
import { programApi } from '../services/api'
import { useToast } from '../context/ToastContext'
import './ProgramForm.css'

function ProgramForm({ program, onSubmit, onCancel }) {
  const [formData, setFormData] = useState({
    name: '',
    description: '',
    createdBy: '',
    steps: [],
  })
  const [audioFile, setAudioFile] = useState(null)
  const { showToast } = useToast()

  useEffect(() => {
    if (program) {
      setFormData({
        name: program.name || '',
        description: program.description || '',
        createdBy: program.createdBy || '',
        steps: program.steps || [],
      })
    }
  }, [program])

  const handleChange = (field, value) => {
    setFormData(prev => ({ ...prev, [field]: value }))
  }

  const handleAudioChange = (e) => {
    const file = e.target.files[0]
    if (file) {
      setAudioFile(file)
    }
  }

  const handleSubmit = async (e) => {
    e.preventDefault()
    
    try {
      // Сначала сохраняем программу
      const savedProgram = await onSubmit(formData)
      
      // Если есть аудио, загружаем его
      if (audioFile && savedProgram && savedProgram.id) {
        const reader = new FileReader()
        reader.onload = async () => {
          try {
            const base64 = reader.result.split(',')[1]
            await programApi.uploadAudio(
              savedProgram.id,
              audioFile.name,
              audioFile.type,
              base64
            )
            showToast('Аудио загружено', 'success')
          } catch (error) {
            showToast(`Ошибка загрузки аудио: ${error.message}`, 'error')
          }
        }
        reader.readAsDataURL(audioFile)
      }
    } catch (error) {
      // Ошибка уже обработана в родительском компоненте
    }
  }

  return (
    <div className="modal-overlay">
      <div className="modal-content">
        <h3>{program ? 'Редактировать программу' : 'Создать программу'}</h3>
        <form onSubmit={handleSubmit}>
          <div className="form-group">
            <label>Название *</label>
            <input
              type="text"
              value={formData.name}
              onChange={(e) => handleChange('name', e.target.value)}
              required
            />
          </div>

          <div className="form-group">
            <label>Описание</label>
            <textarea
              value={formData.description}
              onChange={(e) => handleChange('description', e.target.value)}
            />
          </div>

          <div className="form-group">
            <label>Создано пользователем</label>
            <input
              type="text"
              value={formData.createdBy}
              onChange={(e) => handleChange('createdBy', e.target.value)}
            />
          </div>

          <div className="form-group">
            <label>Аудиофайл</label>
            <input
              type="file"
              accept="audio/*"
              onChange={handleAudioChange}
            />
            {program?.hasAudio && (
              <p style={{ fontSize: '12px', color: '#666', marginTop: '4px' }}>
                Текущий файл: {program.audioFilename}
              </p>
            )}
          </div>

          <div className="form-actions">
            <button type="submit" className="btn btn-primary">
              Сохранить
            </button>
            <button type="button" className="btn" onClick={onCancel}>
              Отмена
            </button>
          </div>
        </form>
      </div>
    </div>
  )
}

export default ProgramForm

