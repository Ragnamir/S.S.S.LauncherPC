const API_BASE = '/api'

async function request(url, options = {}) {
  // Определяем, есть ли тело запроса
  const hasBody = options.body !== undefined && options.body !== null && options.body !== ''
  
  const headers = {
    ...options.headers,
  }
  
  // Добавляем Content-Type только если есть тело запроса
  if (hasBody && !headers['Content-Type'] && !headers['content-type']) {
    headers['Content-Type'] = 'application/json'
  }

  const response = await fetch(`${API_BASE}${url}`, {
    ...options,
    credentials: 'include', // Включаем cookies для сессии
    headers,
  })

  // Обрабатываем пустые ответы (204 No Content, 202 Accepted) до чтения тела
  if (response.status === 204 || response.status === 202) {
    if (!response.ok) {
      const error = await response.text().catch(() => '')
      throw new Error(error || `HTTP error! status: ${response.status}`)
    }
    // Для успешных 202/204 ответов возвращаем null
    return null
  }

  if (!response.ok) {
    const error = await response.text().catch(() => '')
    throw new Error(error || `HTTP error! status: ${response.status}`)
  }

  // Проверяем, есть ли тело ответа
  const contentType = response.headers.get('content-type')
  if (!contentType || !contentType.includes('application/json')) {
    return null
  }

  // Проверяем, есть ли контент для парсинга
  const text = await response.text()
  if (!text || text.trim().length === 0) {
    return null
  }

  try {
    return JSON.parse(text)
  } catch (error) {
    console.error('Ошибка парсинга JSON:', error, 'Response text:', text)
    throw new Error(`Ошибка парсинга ответа: ${error.message}`)
  }
}

export const launcherApi = {
  getAll: () => request('/launchers'),
  getById: (id) => request(`/launchers/${id}`),
  create: (data) => request('/launchers', {
    method: 'POST',
    body: JSON.stringify(data),
  }),
  update: (id, data) => request(`/launchers/${id}`, {
    method: 'PUT',
    body: JSON.stringify(data),
  }),
  delete: (id) => request(`/launchers/${id}`, {
    method: 'DELETE',
  }),
}

export const programApi = {
  getAll: () => request('/programs'),
  getById: (id) => request(`/programs/${id}`),
  create: (data) => request('/programs', {
    method: 'POST',
    body: JSON.stringify(data),
  }),
  update: (id, data) => request(`/programs/${id}`, {
    method: 'PUT',
    body: JSON.stringify(data),
  }),
  delete: (id) => request(`/programs/${id}`, {
    method: 'DELETE',
  }),
  uploadAudio: (id, filename, contentType, base64Content) => request(`/programs/${id}/audio`, {
    method: 'POST',
    body: JSON.stringify({ filename, contentType, base64Content }),
  }),
  downloadAudio: async (id) => {
    const response = await fetch(`${API_BASE}/programs/${id}/audio`)
    if (!response.ok) {
      throw new Error(`HTTP error! status: ${response.status}`)
    }
    return response.blob()
  },
}

export const telemetryApi = {
  getAll: () => request('/telemetry'),
  getById: (launcherId) => request(`/telemetry/${launcherId}`),
  subscribe: (onMessage) => {
    const eventSource = new EventSource(`${API_BASE}/telemetry/stream`)
    
    console.log('[Telemetry SSE] Подключение к потоку телеметрии:', `${API_BASE}/telemetry/stream`)
    
    eventSource.addEventListener('telemetry', (event) => {
      try {
        const data = JSON.parse(event.data)
        console.log('[Telemetry SSE] Получены данные телеметрии:', data)
        onMessage(data)
      } catch (error) {
        console.error('[Telemetry SSE] Ошибка парсинга данных:', error, 'Raw data:', event.data)
      }
    })
    
    eventSource.addEventListener('error', (error) => {
      console.error('[Telemetry SSE] Ошибка соединения:', error)
      if (eventSource.readyState === EventSource.CLOSED) {
        console.warn('[Telemetry SSE] Соединение закрыто')
      }
    })
    
    eventSource.addEventListener('open', () => {
      console.log('[Telemetry SSE] Соединение установлено')
    })
    
    return () => {
      console.log('[Telemetry SSE] Закрытие соединения')
      eventSource.close()
    }
  },
}

export const executionApi = {
  requestTelemetry: (id) => request(`/execution/launchers/${id}/telemetry`, {
    method: 'POST',
  }),
  fire: (id, channelMask, operatorId, programId) => request(`/execution/launchers/${id}/fire`, {
    method: 'POST',
    body: JSON.stringify({ channelMask, operatorId, programId }),
  }),
  startProgram: (programId, operatorId) => {
    const options = {
      method: 'POST',
    }
    if (operatorId) {
      options.body = operatorId
    }
    return request(`/execution/programs/${programId}/start`, options)
  },
  stopProgram: (programId, operatorId) => {
    const options = {
      method: 'POST',
    }
    if (operatorId) {
      options.body = operatorId
    }
    return request(`/execution/programs/${programId}/stop`, options)
  },
  emergencyStop: (programId, operatorId) => {
    const options = {
      method: 'POST',
    }
    if (operatorId) {
      options.body = operatorId
    }
    return request(`/execution/programs/${programId}/stop/emergency`, options)
  },
  startTelemetryPolling: (programId) => request(`/execution/programs/${programId}/telemetry/start`, {
    method: 'POST',
  }),
  stopTelemetryPolling: (programId) => request(`/execution/programs/${programId}/telemetry/stop`, {
    method: 'POST',
  }),
  getProgramLaunchers: (programId) => request(`/execution/programs/${programId}/launchers`),
  registerChannelDrop: (programId, launcherId, channelIndex) => request(`/execution/programs/${programId}/channel-drop`, {
    method: 'POST',
    body: JSON.stringify({ launcherId, channelIndex }),
  }),
  resolveChannelDrop: (eventId) => request(`/execution/channel-drop/${eventId}/resolve`, {
    method: 'POST',
  }),
  cleanup: () => request('/execution/cleanup', {
    method: 'POST',
  }),
}

export const logApi = {
  getLaunchEvents: (params = {}) => {
    const query = new URLSearchParams()
    if (params.programId) query.append('programId', params.programId)
    if (params.launcherId) query.append('launcherId', params.launcherId)
    if (params.since) query.append('since', params.since)
    return request(`/logs/launch-events?${query}`)
  },
  getChannelDrops: (params = {}) => {
    const query = new URLSearchParams()
    if (params.programId) query.append('programId', params.programId)
    if (params.launcherId) query.append('launcherId', params.launcherId)
    if (params.includeResolved !== undefined) query.append('includeResolved', params.includeResolved)
    return request(`/logs/channel-drops?${query}`)
  },
}

export const serialPortApi = {
  getAvailablePorts: () => request('/serial/ports'),
  getStatus: () => request('/serial/status'),
  connect: (portName, baudRate) => request('/serial/connect', {
    method: 'POST',
    body: JSON.stringify({ portName, baudRate }),
  }),
  disconnect: () => request('/serial/disconnect', {
    method: 'POST',
  }),
}

