import React, { useRef, useEffect, useState, useCallback } from 'react'
import { programApi } from '../services/api'
import './ProgramControl.css'

const formatPlaybackTime = (seconds) => {
  if (!Number.isFinite(seconds) || seconds < 0) {
    return '--:--'
  }
  const wholeSeconds = Math.floor(seconds)
  const mins = Math.floor(wholeSeconds / 60)
  const secs = wholeSeconds % 60
  return `${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}`
}

const createInitialAudioInfo = () => ({
  title: '',
  isLoaded: false,
  isPlaying: false,
  currentTime: 0,
  duration: 0,
})

function ProgramControl({
  programs,
  selectedProgram,
  isRunning,
  isReadyConfirmed,
  isBridgeConnected,
  onSelectProgram,
  onReadyProgram,
  onStartProgram,
  onStopProgram,
}) {
  const audioRef = useRef(null)
  const audioObjectUrlRef = useRef(null)
  const audioLoadedRef = useRef(false)
  const [audioInfo, setAudioInfo] = useState(createInitialAudioInfo)

  const resetAudioInfo = useCallback(() => {
    audioLoadedRef.current = false
    setAudioInfo(createInitialAudioInfo())
  }, [])

  useEffect(() => {
    // Загружаем аудио когда выбрана программа
    if (selectedProgram && selectedProgram.hasAudio) {
      loadAudio(
        selectedProgram.id,
        selectedProgram.audioFilename || selectedProgram.name || 'Аудиотрек'
      )
    } else {
      if (audioRef.current) {
        audioRef.current.pause()
        audioRef.current.src = ''
      }
      if (audioObjectUrlRef.current) {
        URL.revokeObjectURL(audioObjectUrlRef.current)
        audioObjectUrlRef.current = null
      }
      resetAudioInfo()
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [selectedProgram?.id])

  useEffect(() => {
    // Останавливаем аудио когда программа остановлена
    if (!isRunning && audioRef.current) {
      audioRef.current.pause()
      audioRef.current.currentTime = 0
      setAudioInfo(prev => ({
        ...prev,
        isPlaying: false,
        currentTime: 0,
      }))
    }
  }, [isRunning])

  useEffect(() => {
    const audio = audioRef.current
    if (!audio) {
      return
    }

    const syncTimes = () => {
      setAudioInfo(prev => ({
        ...prev,
        currentTime: audio.currentTime,
        duration: Number.isFinite(audio.duration) ? audio.duration : prev.duration,
      }))
    }

    const handlePlay = () => {
      setAudioInfo(prev => ({
        ...prev,
        isPlaying: true,
      }))
    }

    const handlePause = () => {
      setAudioInfo(prev => ({
        ...prev,
        isPlaying: false,
      }))
    }

    const handleEnded = () => {
      setAudioInfo(prev => ({
        ...prev,
        isPlaying: false,
        currentTime: Number.isFinite(audio.duration) ? audio.duration : prev.currentTime,
      }))
    }

    audio.addEventListener('timeupdate', syncTimes)
    audio.addEventListener('loadedmetadata', syncTimes)
    audio.addEventListener('play', handlePlay)
    audio.addEventListener('pause', handlePause)
    audio.addEventListener('ended', handleEnded)

    return () => {
      audio.removeEventListener('timeupdate', syncTimes)
      audio.removeEventListener('loadedmetadata', syncTimes)
      audio.removeEventListener('play', handlePlay)
      audio.removeEventListener('pause', handlePause)
      audio.removeEventListener('ended', handleEnded)
    }
  }, [])

  useEffect(() => {
    return () => {
      if (audioObjectUrlRef.current) {
        URL.revokeObjectURL(audioObjectUrlRef.current)
      }
    }
  }, [])

  const loadAudio = async (programId, audioTitle) => {
    try {
      const audioBlob = await programApi.downloadAudio(programId)
      const audioUrl = URL.createObjectURL(audioBlob)
      
      if (audioRef.current) {
        if (audioObjectUrlRef.current) {
          URL.revokeObjectURL(audioObjectUrlRef.current)
        }
        audioObjectUrlRef.current = audioUrl
        audioRef.current.src = audioUrl
        audioLoadedRef.current = true
        setAudioInfo(prev => ({
          ...prev,
          title: audioTitle,
          isLoaded: true,
          currentTime: 0,
          duration: 0,
        }))
      }
    } catch (error) {
      console.error('Ошибка загрузки аудио:', error)
      resetAudioInfo()
    }
  }

  const handleProgramChange = (e) => {
    const programId = parseInt(e.target.value)
    const program = programs.find(p => p.id === programId)
    onSelectProgram(program || null)
  }

  const handleStart = () => {
    if (selectedProgram) {
      onStartProgram(selectedProgram.id)
      
      // Воспроизводим аудио если оно загружено
      if (audioRef.current && audioLoadedRef.current) {
        audioRef.current.play().catch(error => {
          console.error('Ошибка воспроизведения аудио:', error)
        })
      }
    }
  }

  const handleStop = () => {
    // Останавливаем аудио
    if (audioRef.current) {
      audioRef.current.pause()
      audioRef.current.currentTime = 0
    }

    setAudioInfo(prev => ({
      ...prev,
      isPlaying: false,
      currentTime: 0,
    }))
    
    onStopProgram()
  }

  return (
    <div className="program-control card">
      <audio ref={audioRef} style={{ display: 'none' }} />
      
      <div className="control-group">
        <label>Программа:</label>
        <select
          value={selectedProgram?.id || ''}
          onChange={handleProgramChange}
          disabled={isRunning || isReadyConfirmed || !isBridgeConnected}
          title={!isBridgeConnected ? 'Мост не подключен' : isReadyConfirmed ? 'Программа подтверждена, выбор заблокирован' : ''}
        >
          <option value="">Выберите программу</option>
          {programs.map(program => (
            <option key={program.id} value={program.id}>
              {program.name} ({program.steps?.length || 0} шагов)
            </option>
          ))}
        </select>
      </div>

      <div className="control-actions">
        <button
          className={`btn btn-warning ready-button ${isReadyConfirmed ? 'ready-on' : ''}`}
          onClick={onReadyProgram}
          aria-pressed={isReadyConfirmed}
          disabled={!selectedProgram || isRunning || !isBridgeConnected}
        >
          {isReadyConfirmed ? 'Снять готовность' : 'Готов'}
        </button>
        <button
          className={`btn launch-button ${isRunning ? 'btn-danger stop-button' : 'btn-success'} ${isReadyConfirmed && !isRunning ? 'armed' : ''}`}
          onClick={isRunning ? handleStop : handleStart}
          disabled={!selectedProgram || (!isReadyConfirmed && !isRunning)}
        >
          {isRunning ? 'Стоп' : 'Запуск'}
        </button>
      </div>

      {selectedProgram && (
        <div className="program-info">
          <p><strong>Описание:</strong> {selectedProgram.description || '-'}</p>
          <p><strong>Шагов:</strong> {selectedProgram.steps?.length || 0}</p>
          {selectedProgram.hasAudio && (
            <>
              <p><strong>Аудио:</strong> ✓</p>
              {audioInfo.isLoaded && (
                <div className={`audio-status ${audioInfo.isPlaying ? 'playing' : ''}`}>
                  <span className="audio-title" title={audioInfo.title}>
                    🎵 {audioInfo.title || 'Аудиотрек'}
                  </span>
                  <span className="audio-time">
                    {formatPlaybackTime(audioInfo.currentTime)} / {formatPlaybackTime(audioInfo.duration)}
                  </span>
                </div>
              )}
            </>
          )}
        </div>
      )}
    </div>
  )
}

export default ProgramControl

