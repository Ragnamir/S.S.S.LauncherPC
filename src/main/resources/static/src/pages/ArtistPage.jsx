import React, { useState, useEffect } from 'react'
import { programApi, launcherApi } from '../services/api'
import { useToast } from '../context/ToastContext'
import ProgramForm from '../components/ProgramForm'
import ProgramList from '../components/ProgramList'
import ProgramEditor from '../components/ProgramEditor'
import './ArtistPage.css'

function ArtistPage() {
  const [programs, setPrograms] = useState([])
  const [launchers, setLaunchers] = useState([])
  const [selectedProgram, setSelectedProgram] = useState(null)
  const [isFormOpen, setIsFormOpen] = useState(false)
  const [isEditorOpen, setIsEditorOpen] = useState(false)
  const [loading, setLoading] = useState(false)
  const { showToast } = useToast()

  useEffect(() => {
    loadPrograms()
    loadLaunchers()
  }, [])

  const loadPrograms = async () => {
    try {
      setLoading(true)
      const data = await programApi.getAll()
      setPrograms(data)
    } catch (error) {
      showToast(`Ошибка загрузки программ: ${error.message}`, 'error')
    } finally {
      setLoading(false)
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

  const handleCreate = () => {
    setSelectedProgram(null)
    setIsFormOpen(true)
  }

  const handleEdit = (program) => {
    setSelectedProgram(program)
    setIsFormOpen(true)
  }

  const handleEditSteps = (program) => {
    setSelectedProgram(program)
    setIsEditorOpen(true)
  }

  const handleDelete = async (id) => {
    if (!window.confirm('Вы уверены, что хотите удалить эту программу?')) {
      return
    }

    try {
      await programApi.delete(id)
      showToast('Программа удалена', 'success')
      loadPrograms()
    } catch (error) {
      showToast(`Ошибка удаления: ${error.message}`, 'error')
    }
  }

  const handleFormSubmit = async (data) => {
    try {
      let savedProgram
      if (selectedProgram) {
        savedProgram = await programApi.update(selectedProgram.id, data)
        showToast('Программа обновлена', 'success')
      } else {
        savedProgram = await programApi.create(data)
        showToast('Программа создана', 'success')
      }
      setIsFormOpen(false)
      setSelectedProgram(null)
      loadPrograms()
      return savedProgram
    } catch (error) {
      showToast(`Ошибка сохранения: ${error.message}`, 'error')
      throw error
    }
  }

  const handleFormCancel = () => {
    setIsFormOpen(false)
    setSelectedProgram(null)
  }

  const handleEditorClose = () => {
    setIsEditorOpen(false)
    setSelectedProgram(null)
    loadPrograms()
  }

  return (
    <div className="artist-page">
      <div className="container">
        <div className="page-header">
          <h2>Управление программами</h2>
          <button className="btn btn-primary" onClick={handleCreate}>
            Создать программу
          </button>
        </div>

        {loading ? (
          <div className="loading">Загрузка...</div>
        ) : (
          <ProgramList
            programs={programs}
            onEdit={handleEdit}
            onEditSteps={handleEditSteps}
            onDelete={handleDelete}
          />
        )}

        {isFormOpen && (
          <ProgramForm
            program={selectedProgram}
            onSubmit={handleFormSubmit}
            onCancel={handleFormCancel}
          />
        )}

        {isEditorOpen && selectedProgram && (
          <ProgramEditor
            program={selectedProgram}
            launchers={launchers}
            onClose={handleEditorClose}
          />
        )}
      </div>
    </div>
  )
}

export default ArtistPage

