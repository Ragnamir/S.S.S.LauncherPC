import React, { useState, useEffect } from 'react'
import './LauncherForm.css'

function LauncherForm({ launcher, onSubmit, onCancel }) {
  const [formData, setFormData] = useState({
    name: '',
    description: '',
    bankDepth: 1,
    rfChannel: 0,
    txAddress: [0, 0, 0, 0, 0],
    rxAddress: [0, 0, 0, 0, 0],
    cryptKey1: [0, 0, 0, 0],
    cryptKey2: [0, 0, 0, 0],
    notes: '',
  })

  useEffect(() => {
    if (launcher) {
      setFormData({
        name: launcher.name || '',
        description: launcher.description || '',
        bankDepth: launcher.bankDepth || 1,
        rfChannel: launcher.rfChannel !== undefined ? launcher.rfChannel : 0,
        txAddress: launcher.txAddress || [0, 0, 0, 0, 0],
        rxAddress: launcher.rxAddress || [0, 0, 0, 0, 0],
        cryptKey1: launcher.cryptKey1 || [0, 0, 0, 0],
        cryptKey2: launcher.cryptKey2 || [0, 0, 0, 0],
        notes: launcher.notes || '',
      })
    }
  }, [launcher])

  const handleChange = (field, value) => {
    setFormData(prev => ({ ...prev, [field]: value }))
  }

  const handleArrayChange = (field, index, value) => {
    setFormData(prev => {
      const newArray = [...prev[field]]
      newArray[index] = parseInt(value) || 0
      return { ...prev, [field]: newArray }
    })
  }

  const handleSubmit = (e) => {
    e.preventDefault()
    onSubmit(formData)
  }

  return (
    <div className="modal-overlay">
      <div className="modal-content">
        <h3>{launcher ? 'Редактировать пускалку' : 'Создать пускалку'}</h3>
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
            <label>Количество плат *</label>
            <input
              type="number"
              min="1"
              max="8"
              value={formData.bankDepth}
              onChange={(e) => handleChange('bankDepth', parseInt(e.target.value) || 1)}
              required
            />
          </div>

          <div className="form-group">
            <label>Номер канала RF24 *</label>
            <input
              type="number"
              min="0"
              max="125"
              value={formData.rfChannel}
              onChange={(e) => {
                const value = parseInt(e.target.value) || 0
                const clampedValue = Math.max(0, Math.min(125, value))
                handleChange('rfChannel', clampedValue)
              }}
              required
            />
            <small style={{ display: 'block', marginTop: '4px', color: '#666' }}>
              Диапазон: 0-125
            </small>
          </div>

          <div className="form-group">
            <label>TX Address (5 байт)</label>
            <div className="array-input">
              {formData.txAddress.map((val, idx) => (
                <input
                  key={idx}
                  type="number"
                  min="0"
                  max="255"
                  value={val}
                  onChange={(e) => handleArrayChange('txAddress', idx, e.target.value)}
                  style={{ width: '60px', marginRight: '4px' }}
                />
              ))}
            </div>
          </div>

          <div className="form-group">
            <label>RX Address (5 байт)</label>
            <div className="array-input">
              {formData.rxAddress.map((val, idx) => (
                <input
                  key={idx}
                  type="number"
                  min="0"
                  max="255"
                  value={val}
                  onChange={(e) => handleArrayChange('rxAddress', idx, e.target.value)}
                  style={{ width: '60px', marginRight: '4px' }}
                />
              ))}
            </div>
          </div>

          <div className="form-group">
            <label>Crypt Key 1 (4 байта)</label>
            <div className="array-input">
              {formData.cryptKey1.map((val, idx) => (
                <input
                  key={idx}
                  type="number"
                  min="0"
                  max="255"
                  value={val}
                  onChange={(e) => handleArrayChange('cryptKey1', idx, e.target.value)}
                  style={{ width: '60px', marginRight: '4px' }}
                />
              ))}
            </div>
          </div>

          <div className="form-group">
            <label>Crypt Key 2 (4 байта)</label>
            <div className="array-input">
              {formData.cryptKey2.map((val, idx) => (
                <input
                  key={idx}
                  type="number"
                  min="0"
                  max="255"
                  value={val}
                  onChange={(e) => handleArrayChange('cryptKey2', idx, e.target.value)}
                  style={{ width: '60px', marginRight: '4px' }}
                />
              ))}
            </div>
          </div>

          <div className="form-group">
            <label>Заметки</label>
            <textarea
              value={formData.notes}
              onChange={(e) => handleChange('notes', e.target.value)}
            />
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

export default LauncherForm

