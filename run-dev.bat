@echo off
REM Установка кодировки UTF-8 для консоли Windows
chcp 65001 >nul 2>&1

REM Скрипт запуска в режиме разработки для Windows
REM Запускает Spring Boot и фронтенд dev-сервер параллельно

echo =========================================
echo Запуск FW Control App (режим разработки)
echo =========================================
echo.

REM Проверка наличия Java
where java >nul 2>&1
if %ERRORLEVEL% NEQ 0 (
    echo Ошибка: Java не найдена. Установите Java 17 или выше.
    pause
    exit /b 1
)

REM Проверка наличия Node.js
where node >nul 2>&1
if %ERRORLEVEL% NEQ 0 (
    echo Ошибка: Node.js не найден. Установите Node.js для запуска фронтенда.
    pause
    exit /b 1
)

REM Проверка наличия Maven
where mvn >nul 2>&1
if %ERRORLEVEL% NEQ 0 (
    echo Ошибка: Maven не найден.
    pause
    exit /b 1
)

echo Сборка backend...
call mvn clean package -DskipTests -q

echo.
echo Запуск backend на порту 8080...
REM Сохраняем текущую директорию
set PROJECT_DIR=%~dp0
REM Создаём временный bat-файл для запуска backend с правильной кодировкой
set BACKEND_BAT=%TEMP%\fwcontrol-backend-%RANDOM%.bat
echo @echo off > "%BACKEND_BAT%"
echo chcp 65001 ^>nul 2^>^&1 >> "%BACKEND_BAT%"
echo set JAVA_TOOL_OPTIONS=-Dfile.encoding=UTF-8 -Dconsole.encoding=UTF-8 -Duser.language=ru -Duser.country=RU >> "%BACKEND_BAT%"
echo cd /d "%PROJECT_DIR%" >> "%BACKEND_BAT%"
echo java -Dfile.encoding=UTF-8 -Dconsole.encoding=UTF-8 -Duser.language=ru -Duser.country=RU -jar target\fw-control-app-0.0.1-SNAPSHOT.jar >> "%BACKEND_BAT%"
start "Backend" cmd /c "%BACKEND_BAT%"

REM Ждем запуска backend
timeout /t 5 /nobreak >nul

REM Открываем браузеры
echo Открываю браузеры...
start http://localhost:8080
timeout /t 2 /nobreak >nul
start http://localhost:5173

echo Запуск фронтенд dev-сервера на порту 5173...
cd src\main\resources\static

REM Установка зависимостей если нужно
if not exist "node_modules" (
    echo Установка зависимостей фронтенда...
    call npm install
)

echo.
echo =========================================
echo Сервисы запущены:
echo   Backend:  http://localhost:8080
echo   Frontend: http://localhost:5173
echo =========================================
echo.
echo Для остановки закройте это окно и окно Backend
echo.

REM Запуск фронтенда (блокирующий)
call npm run dev

