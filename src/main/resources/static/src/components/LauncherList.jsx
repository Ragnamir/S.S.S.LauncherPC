import React from 'react'
import './LauncherList.css'

function LauncherList({ launchers, onEdit, onDelete }) {
  if (launchers.length === 0) {
    return (
      <div className="card">
        <p>Нет пускалок. Создайте первую пускалку.</p>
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
            <th>Кол-во плат</th>
            <th>Действия</th>
          </tr>
        </thead>
        <tbody>
          {launchers.map(launcher => (
            <tr key={launcher.id}>
              <td>{launcher.id}</td>
              <td>{launcher.name}</td>
              <td>{launcher.description || '-'}</td>
              <td>{launcher.bankDepth}</td>
              <td>
                <button
                  className="btn btn-primary"
                  onClick={() => onEdit(launcher)}
                  style={{ marginRight: '8px' }}
                >
                  Редактировать
                </button>
                <button
                  className="btn btn-danger"
                  onClick={() => onDelete(launcher.id)}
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

export default LauncherList






