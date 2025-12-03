import React, { useState, useEffect } from 'react'
import { launcherApi } from '../services/api'
import { useToast } from '../context/ToastContext'
import LauncherForm from '../components/LauncherForm'
import LauncherList from '../components/LauncherList'
import './EngineerPage.css'

function EngineerPage() {
  const [launchers, setLaunchers] = useState([])
  const [selectedLauncher, setSelectedLauncher] = useState(null)
  const [isFormOpen, setIsFormOpen] = useState(false)
  const [loading, setLoading] = useState(false)
  const { showToast } = useToast()

  useEffect(() => {
    loadLaunchers()
  }, [])

  const loadLaunchers = async () => {
    try {
      setLoading(true)
      const data = await launcherApi.getAll()
      setLaunchers(data)
    } catch (error) {
      showToast(`Ошибка загрузки пускалок: ${error.message}`, 'error')
    } finally {
      setLoading(false)
    }
  }

  const handleCreate = () => {
    setSelectedLauncher(null)
    setIsFormOpen(true)
  }

  const handleEdit = (launcher) => {
    setSelectedLauncher(launcher)
    setIsFormOpen(true)
  }

  const handleDelete = async (id) => {
    if (!window.confirm('Вы уверены, что хотите удалить эту пускалку?')) {
      return
    }

    try {
      await launcherApi.delete(id)
      showToast('Пускалка удалена', 'success')
      loadLaunchers()
    } catch (error) {
      showToast(`Ошибка удаления: ${error.message}`, 'error')
    }
  }

  const handleFormSubmit = async (data) => {
    try {
      if (selectedLauncher) {
        await launcherApi.update(selectedLauncher.id, data)
        showToast('Пускалка обновлена', 'success')
      } else {
        await launcherApi.create(data)
        showToast('Пускалка создана', 'success')
      }
      setIsFormOpen(false)
      setSelectedLauncher(null)
      loadLaunchers()
    } catch (error) {
      showToast(`Ошибка сохранения: ${error.message}`, 'error')
    }
  }

  const handleFormCancel = () => {
    setIsFormOpen(false)
    setSelectedLauncher(null)
  }

  return (
    <div className="engineer-page">
      <div className="container">
        <div className="page-header">
          <h2>Управление пускалками</h2>
          <button className="btn btn-primary" onClick={handleCreate}>
            Добавить пускалку
          </button>
        </div>

        {loading ? (
          <div className="loading">Загрузка...</div>
        ) : (
          <LauncherList
            launchers={launchers}
            onEdit={handleEdit}
            onDelete={handleDelete}
          />
        )}

        {isFormOpen && (
          <LauncherForm
            launcher={selectedLauncher}
            onSubmit={handleFormSubmit}
            onCancel={handleFormCancel}
          />
        )}
      </div>
    </div>
  )
}

export default EngineerPage






