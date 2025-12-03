import React from 'react'

function ProgramList({ programs, onEdit, onEditSteps, onDelete }) {
  if (programs.length === 0) {
    return (
      <div className="card">
        <p>Нет программ. Создайте первую программу.</p>
      </div>
    )
  }

  return (
    <div className="card">
      <table className="table">
        <thead>
          <tr>
            <th>ID</th>
            <th>Название</th>
            <th>Описание</th>
            <th>Шагов</th>
            <th>Аудио</th>
            <th>Создано</th>
            <th>Действия</th>
          </tr>
        </thead>
        <tbody>
          {programs.map(program => (
            <tr key={program.id}>
              <td>{program.id}</td>
              <td>{program.name}</td>
              <td>{program.description || '-'}</td>
              <td>{program.steps?.length || 0}</td>
              <td>{program.hasAudio ? '✓' : '-'}</td>
              <td>{program.createdAt ? new Date(program.createdAt).toLocaleDateString('ru-RU') : '-'}</td>
              <td>
                <button
                  className="btn btn-primary"
                  onClick={() => onEdit(program)}
                  style={{ marginRight: '8px' }}
                >
                  Редактировать
                </button>
                <button
                  className="btn btn-primary"
                  onClick={() => onEditSteps(program)}
                  style={{ marginRight: '8px' }}
                >
                  Шаги
                </button>
                <button
                  className="btn btn-danger"
                  onClick={() => onDelete(program.id)}
                >
                  Удалить
                </button>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

export default ProgramList






